package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.CollectionPeriod;
import de.vera.next.mandate.ContributionMandates;
import de.vera.next.mandate.RunningMandate;
import de.vera.next.mandate.internal.MandateVersions.CollectionStates;
import de.vera.next.mandate.internal.MandateVersions.PayerState;
import de.vera.next.mandate.internal.PolicyholderChanges.Payer;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reading of the running mandates for the collection of the contribution (009 FR-014; research R6;
 * 027 FR-020; research R2, R3; 042 FR-013 to FR-017).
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

  /** Kinds of termination by the acquirer of the farm. */
  private static final List<String> BY_ACQUIRER =
      Arrays.stream(Termination.Kind.values())
          .filter(Termination.Kind::byAcquirer)
          .map(Termination.Kind::name)
          .toList();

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
   * @param period the reference day, the cutoff and the fiscal year
   * @param sink receives each mandate
   */
  @Override
  public void forEachRunning(CollectionPeriod period, Consumer<RunningMandate> sink) {
    Instant now = clock.instant();
    try (Stream<Document> documents =
        mongo.stream(notEndedBefore(period), Document.class, MandateRepository.COLLECTION)) {
      documents.forEach(document -> {
        MandateDocument mandate = MandateDocument.fromBson(document);
        LocalDate day = countingDay(mandate, period.referenceDate());
        // Only the insurance certificate that applies on the day counts, never an open version
        // (020 FR-018); without one the mandate was no existing contract on that day.
        versions
            .collectionStates(mandate, day, period.cutoff())
            .filter(states -> !states.onReferenceDate().content().validFrom().isAfter(day))
            .filter(states -> !setToZeroInTime(mandate, states))
            .ifPresent(states -> sink.accept(running(mandate, states, period, now)));
      });
    }
  }

  /**
   * Whether the version of 0,00 € of a termination already applied at the cutoff for reductions;
   * then no contribution is due and the mandate is neither collected nor listed (045 FR-010). If it
   * applies only later, the total at the cutoff counts as for every reduction (027 FR-002).
   *
   * @param mandate the mandate
   * @param states its states on the two days
   * @return true if the mandate is left out
   */
  private static boolean setToZeroInTime(MandateDocument mandate, CollectionStates states) {
    Termination termination = mandate.termination();
    BigDecimal sumAtCutoff = states.sumAtCutoff();
    return termination != null
        && Objects.equals(termination.zeroVersion(), states.versionNumber())
        && (sumAtCutoff == null || sumAtCutoff.signum() == 0);
  }

  /**
   * The day whose state counts: the reference day, or the last day of a contract that ended before
   * it; the query lets only terminations by the acquirer through (042 FR-015).
   *
   * @param mandate the mandate
   * @param referenceDate the reference day
   * @return the day
   */
  private static LocalDate countingDay(MandateDocument mandate, LocalDate referenceDate) {
    Termination termination = mandate.termination();
    return termination != null && termination.endsOn().isBefore(referenceDate)
        ? termination.endsOn()
        : referenceDate;
  }

  /**
   * Finds the mandates that may have run on the reference day, and those that ended earlier in the
   * fiscal year by a termination of the acquirer; whether a version applied is not known here.
   *
   * @param period the days of the collection
   * @return the query, ordered by mandate number
   */
  private static Query notEndedBefore(CollectionPeriod period) {
    return Query.query(
            where("status")
                .in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())
                .and(RetentionMarks.RESTRICTED_AT)
                .isNull()
                .and(RetentionMarks.REDUCED_AT)
                .isNull()
                .orOperator(
                    where(ENDS_ON).isNull(),
                    where(ENDS_ON).gte(period.referenceDate().toString()),
                    where("termination.kind")
                        .in(BY_ACQUIRER)
                        .and(ENDS_ON)
                        .gte(period.yearStart().toString())))
        .with(Sort.by("mandateNumber"))
        .cursorBatchSize(BATCH);
  }

  /**
   * Builds the handed out form: sums as on the counting day, name, address and bank account of the
   * one who pays the fiscal year (027 FR-020, 042 FR-013).
   *
   * @param mandate the mandate
   * @param states its states on the two days
   * @param period the days of the collection
   * @param now the current time
   * @return the running mandate
   */
  private RunningMandate running(
      MandateDocument mandate, CollectionStates states, CollectionPeriod period, Instant now) {
    MandateContent content = protection.decrypt(mandate).content();
    Payer payer =
        PolicyholderChanges.payer(
            content, mandate.openVersion(), period.yearEnd(), mandate.termination());
    PayerState state = versions.payerState(mandate, content, payer, states);
    MandateContent.Address address = payer.data().address();
    MandateContent.BankAccount account = payer.data().bankAccount();
    return new RunningMandate(
        mandate.mandateNumber(),
        state.signedOn(),
        state.name(),
        address.street(),
        address.houseNumber(),
        address.postalCode(),
        address.city(),
        states.onReferenceDate().totals().totalSumNew(),
        states.sumAtCutoff(),
        account == null ? null : account.accountHolder(),
        account == null ? null : account.iban(),
        EffectiveStatus.of(mandate, now) == MandateStatus.ARCHIVED);
  }
}
