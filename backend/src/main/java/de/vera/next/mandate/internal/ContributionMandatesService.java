package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.RunningMandate;
import de.vera.next.mandate.internal.MandateVersions.CollectionStates;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reading of the running mandates for the collection of the contribution (009 FR-014; research R6;
 * 027 FR-020; research R2, R3).
 *
 * <p>Leaves out ended, restricted, reduced and deleted mandates in the database, so their content
 * is never decrypted, and hands out only the fields of {@link RunningMandate}. Archived mandates
 * count if their contract still ran on the reference day.
 */
@ConditionalOnWebApplication
@Service
class ContributionMandatesService implements ContributionMandates {

  /** Mandates read per round trip. */
  private static final int BATCH = 100;

  /** Last day of the contract, stored as ISO date, so text order is day order. */
  private static final String ENDS_ON = "termination.endsOn";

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
   * Hands the mandates that ran on a day to the sink, ordered by mandate number.
   *
   * @param referenceDate the day whose state counts
   * @param cutoff the cutoff for reductions, or {@code null}
   * @param sink receives each mandate
   */
  @Override
  public void forEachRunning(
      LocalDate referenceDate, @Nullable LocalDate cutoff, Consumer<RunningMandate> sink) {
    Instant now = clock.instant();
    try (Stream<Document> documents =
        mongo.stream(notEndedBefore(referenceDate), Document.class, MandateRepository.COLLECTION)) {
      documents.forEach(document -> {
        MandateDocument mandate = MandateDocument.fromBson(document);
        // Only the insurance certificate that applies on the day counts, never an open version
        // (020 FR-018); without one the mandate was no existing contract on that day.
        versions
            .collectionStates(mandate, referenceDate, cutoff)
            .filter(
                states -> !states.onReferenceDate().content().validFrom().isAfter(referenceDate))
            .ifPresent(states -> sink.accept(running(mandate, states, now)));
      });
    }
  }

  /**
   * Finds the mandates that may have run on a day; whether a version applied is not known here.
   *
   * @param referenceDate the day
   * @return the query, ordered by mandate number
   */
  private static Query notEndedBefore(LocalDate referenceDate) {
    return Query.query(
            where("status")
                .in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())
                .and(RetentionMarks.RESTRICTED_AT)
                .isNull()
                .and(RetentionMarks.REDUCED_AT)
                .isNull()
                .orOperator(where(ENDS_ON).isNull(), where(ENDS_ON).gte(referenceDate.toString())))
        .with(Sort.by("mandateNumber"))
        .cursorBatchSize(BATCH);
  }

  /**
   * Builds the handed out form: name and sums as on the reference day, address and bank account as
   * they are now (027 FR-020).
   *
   * @param mandate the mandate
   * @param states its states on the two days
   * @param now the current time
   * @return the running mandate
   */
  private RunningMandate running(MandateDocument mandate, CollectionStates states, Instant now) {
    MandateContent content =
        protection.decrypt(mandate).content().withCertificateOf(states.onReferenceDate().content());
    MandateContent.BankAccount account = content.directDebit() ? content.bankAccount() : null;
    return new RunningMandate(
        mandate.mandateNumber(),
        content.policyholder().displayName(),
        content.address().street(),
        content.address().houseNumber(),
        content.address().postalCode(),
        content.address().city(),
        states.onReferenceDate().totals().totalSumNew(),
        states.sumAtCutoff(),
        content.validFrom(),
        account == null ? null : account.accountHolder(),
        account == null ? null : account.iban(),
        EffectiveStatus.of(mandate, now) == MandateStatus.ARCHIVED);
  }
}
