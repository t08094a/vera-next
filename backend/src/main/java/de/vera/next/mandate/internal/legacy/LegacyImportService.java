package de.vera.next.mandate.internal.legacy;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateImports;
import de.vera.next.mandate.internal.MandateImports.NumberUse;
import de.vera.next.mandate.internal.legacy.LegacyMandate.Message;
import de.vera.next.organisation.LegacyImportSetting;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Preview and import of files of the old system VERA (024 FR-002 to FR-014, research R5, R7, R8).
 *
 * <p>Both steps are stateless: the preview stores nothing, the import receives the same file again
 * with a decision per file and repeats every check. A file is identified by the SHA-256 of its
 * encrypted bytes, so a changed file does not match an old decision. Each file is taken over in its
 * own transaction; an error of one file does not stop the others. Decrypted contents exist only in
 * memory, one file at a time; logs and security events carry numbers and reasons only.
 */
@Service
public class LegacyImportService {

  private static final Logger LOG = LoggerFactory.getLogger(LegacyImportService.class);

  /** Most decisions of one import: one per entry of a package. */
  static final int MAX_DECISIONS = LegacyPackageReader.MAX_ENTRIES;

  private static final int FIRST_NUMBER = 10_000;
  private static final int LAST_NUMBER = 99_999;

