package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.RunningMandate;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reading of the running mandates for the collection of the contribution (009 FR-014; research R6).
 *
 * <p>Reads only stored active mandates, decrypts each once and hands out the fields of {@link
 * RunningMandate}. Restricted and archived mandates are left out through the effective status.
 */
@ConditionalOnWebApplication
@Service
class ContributionMandatesService implements ContributionMandates {

  /** Mandates read per round trip. */
  private static final int BATCH = 100;

  private final MongoTemplate mongo;
  private final ContentProtection protection;
  private final MandateVersions versions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param protection decryption of the content
   * @param versions the effective state of the versions (020 FR-018)
   * @param clock time source
   */
  ContributionMandatesService(
      MongoTemplate mongo, ContentProtection protection, MandateVersions versions, Clock clock) {
    this.mongo = mongo;
    this.protection = protection;
    this.versions = versions;
    this.clock = clock;
  }

  /**
   * Hands the mandates running on a day to the sink, ordered by mandate number.
   *
   * @param day the day of creation
   * @param sink receives each mandate
   */
  @Override
  public void forEachRunning(LocalDate day, Consumer<RunningMandate> sink) {
    Query query =
        Query.query(where("status").is(MandateStatus.ACTIVE.name()))
            .with(Sort.by("mandateNumber"))
            .cursorBatchSize(BATCH);
    Instant now = clock.instant();
    try (Stream<Document> documents =
        mongo.stream(query, Document.class, MandateRepository.COLLECTION)) {
      documents.forEach(document -> {
        MandateDocument mandate = MandateDocument.fromBson(document);
        if (EffectiveStatus.of(mandate, now) != MandateStatus.ACTIVE) {
          return;
        }
        Termination termination = mandate.termination();
        if (termination != null && termination.endsOn().isBefore(day)) {
          return;
        }
        // Only the insurance certificate that applies on the day counts, never an open version
        // (020 FR-018); without one the mandate is no existing contract on that day.
        Optional<StoredContent> effective =
            versions.effective(mandate, protection.decrypt(mandate), day);
        if (effective.isEmpty()) {
          return;
        }
        StoredContent stored = effective.get();
        MandateContent content = stored.content();
        if (content.validFrom().isAfter(day)) {
          return;
        }
        MandateContent.BankAccount account = content.directDebit() ? content.bankAccount() : null;
        sink.accept(
            new RunningMandate(
                mandate.mandateNumber(),
                content.policyholder().name(),
                content.address().street(),
                content.address().houseNumber(),
                content.address().postalCode(),
                content.address().city(),
                stored.totals().totalSumNew(),
                content.validFrom(),
                account == null ? null : account.accountHolder(),
                account == null ? null : account.iban()));
      });
    }
  }
}
