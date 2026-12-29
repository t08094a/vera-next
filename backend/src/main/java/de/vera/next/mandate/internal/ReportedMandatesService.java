package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.mandate.ReportedCertificate;
import de.vera.next.mandate.ReportedHead;
import de.vera.next.mandate.ReportedMandates;
import de.vera.next.mandate.ReportedVersion;
import de.vera.next.mandate.ReportedVersion.PositionCounts;
import de.vera.next.mandate.ReportedVersion.ReportedTermination;
import de.vera.next.mandate.ReportedVersion.SumChange;
import de.vera.next.mandate.internal.VersionSummary.Change;
import de.vera.next.mandate.internal.document.OutputComposer;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Implementation of {@link ReportedMandates} (046 research R3, R4): decrypts the snapshot of a
 * closed version and hands out only its fixed fields. Name and sums are those of the version, not
 * of today.
 */
@Service
@ConditionalOnWebApplication
class ReportedMandatesService implements ReportedMandates {

  private static final Logger LOG = LoggerFactory.getLogger(ReportedMandatesService.class);

  /** Field of the summary that marks a change of the policyholder (042 FR-007). */
  private static final String POLICYHOLDER_CHANGE = "policyholderChange.reason";

  /** The certificate once, without blank pages. */
  private static final OutputProfile CERTIFICATE =
      new OutputProfile(List.of(new OutputPart(OutputDocument.CERTIFICATE, 1)), false);

  private final MandateRepository mandates;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore storedDocuments;
  private final VersionDocuments documents;
  private final ContentProtection protection;
  private final OutputComposer composer;
  private final MandateService service;

  /**
   * Creates the service.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param storedDocuments the PDFs stored at closing
   * @param documents reads a stored PDF and checks it
   * @param protection decryption of the content
   * @param composer separates the certificate page
   * @param service records a damaged document
   */
  ReportedMandatesService(
      MandateRepository mandates,
      MandateVersionStore versions,
      MandateVersionDocumentStore storedDocuments,
      VersionDocuments documents,
      ContentProtection protection,
      OutputComposer composer,
      MandateService service) {
    this.mandates = mandates;
    this.versions = versions;
    this.storedDocuments = storedDocuments;
    this.documents = documents;
    this.protection = protection;
    this.composer = composer;
    this.service = service;
  }

  @Override
  public Map<Reference, Reading<ReportedHead>> heads(Collection<Reference> references) {
    Map<String, MandateDocument> found =
        mandates.available(references.stream().map(Reference::mandateId).toList()).stream()
            .collect(Collectors.toMap(MandateDocument::id, Function.identity()));
    Map<Reference, Reading<ReportedHead>> heads = new HashMap<>();
    for (Reference reference : references) {
      heads.computeIfAbsent(
          reference,
          wanted ->
              read(
                  found.get(wanted.mandateId()),
                  wanted.number(),
                  (mandate, version) ->
                      head(
                          mandate,
                          version,
                          protection.decryptVersion(version, mandate.dataKey()).content())));
    }
    return heads;
  }

  @Override
  public Reading<ReportedVersion> version(Reference reference) {
    return read(available(reference), reference.number(), this::reported);
  }

  @Override
  public Optional<ReportedCertificate> certificate(Reference reference, UserId reader) {
    MandateDocument mandate = available(reference);
    if (mandate == null) {
      return Optional.empty();
    }
    return storedDocuments
        .find(mandate.id(), reference.number())
        .map(stored -> {
          byte[] pdf =
              documents
                  .read(mandate, stored)
                  .orElseThrow(() -> {
                    service.recordDocumentIntegrityFailure(mandate.id(), reader);
                    return new StateConflictException("DOCUMENT_DAMAGED");
                  });
          return new ReportedCertificate(
              VersionOutputs.fileName(VersionOutputs.CERTIFICATE_FILE, mandate, reference.number()),
              composer.compose(pdf, Map.of(), CERTIFICATE));
        });
  }

  /**
   * The mandate of a version, if it may be shown.
   *
   * @param reference the version
   * @return the mandate, or {@code null}
   */
  private @Nullable MandateDocument available(Reference reference) {
    return mandates.available(List.of(reference.mandateId())).stream().findFirst().orElse(null);
  }

