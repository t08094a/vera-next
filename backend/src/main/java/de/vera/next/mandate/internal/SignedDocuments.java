package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.MandateVersionStore.VersionHead;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The signed documents of the own mandates (044 FR-001 to FR-037; research R1, R2).
 *
 * <p>Storing and removing change neither content nor version of the mandate, so whoever edits it
 * meanwhile can still save. Both read the mandate again in their transaction and claim it there
 * ({@link MandateRepository#claimForDocuments}): a deletion, reduction or key change at the same
 * time collides with them, the loser repeats with the new state, and no file remains without
 * mandate or with an old key.
 */
@Service
public class SignedDocuments {

  /** Most documents of a mandate; a technical protection limit (044 FR-004). */
  static final int MAX_DOCUMENTS = 200;

  /**
   * Most bytes of all documents of a mandate; a technical protection limit (044 FR-004). The key
   * maintenance encrypts all of them again in one transaction, which MongoDB ends after 60 seconds.
   */
  static final long MAX_TOTAL_BYTES = 200L * 1024 * 1024;

  /** Conflict code at an archived mandate. */
  private static final String ARCHIVED = "ARCHIVED";

  private final MandateService mandates;
  private final MandateRepository repository;
  private final MandateVersionStore versions;
  private final SignedDocumentStore store;
  private final UploadedFileCheck files;
  private final ChangeLog changeLog;
  private final UsageLimiter limiter;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates access to own mandates with its events
   * @param repository the stored mandates
   * @param versions the closed versions
   * @param store the documents
   * @param files check of uploaded files
   * @param changeLog the change log
   * @param limiter usage limits
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  SignedDocuments(
      MandateService mandates,
      MandateRepository repository,
      MandateVersionStore versions,
      SignedDocumentStore store,
      UploadedFileCheck files,
      ChangeLog changeLog,
      UsageLimiter limiter,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.mandates = mandates;
    this.repository = repository;
    this.versions = versions;
    this.store = store;
    this.files = files;
    this.changeLog = changeLog;
    this.limiter = limiter;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * What was entered for a document.
   *
   * @param kind the kind
   * @param versionNumber the version it belongs to, or null
   * @param label the label, or null
   * @param confirmed the confirmation needed at an archived mandate
   */
  public record Details(
      SignedDocumentKind kind,
      @Nullable Integer versionNumber,
      @Nullable String label,
      boolean confirmed) {

    /**
     * Hides the label.
     *
     * @return the kind only
     */
    @Override
    public String toString() {
      return "Details[" + kind + "]";
    }
  }

  /**
   * A closed version a document can belong to.
   *
   * @param number the number
   * @param validFrom the valid-from date
   * @param lifted whether it no longer counts (045 FR-014)
   */
  public record ClosedVersion(int number, LocalDate validFrom, boolean lifted) {}

  /**
   * A document with what is possible now.
   *
   * @param document the document
   * @param removable whether it can be removed
   * @param removableUntil the end of the removal at an archived mandate, or null
   */
  public record Entry(
      SignedDocument document, boolean removable, @Nullable Instant removableUntil) {}

  /**
   * The documents of a mandate.
   *
   * @param addable whether documents can be added
   * @param versions the closed versions, the newest first
   * @param documents the documents, the newest first
   */
  public record Listing(boolean addable, List<ClosedVersion> versions, List<Entry> documents) {}

  /**
   * A document to deliver.
   *
   * @param fileName the suggested file name
   * @param file format and bytes
   */
  public record Delivery(String fileName, ScannedFile file) {

    /**
     * Hides the file name, which contains the number of the mandate.
     *
     * @return the format only
     */
    @Override
    public String toString() {
      return "Delivery[" + file.mediaType() + "]";
    }
  }

  /**
   * Lists the documents of an own mandate; the access is logged first (044 FR-010, FR-033).
   *
   * @param mandateId the public ID of the mandate
   * @return the documents and what is possible
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 readings in 10 minutes
   */
  public Listing list(String mandateId) {
    MandateDocument mandate = mandates.readOwn(mandateId).document();
    Instant now = clock.instant();
    return new Listing(
        LetterRules.addable(mandate, now),
        closed(mandateId).stream()
            .map(head ->
                new ClosedVersion(head.number(), head.validFrom(), mandate.isLifted(head.number())))
            .toList(),
        store.all(mandate).stream().map(document -> entry(document, mandate, now)).toList());
  }

  /**
   * Stores a document (044 FR-001 to FR-008, FR-021, FR-036).
   *
   * @param mandateId the public ID of the mandate
   * @param details what was entered
   * @param upload the uploaded bytes
   * @return the stored document
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code DOCUMENT_LIMIT}
   * @throws ValidationFailedException {@code versionNumber}, {@code label}, {@code confirmed} or
   *     {@code file} with the reason
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 documents of the day
   */
  public Entry store(String mandateId, Details details, byte[] upload) {
    MandateDocument found = mandates.findOwnDocument(mandateId);
    Instant now = clock.instant();
    if (!LetterRules.addable(found, now)) {
      throw mandates.archivedChangeRejected(found, now);
    }
    requireConfirmed(found, details, now);
    String label =
        SignedDocumentRules.checkedLabel(
            details, closed(mandateId).stream().map(VersionHead::number).toList());
    limiter.consume(found.ownerId(), UsageKind.SIGNED_DOCUMENT_CHANGE);
    ScannedFile file = files.check(upload, "file");
    return inTransaction(mandate -> insert(mandate, details, label, file), found);
  }

  /**
   * Reads a document; the access is logged first (044 FR-011, FR-033).
   *
   * @param mandateId the public ID of the mandate
   * @param documentId the ID of the document
   * @return the document with its suggested file name
   * @throws ResourceNotAccessibleException without own mandate or document
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 readings in 10 minutes
   */
  public Delivery read(String mandateId, String documentId) {
    MandateDocument mandate = mandates.readOwn(mandateId).document();
    SignedDocument document =
        store.find(mandate, documentId).orElseThrow(ResourceNotAccessibleException::new);
    byte[] content =
        store.read(mandate, documentId).orElseThrow(ResourceNotAccessibleException::new);
    return new Delivery(
        document.fileName(mandate.mandateNumber()), new ScannedFile(document.mediaType(), content));
  }

  /**
   * Removes a document (044 FR-020, FR-021).
   *
   * @param mandateId the public ID of the mandate
   * @param documentId the ID of the document
   * @throws ResourceNotAccessibleException without own mandate or document
   * @throws StateConflictException {@code ARCHIVED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 changes of the day
   */
  public void remove(String mandateId, String documentId) {
    MandateDocument found = mandates.findOwnDocument(mandateId);
    Instant now = clock.instant();
    SignedDocument document =
        store.find(found, documentId).orElseThrow(ResourceNotAccessibleException::new);
    if (!SignedDocumentRules.removable(document, found, now)) {
      throw mandates.archivedChangeRejected(found, now);
    }
    inTransaction(
        mandate -> {
          limiter.consume(found.ownerId(), UsageKind.SIGNED_DOCUMENT_CHANGE);
          delete(mandate, documentId);
          return document;
        },
        found);
  }

  /**
   * Runs a change in one transaction with the claimed mandate. If the mandate was archived
   * meanwhile, the security event is recorded after the rollback, so it remains (044 FR-035).
   *
   * @param <T> type of the result
   * @param change the change
   * @param found the mandate as found before
   * @return the result of the change
   */
  private <T> T inTransaction(Function<MandateDocument, T> change, MandateDocument found) {
    try {
      return TransactionRetries.run(() -> transactions.execute(tx -> change.apply(claimed(found))));
    } catch (StateConflictException conflict) {
      if (ARCHIVED.equals(conflict.code())) {
        throw mandates.archivedChangeRejected(found, clock.instant());
      }
      throw conflict;
    }
  }

  /**
   * Reads the mandate again in the transaction and claims it.
   *
   * @param found the mandate as found before
   * @return the mandate as stored now, with its current data key
   * @throws ResourceNotAccessibleException if it was deleted or restricted meanwhile
   * @throws StateConflictException {@code ARCHIVED} if it was reduced meanwhile
   */
  private MandateDocument claimed(MandateDocument found) {
    UserId owner = found.ownerId();
    MandateDocument current =
        repository.findOwn(owner, found.id()).orElseThrow(ResourceNotAccessibleException::new);
    if (!repository.claimForDocuments(current)) {
      throw new StateConflictException(ARCHIVED);
    }
    return current;
  }

  /**
   * Stores document and change log entry; runs inside the transaction. The state is checked again,
   * because the mandate may have been archived while the file was uploaded.
   *
   * @param mandate the claimed mandate
   * @param details what was entered
   * @param label the checked label, or null
   * @param file the checked file
   * @return the stored document
   */
  private Entry insert(
      MandateDocument mandate, Details details, @Nullable String label, ScannedFile file) {
    Instant now = clock.instant();
    if (!LetterRules.addable(mandate, now)) {
      throw new StateConflictException(ARCHIVED);
    }
    requireConfirmed(mandate, details, now);
    SignedDocumentStore.Usage usage = store.usage(mandate.id());
    if (usage.count() >= MAX_DOCUMENTS || usage.bytes() + file.content().length > MAX_TOTAL_BYTES) {
      throw new StateConflictException("DOCUMENT_LIMIT");
    }
    SignedDocument document =
        new SignedDocument(
            RandomIds.next(),
            details.kind(),
            details.versionNumber(),
            label,
            file.mediaType(),
            file.content().length,
            now,
            archived(mandate, now));
    store.insert(mandate, document, file.content());
    record(mandate, ChangeAction.SIGNED_DOCUMENT_STORED, null, document.logValue(), now);
    return entry(document, mandate, now);
  }

  /**
   * Removes document and writes the change log entry; runs inside the transaction.
   *
   * @param mandate the claimed mandate
   * @param documentId the document
   * @throws ResourceNotAccessibleException if it was removed meanwhile
   * @throws StateConflictException {@code ARCHIVED} if the mandate was archived meanwhile
   */
  private void delete(MandateDocument mandate, String documentId) {
    Instant now = clock.instant();
    SignedDocument document =
        store.find(mandate, documentId).orElseThrow(ResourceNotAccessibleException::new);
    if (!SignedDocumentRules.removable(document, mandate, now)) {
      throw new StateConflictException(ARCHIVED);
    }
    store.remove(mandate.id(), documentId);
    record(mandate, ChangeAction.SIGNED_DOCUMENT_REMOVED, document.logValue(), null, now);
  }

  /**
   * Writes the change log entry, without label and content (044 FR-034).
   *
   * @param mandate the claimed mandate
   * @param action the action
   * @param before kind, version and ID of a removed document, or null
   * @param after kind, version and ID of a stored document, or null
   * @param now the time
   */
  private void record(
      MandateDocument mandate,
      ChangeAction action,
      @Nullable String before,
      @Nullable String after,
      Instant now) {
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(mandate.ownerId()),
            MandateService.SUBJECT_TYPE,
            mandate.id(),
            action,
            List.of(new FieldChange("signedDocument", before, after)),
            mandate.dataKey(),
            Map.of(),
            now));
  }

  /**
   * Requires the confirmation at an archived mandate (044 FR-021).
   *
   * @param mandate the mandate
   * @param details what was entered
   * @param now the current time
   * @throws ValidationFailedException {@code confirmed} with {@code REQUIRED}
   */
  private static void requireConfirmed(MandateDocument mandate, Details details, Instant now) {
    if (archived(mandate, now) && !details.confirmed()) {
      throw new ValidationFailedException(List.of(new FieldError("confirmed", "REQUIRED")));
    }
  }

  /**
   * Whether the mandate counts as archived.
   *
   * @param mandate the mandate
   * @param now the current time
   * @return true if so
   */
  private static boolean archived(MandateDocument mandate, Instant now) {
    return EffectiveStatus.of(mandate, now) == MandateStatus.ARCHIVED;
  }

  /**
   * The closed versions of a mandate, also the lifted ones: their signed certificate stays a proof.
   *
   * @param mandateId the mandate
   * @return the versions, the newest first
   */
  private List<VersionHead> closed(String mandateId) {
    return versions.allHeads(List.of(mandateId));
  }

  /**
   * A document with what is possible now.
   *
   * @param document the document
   * @param mandate its mandate
   * @param now the current time
   * @return the entry
   */
  private static Entry entry(SignedDocument document, MandateDocument mandate, Instant now) {
    return new Entry(
        document,
        SignedDocumentRules.removable(document, mandate, now),
        SignedDocumentRules.removableUntil(document, mandate, now));
  }
}
