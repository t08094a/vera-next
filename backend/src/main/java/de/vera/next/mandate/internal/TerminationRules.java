package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.Termination.Kind;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Deadlines of terminations and exclusions (FR-027, FR-063, FR-065, FR-069; data-model.md:
 * mandates.termination; research R18).
 *
 * <p>Only the server computes the end of a termination: receipt until 30 September ends on 31
 * December of the same year, from 1 October on 31 December of the next year; a termination for
 * death is possible from 1 October only and ends on 31 December of the same year. The receipt is
 * the earliest one at the trusted person or the office; it lies neither in the future nor before 1
 * January of the previous year. An exclusion ends on the day of the notice, within the same bounds,
 * and archives at once. Calendar days follow Europe/Berlin.
 */
public final class TerminationRules {

  /** Time zone of all calendar rules. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** End of a contract year. */
  private static final MonthDay YEAR_END = MonthDay.of(12, 31);

  /** First day on which a receipt moves the end to the next year. */
  private static final MonthDay LATE_RECEIPT = MonthDay.of(10, 1);

  /** Utility class. */
  private TerminationRules() {}

  /**
   * Checks the input and computes the termination.
   *
   * @param kind the kind
   * @param receivedOn the receipt; required for terminations, not allowed for exclusions
   * @param endsOn the day of the notice; required for exclusions, not allowed otherwise
   * @param now the current time
   * @return the termination and whether it archives at once
   * @throws ValidationFailedException with every field error found
   */
  public static Decision decide(
      Kind kind, @Nullable LocalDate receivedOn, @Nullable LocalDate endsOn, Instant now) {
    LocalDate today = LocalDate.ofInstant(now, BERLIN);
    LocalDate earliest = today.minusYears(1).withDayOfYear(1);
    List<FieldError> errors = new ArrayList<>();
    Termination termination =
        kind == Kind.NON_PAYMENT
            ? exclusion(receivedOn, endsOn, earliest, today, errors)
            : termination(kind, receivedOn, endsOn, earliest, today, errors);
    if (termination == null) {
      throw new ValidationFailedException(errors);
    }
    return new Decision(termination, archives(termination, now));
  }

  /**
   * Whether a termination archives the mandate as soon as it counts (001 FR-065, FR-069).
   *
   * @param termination the termination
   * @param now the current time
   * @return true for an exclusion and if the contract ended in an earlier year
   */
  public static boolean archives(Termination termination, Instant now) {
    return termination.kind() == Kind.NON_PAYMENT
        || termination.endsOn().isBefore(EffectiveStatus.firstDayOfYear(now));
  }

  /**
   * Checks the receipt of a revocation (030 FR-001, FR-002): required, not in the future and not
   * before the receipt of the termination.
   *
   * @param revoked the termination to revoke
   * @param receivedOn the receipt of the revocation
   * @param now the current time
   * @return the checked receipt
   * @throws ValidationFailedException field {@code receivedOn} with {@code REQUIRED}, {@code
   *     DATE_RANGE} or {@code BEFORE_TERMINATION}
   */
  public static LocalDate revocation(
      Termination revoked, @Nullable LocalDate receivedOn, Instant now) {
    if (receivedOn == null) {
      throw wrongReceipt("REQUIRED");
    }
    if (receivedOn.isAfter(LocalDate.ofInstant(now, BERLIN))) {
      throw wrongReceipt("DATE_RANGE");
    }
    LocalDate terminatedOn = revoked.receivedOn();
    if (terminatedOn != null && receivedOn.isBefore(terminatedOn)) {
      throw wrongReceipt("BEFORE_TERMINATION");
    }
    return receivedOn;
  }

  /**
   * The refusal of a receipt.
   *
   * @param code the reason
   * @return the exception for the field {@code receivedOn}
   */
  private static ValidationFailedException wrongReceipt(String code) {
    return new ValidationFailedException(List.of(new FieldError("receivedOn", code)));
  }

  /**
   * An ordinary termination or one for death.
   *
   * @param kind the kind
   * @param receivedOn the receipt
   * @param endsOn must be missing
   * @param earliest earliest allowed receipt
   * @param today today
   * @param errors collected errors
   * @return the termination, or null if invalid
   */
  private static @Nullable Termination termination(
      Kind kind,
      @Nullable LocalDate receivedOn,
      @Nullable LocalDate endsOn,
      LocalDate earliest,
      LocalDate today,
      List<FieldError> errors) {
    if (endsOn != null) {
      errors.add(new FieldError("endsOn", "NOT_ALLOWED"));
    }
    if (receivedOn == null) {
      errors.add(new FieldError("receivedOn", "REQUIRED"));
      return null;
    }
    if (receivedOn.isBefore(earliest) || receivedOn.isAfter(today)) {
      errors.add(new FieldError("receivedOn", "DATE_RANGE"));
      return null;
    }
    boolean late = !MonthDay.from(receivedOn).isBefore(LATE_RECEIPT);
    if (kind == Kind.DEATH && !late) {
      errors.add(new FieldError("kind", "DEATH_ONLY_FROM_OCTOBER"));
    }
    if (!errors.isEmpty()) {
      return null;
    }
    int endYear = late && kind == Kind.ORDINARY ? receivedOn.getYear() + 1 : receivedOn.getYear();
    return new Termination(kind, YEAR_END.atYear(endYear), receivedOn);
  }

  /**
   * An exclusion for non-payment.
   *
   * @param receivedOn must be missing
   * @param endsOn the day of the notice
   * @param earliest earliest allowed day
   * @param today today
   * @param errors collected errors
   * @return the termination, or null if invalid
   */
  private static @Nullable Termination exclusion(
      @Nullable LocalDate receivedOn,
      @Nullable LocalDate endsOn,
      LocalDate earliest,
      LocalDate today,
      List<FieldError> errors) {
    if (receivedOn != null) {
      errors.add(new FieldError("receivedOn", "NOT_ALLOWED"));
    }
    if (endsOn == null) {
      errors.add(new FieldError("endsOn", "REQUIRED"));
    } else if (endsOn.isBefore(earliest) || endsOn.isAfter(today)) {
      errors.add(new FieldError("endsOn", "DATE_RANGE"));
    }
    if (!errors.isEmpty() || endsOn == null) {
      return null;
    }
    return new Termination(Kind.NON_PAYMENT, endsOn, null);
  }

  /**
   * Result of the rules.
   *
   * @param termination the termination to store
   * @param archivesImmediately whether the mandate is archived at once
   */
  public record Decision(Termination termination, boolean archivesImmediately) {}
}