  /**
   * Reads a version. One that cannot be decrypted must not hide the others, so it is marked; its
   * failure could quote content, so only its type is logged.
   *
   * @param <T> what is read
   * @param mandate the mandate, {@code null} if unavailable
   * @param number the number of the version
   * @param reader reads the stored version
   * @return the reading
   */
  private <T> Reading<T> read(
      @Nullable MandateDocument mandate,
      int number,
      BiFunction<MandateDocument, MandateVersion, T> reader) {
    MandateVersion version =
        mandate == null ? null : versions.find(mandate.id(), number).orElse(null);
    if (mandate == null || version == null) {
      return new Reading<>(State.UNAVAILABLE, null);
    }
    try {
      return new Reading<>(State.AVAILABLE, reader.apply(mandate, version));
    } catch (DataAccessException | MongoException databaseFailure) {
      // The database fails for every mandate, so the request ends like any other.
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      LOG.warn(
          "reported_version_unreadable mandate={} version={} cause={}",
          mandate.id(),
          number,
          unreadable.getClass().getSimpleName());
      return new Reading<>(State.UNREADABLE, null);
    }
  }

  /**
   * What a list shows of a version.
   *
   * @param mandate the mandate
   * @param version the version
   * @param content its content
   * @return number, names and total
   */
  private static ReportedHead head(
      MandateDocument mandate, MandateVersion version, MandateContent content) {
    return new ReportedHead(
        mandate.mandateNumber(),
        mandate.ownerId(),
        content.policyholder().displayName(),
        version.totalSumNew());
  }

  /**
   * What a version changed.
   *
   * @param mandate the mandate
   * @param version the version
   * @return the changes
   */
  private ReportedVersion reported(MandateDocument mandate, MandateVersion version) {
    MandateContent content = protection.decryptVersion(version, mandate.dataKey()).content();
    VersionSummary summary = protection.decryptSummary(version, mandate.dataKey());
    boolean first = version.number() == 1;
    Termination termination = mandate.termination();
    LiftedVersion lifted = mandate.lifted(version.number());
    return new ReportedVersion(
        head(mandate, version, content),
        version.validFrom(),
        first ? null : version.totalSumPrevious(),
        sums(first ? null : previousSums(mandate, version.number()), content.insuredSums()),
        counts(summary),
        summary.values().stream().anyMatch(value -> POLICYHOLDER_CHANGE.equals(value.field())),
        storedDocuments.find(mandate.id(), version.number()).isPresent(),
        termination == null
            ? null
            : new ReportedTermination(
                termination.kind().name(), termination.receivedOn(), termination.endsOn()),
        lifted == null ? null : lifted.liftedAt());
  }

  /**
   * The insured sums of the version before; a lifted one does not count (045 FR-013).
   *
   * @param mandate the mandate
   * @param number the number of the version
   * @return its sums
   */
  private MandateContent.InsuredSums previousSums(MandateDocument mandate, int number) {
    MandateVersion previous =
        versions.counting(mandate).stream()
            .filter(version -> version.number() < number)
            .max(Comparator.comparingInt(MandateVersion::number))
            .orElseThrow(() -> new IllegalStateException("Previous version missing"));
    return protection.decryptVersion(previous, mandate.dataKey()).content().insuredSums();
  }

  /**
   * The insured sums that changed.
   *
   * @param before the sums before; {@code null} for version 1, which shows all above 0
   * @param after the sums of the version
   * @return the changes in contract order
   */
  private static List<SumChange> sums(
      MandateContent.@Nullable InsuredSums before, MandateContent.InsuredSums after) {
    Map<String, BigDecimal> old = before == null ? Map.of() : before.byField();
    List<SumChange> changes = new ArrayList<>();
    after
        .byField()
        .forEach((field, amount) -> {
          BigDecimal previous = old.get(field);
          if (amount.compareTo(previous == null ? BigDecimal.ZERO : previous) != 0) {
            changes.add(new SumChange(field, previous, amount));
          }
        });
    return changes;
  }

  /**
   * Counts the changed positions.
   *
   * @param summary the summary of the version
   * @return the counts
   */
  private static PositionCounts counts(VersionSummary summary) {
    Map<Change, Long> counts =
        summary.positions().stream()
            .collect(
                Collectors.groupingBy(VersionSummary.ItemChange::change, Collectors.counting()));
    return new PositionCounts(
        counts.getOrDefault(Change.ADDED, 0L).intValue(),
        counts.getOrDefault(Change.CHANGED, 0L).intValue(),
        counts.getOrDefault(Change.REMOVED, 0L).intValue());
  }
}