  private final LegacyImportSetting setting;
  private final LegacyImportKey key;
  private final LegacyPackageReader reader = new LegacyPackageReader();
  private final LegacyMandateMapper mapper;
  private final MandateImports imports;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param setting the switch of the administrators
   * @param key the key of the old system
   * @param mapper the mapping of a file to a mandate
   * @param imports creation and replacement of mandates
   * @param limiter the limit of 30 imports per hour
   * @param events the security events
   * @param clock the clock
   */
  @SuppressWarnings("TooManyParameters") // the collaborators of an import
  LegacyImportService(
      LegacyImportSetting setting,
      LegacyImportKey key,
      LegacyMandateMapper mapper,
      MandateImports imports,
      UsageLimiter limiter,
      SecurityEventLog events,
      Clock clock) {
    this.setting = setting;
    this.key = key;
    this.mapper = mapper;
    this.imports = imports;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Whether trusted persons may import now (024 FR-001).
   *
   * @return {@code true} if switched on with a configured key
   */
  public boolean enabled() {
    return key.decryptor().isPresent() && setting.enabled();
  }

  /** States of a file in the preview (024 data-model.md: LegacyPreviewEntry.status). */
  public enum Status {
    /** Can be taken over. */
    IMPORTABLE,
    /** An own mandate without closed version has the number: replace or skip. */
    DUPLICATE_OWN_OPEN,
    /** An own mandate with closed version has the number: only skip. */
    DUPLICATE_OWN_CLOSED,
    /** A mandate of another trusted person has the number. */
    NUMBER_TAKEN,
    /** The file cannot be taken over. */
    REJECTED
  }

  /**
   * A file in the preview (024 data-model.md: LegacyPreviewEntry).
   *
   * @param entryId SHA-256 of the encrypted file
   * @param entryName name in the package, only for the display
   * @param status what may happen with the file
   * @param needsMandateNumber whether the file has no valid mandate number
   * @param needsValidFrom whether the file has no print with „gültig ab“
   * @param mandateNumber the number of the file or the entered one, or {@code null}
   * @param policyholderName the name of the member
   * @param totalSumNew the total sum after the import
   * @param lastPrintTotal the total sum of the last print
   * @param validFrom „gültig ab“ of the last print
   * @param positionCount number of positions
   * @param notes hints
   * @param errors reasons of a rejection
   */
  public record PreviewEntry(
      String entryId,
      String entryName,
      Status status,
      boolean needsMandateNumber,
      boolean needsValidFrom,
      @Nullable Integer mandateNumber,
      @Nullable String policyholderName,
      @Nullable BigDecimal totalSumNew,
      @Nullable BigDecimal lastPrintTotal,
      @Nullable LocalDate validFrom,
      int positionCount,
      List<Message> notes,
      List<Message> errors) {

    /**
     * Names no values.
     *
     * @return the status only
     */
    @Override
    public String toString() {
      return "PreviewEntry[" + status + "]";
    }
  }

  /**
   * The preview of an upload.
   *
   * @param entries one entry per file
   * @param skipped names of entries that are no files of the old system
   */
  public record Preview(List<PreviewEntry> entries, List<String> skipped) {}

  /**
   * A mandate number entered in the preview for a file without valid number (024 FR-003).
   *
   * @param entryId the file
   * @param mandateNumber the entered number
   */
  public record Assignment(String entryId, int mandateNumber) {}

  /** What happens with a file (024 data-model.md: LegacyDecision.action). */
  public enum Action {
    /** Take over. */
    IMPORT,
    /** Do nothing. */
    SKIP,
    /** Replace the own mandate without closed version. */
    REPLACE
  }

  /**
   * The decision of the trusted person for a file (024 data-model.md: LegacyDecision).
   *
   * @param entryId the file
   * @param action what happens
   * @param validFrom „gültig ab“ for a file without print
   * @param mandateNumber the assigned number for a file without valid number
   * @param newNumber whether VERA gives a new number to a file without valid number
   */
  public record Decision(
      String entryId,
      Action action,
      @Nullable LocalDate validFrom,
      @Nullable Integer mandateNumber,
      boolean newNumber) {}

  /** The outcome of a file. */
  public enum Outcome {
    /** A new mandate. */
    IMPORTED,
    /** The own mandate was replaced. */
    REPLACED,
    /** Nothing happened. */
    SKIPPED,
    /** The file could not be taken over. */
    REJECTED
  }

  /**
   * The result of a file.
   *
   * @param entryId the file
   * @param outcome what happened
   * @param mandateId the mandate, if one was created or replaced
   * @param errors reasons of a rejection
   */
  public record Result(
      String entryId, Outcome outcome, @Nullable String mandateId, List<Message> errors) {}

  /**
   * Shows what an upload would take over; stores nothing (024 FR-003).
   *
   * @param upload the uploaded file
   * @param uploadName its name
   * @param assignments numbers entered for files without valid number
   * @return one entry per file
   * @throws LegacyImportDisabledException if the import is switched off
   * @throws StateConflictException {@code SETTINGS_INCOMPLETE} or {@code TRUSTED_PERSON_INCOMPLETE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 30 imports in the hour
   * @throws LegacyPackageRejectedException if the package is rejected as a whole
   */
  public Preview preview(byte[] upload, String uploadName, List<Assignment> assignments) {
    LegacyFileDecryptor decryptor = start();
    UserId owner = imports.requireCreationAllowed();
    limiter.consume(owner, UsageKind.LEGACY_IMPORT);
    Map<String, Integer> entered = new HashMap<>();
    for (Assignment assignment : assignments) {
      if (assignment.mandateNumber() < FIRST_NUMBER || assignment.mandateNumber() > LAST_NUMBER) {
        throw new ValidationFailedException(
            List.of(new FieldError("assignments.mandateNumber", "RANGE")));
      }
      entered.put(assignment.entryId(), assignment.mandateNumber());
    }
    List<PreviewEntry> entries = new ArrayList<>();
    List<String> skipped =
        read(
            owner,
            upload,
            uploadName,
            entry -> entries.add(previewOf(decryptor, owner, entry, entered, entries)));
    int rejected = (int) entries.stream().filter(e -> e.status() == Status.REJECTED).count();
    record(owner, "PREVIEW", entries.size(), entries.size() - rejected, 0, 0, rejected);
    LOG.info(
        "legacy_import_preview files={} rejected={} correlationId={}",
        entries.size(),
        rejected,
        CorrelationIds.current());
    return new Preview(List.copyOf(entries), skipped);
  }

  /**
   * Takes over the chosen files; each file in its own transaction (024 FR-005, FR-007, FR-010).
   *
   * @param upload the same file as in the preview
   * @param uploadName its name
   * @param decisions one decision per file; files without decision are skipped
   * @return one result per file
   * @throws LegacyImportDisabledException if the import is switched off
   * @throws StateConflictException {@code SETTINGS_INCOMPLETE} or {@code TRUSTED_PERSON_INCOMPLETE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 30 imports in the hour
   * @throws LegacyPackageRejectedException if the package is rejected as a whole
   * @throws ValidationFailedException if a decision does not fit its file
   */
  public List<Result> importFiles(byte[] upload, String uploadName, List<Decision> decisions) {
    LegacyFileDecryptor decryptor = start();
    UserId owner = imports.requireCreationAllowed();
    limiter.consume(owner, UsageKind.LEGACY_IMPORT);
    Map<String, Decision> byEntry = decisionsByEntry(decisions);
    Map<String, Integer> entered = new HashMap<>();
    for (Decision decision : decisions) {
      if (decision.mandateNumber() != null) {
        entered.put(decision.entryId(), decision.mandateNumber());
      }
    }
    // First pass: every decision must fit its file before anything is taken over.
    List<PreviewEntry> checked = new ArrayList<>();
    read(
        owner,
        upload,
        uploadName,
        entry -> checked.add(previewOf(decryptor, owner, entry, entered, checked)));
    requireFitting(byEntry, checked);
    // Second pass: one transaction per file.
    List<Result> results = new ArrayList<>();
    read(
        owner,
        upload,
        uploadName,
        entry -> results.add(take(decryptor, owner, entry, byEntry, checked)));
    int imported = count(results, Outcome.IMPORTED);
    int replaced = count(results, Outcome.REPLACED);
    int skippedFiles = count(results, Outcome.SKIPPED);
    int rejected = count(results, Outcome.REJECTED);
    record(owner, "IMPORT", results.size(), imported, replaced, skippedFiles, rejected);
    LOG.info(
        "legacy_import_performed files={} imported={} replaced={} skipped={} rejected={}"
            + " correlationId={}",
        results.size(),
        imported,
        replaced,
        skippedFiles,
        rejected,
        CorrelationIds.current());
    return List.copyOf(results);
  }

  /**
   * Checks the switch and returns the decryptor.
   *
   * @return the decryptor
   * @throws LegacyImportDisabledException if the import is switched off or has no key
   */
  private LegacyFileDecryptor start() {
    LegacyFileDecryptor decryptor = key.decryptor().orElse(null);
    if (decryptor == null || !setting.enabled()) {
      throw new LegacyImportDisabledException();
    }
    return decryptor;
  }

  /**
   * Reads the upload; a rejected package is recorded with its reason.
   *
   * @param owner the trusted person
   * @param upload the uploaded bytes
   * @param uploadName the name of the upload
   * @param each receives each file
   * @return the names of skipped entries
   */
  private List<String> read(
      UserId owner, byte[] upload, String uploadName, Consumer<LegacyPackageReader.Entry> each) {
    try {
      return reader.read(upload, uploadName, each);
    } catch (LegacyPackageRejectedException rejected) {
      events.record(
          new SecurityEvent(
              clock.instant(),
              SecurityEventType.LEGACY_IMPORT_REJECTED,
              owner,
              sourceAddress(),
              CorrelationIds.current(),
              List.of(),
              null,
              Map.of(SecurityEvent.DETAIL_REASON, rejected.reason()),
              null));
      LOG.info(
          "legacy_import_rejected reason={} correlationId={}",
          rejected.reason(),
          CorrelationIds.current());
      throw rejected;
    }
  }

  /**
   * Decrypts, maps and judges one file; the plain text is overwritten right after the mapping.
   *
   * @param decryptor the decryptor
   * @param owner the trusted person
   * @param entry the file
   * @param entered numbers entered for files without valid number
   * @param before the entries before, to find numbers twice in one package
   * @return the entry of the preview
   */
  private PreviewEntry previewOf(
      LegacyFileDecryptor decryptor,
      UserId owner,
      LegacyPackageReader.Entry entry,
      Map<String, Integer> entered,
      List<PreviewEntry> before) {
    LegacyMandate mapped = map(decryptor, entry, null);
    MandateContent content = mapped.content();
    List<Message> errors = new ArrayList<>(mapped.errors());
    if (content != null) {
      try {
        imports.check(content);
      } catch (ValidationFailedException invalid) {
        invalid.errors().forEach(e -> errors.add(message(e)));
      }
    }
    Integer number =
        mapped.mandateNumber() != null ? mapped.mandateNumber() : entered.get(entry.id());
    Status status = Status.REJECTED;
    if (errors.isEmpty()) {
      status = number == null ? Status.IMPORTABLE : status(imports.use(owner, number));
      if (number != null
          && before.stream().anyMatch(other -> number.equals(other.mandateNumber()))) {
        status = Status.REJECTED;
        errors.add(new Message("NUMBER_TWICE_IN_PACKAGE", number.toString()));
      }
    }
    return new PreviewEntry(
        entry.id(),
        entry.name(),
        status,
        mapped.mandateNumber() == null && content != null,
        mapped.printValidFrom() == null && content != null,
        number,
        mapped.policyholderName(),
        content == null ? null : content.insuredSums().total(),
        mapped.lastPrintTotal(),
        mapped.printValidFrom(),
        content == null ? 0 : content.positions().size(),
        mapped.notes(),
        errors);
  }

  /**
   * Decrypts and maps one file.
   *
   * @param decryptor the decryptor
   * @param entry the file
   * @param validFrom „gültig ab“ entered for a file without print
   * @return the mapped file, or a rejection without contents
   */
  private LegacyMandate map(
      LegacyFileDecryptor decryptor,
      LegacyPackageReader.Entry entry,
      @Nullable LocalDate validFrom) {
    byte[] encrypted = entry.content();
    if (entry.error() != null || encrypted == null) {
      return LegacyMandate.rejected(entry.error() == null ? "TOO_LARGE" : entry.error());
    }
    byte[] plain = null;
    try {
      plain = decryptor.decrypt(encrypted);
      return mapper.map(plain, validFrom);
    } catch (LegacyFileUnreadableException unreadable) {
      return LegacyMandate.rejected(LegacyFileUnreadableException.FILE_UNREADABLE);
    } finally {
      if (plain != null) {
        Arrays.fill(plain, (byte) 0);
      }
    }
  }

  /**
   * An error of the checks of the mandate as message of the preview.
   *
   * @param error the field error
   * @return {@code CONTENT_TOO_LARGE} for a mandate too large to store, else {@code INVALID_FIELDS}
   *     with the field
   */
  private static Message message(FieldError error) {
    return "CONTENT_TOO_LARGE".equals(error.code())
        ? new Message("CONTENT_TOO_LARGE", null)
        : new Message("INVALID_FIELDS", error.field());
  }

  /**
   * The status of a file by the use of its number.
   *
   * @param use the use
   * @return the status
   */
  private static Status status(NumberUse use) {
    return switch (use) {
      case FREE -> Status.IMPORTABLE;
      case OWN_OPEN -> Status.DUPLICATE_OWN_OPEN;
      case OWN_CLOSED -> Status.DUPLICATE_OWN_CLOSED;
      case TAKEN -> Status.NUMBER_TAKEN;
    };
  }

  /**
   * One decision per file, at most as many as entries of a package.
   *
   * @param decisions the decisions
   * @return the decisions by file
   * @throws ValidationFailedException if a file has two decisions or there are too many
   */
  private static Map<String, Decision> decisionsByEntry(List<Decision> decisions) {
    if (decisions.size() > MAX_DECISIONS) {
      throw new ValidationFailedException(List.of(new FieldError("decisions", "TOO_MANY")));
    }
    Map<String, Decision> byEntry = new HashMap<>();
    for (int i = 0; i < decisions.size(); i++) {
      Decision decision = decisions.get(i);
      if (byEntry.put(decision.entryId(), decision) != null) {
        throw new ValidationFailedException(
            List.of(new FieldError("decisions[" + i + "].entryId", "DUPLICATE")));
      }
    }
    return byEntry;
  }

  /**
   * Checks every decision against its file (024 contracts/api.md): a matching file, replacing only
   * where allowed, „gültig ab“ exactly where the file has no print, a number or „new number“
   * exactly where the file has no valid one.
   *
   * @param decisions the decisions by file
   * @param entries the files with their state
   * @throws ValidationFailedException with the first misfit of each decision
   */
  private static void requireFitting(Map<String, Decision> decisions, List<PreviewEntry> entries) {
    Map<String, PreviewEntry> byId = new HashMap<>();
    entries.forEach(entry -> byId.putIfAbsent(entry.entryId(), entry));
    List<FieldError> errors = new ArrayList<>();
    for (Decision decision : decisions.values()) {
      PreviewEntry entry = byId.get(decision.entryId());
      String field = "decisions." + decision.entryId();
      if (entry == null) {
        errors.add(new FieldError(field + ".entryId", "NOT_FOUND"));
        continue;
      }
      if (decision.action() == Action.SKIP) {
        continue;
      }
      if (decision.action() == Action.REPLACE && entry.status() != Status.DUPLICATE_OWN_OPEN) {
        errors.add(new FieldError(field + ".action", "REPLACE_NOT_ALLOWED"));
      }
      if (entry.needsValidFrom() != (decision.validFrom() != null)) {
        errors.add(
            new FieldError(
                field + ".validFrom", entry.needsValidFrom() ? "REQUIRED" : "NOT_ALLOWED"));
      }
      boolean hasNumber = decision.mandateNumber() != null;
      if (entry.needsMandateNumber()) {
        if (hasNumber == decision.newNumber()
            || (decision.newNumber() && decision.action() == Action.REPLACE)) {
          errors.add(new FieldError(field + ".mandateNumber", "NUMBER_OR_NEW_NUMBER"));
        }
      } else if (hasNumber || decision.newNumber()) {
        errors.add(new FieldError(field + ".mandateNumber", "NOT_ALLOWED"));
      }
      Integer number = decision.mandateNumber();
      if (number != null && (number < FIRST_NUMBER || number > LAST_NUMBER)) {
        errors.add(new FieldError(field + ".mandateNumber", "RANGE"));
      }
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
  }

  /**
   * Takes over one file according to its decision, in its own transaction.
   *
   * @param decryptor the decryptor
   * @param owner the trusted person
   * @param entry the file
   * @param decisions the decisions by file
   * @param checked the files with their state of the first pass
   * @return the result of the file
   */
  private Result take(
      LegacyFileDecryptor decryptor,
      UserId owner,
      LegacyPackageReader.Entry entry,
      Map<String, Decision> decisions,
      List<PreviewEntry> checked) {
    Decision decision = decisions.get(entry.id());
    PreviewEntry state =
        checked.stream().filter(e -> e.entryId().equals(entry.id())).findFirst().orElse(null);
    if (decision == null || decision.action() == Action.SKIP || state == null) {
      return new Result(entry.id(), Outcome.SKIPPED, null, List.of());
    }
    if (state.status() == Status.REJECTED) {
      return new Result(entry.id(), Outcome.REJECTED, null, state.errors());
    }
    if (decision.action() == Action.IMPORT && state.status() != Status.IMPORTABLE) {
      return new Result(
          entry.id(), Outcome.REJECTED, null, List.of(new Message(state.status().name(), null)));
    }
    LegacyMandate mapped = map(decryptor, entry, decision.validFrom());
    MandateContent content = mapped.content();
    if (content == null) {
      return new Result(entry.id(), Outcome.REJECTED, null, mapped.errors());
    }
    BigDecimal previous =
        mapped.lastPrintTotal() == null ? BigDecimal.ZERO : mapped.lastPrintTotal();
    Integer number = decision.newNumber() ? null : state.mandateNumber();
    try {
      if (decision.action() == Action.REPLACE) {
        String id =
            imports
                .replaceable(owner, java.util.Objects.requireNonNull(number))
                .orElseThrow(() -> new StateConflictException("NOT_REPLACEABLE"));
        imports.replace(owner, id, content, previous);
        return new Result(entry.id(), Outcome.REPLACED, id, List.of());
      }
      String id = imports.create(owner, number, content, previous);
      return new Result(entry.id(), Outcome.IMPORTED, id, List.of());
    } catch (StateConflictException conflict) {
      return new Result(
          entry.id(), Outcome.REJECTED, null, List.of(new Message(conflict.code(), null)));
    } catch (ValidationFailedException invalid) {
      List<Message> errors = new ArrayList<>();
      invalid.errors().forEach(e -> errors.add(message(e)));
      return new Result(entry.id(), Outcome.REJECTED, null, errors);
    }
  }

  /**
   * Counts results of one outcome.
   *
   * @param results the results
   * @param outcome the outcome
   * @return the number
   */
  private static int count(List<Result> results, Outcome outcome) {
    return (int) results.stream().filter(r -> r.outcome() == outcome).count();
  }

  /**
   * Records the numbers of a preview or an import; never contents or names (024 FR-013).
   *
   * @param owner the trusted person
   * @param action PREVIEW or IMPORT
   * @param files number of files
   * @param imported number of imported files
   * @param replaced number of replaced mandates
   * @param skipped number of skipped files
   * @param rejected number of rejected files
   */
  @SuppressWarnings("TooManyParameters") // the counts of an import
  private void record(
      UserId owner,
      String action,
      int files,
      int imported,
      int replaced,
      int skipped,
      int rejected) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.LEGACY_IMPORT_PERFORMED,
            owner,
            sourceAddress(),
            CorrelationIds.current(),
            List.of(),
            null,
            Map.of(
                SecurityEvent.DETAIL_ACTION, action,
                SecurityEvent.DETAIL_FILES, Integer.toString(files),
                SecurityEvent.DETAIL_IMPORTED, Integer.toString(imported),
                SecurityEvent.DETAIL_REPLACED, Integer.toString(replaced),
                SecurityEvent.DETAIL_SKIPPED, Integer.toString(skipped),
                SecurityEvent.DETAIL_REJECTED, Integer.toString(rejected)),
            null));
  }

  /**
   * Address of the current request.
   *
   * @return the remote address, or {@code null} outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }
}
