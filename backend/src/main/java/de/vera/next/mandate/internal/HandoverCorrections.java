package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateService.HandoverChange;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Correction of a wrongly recorded handover of policy and statutes (039, Art. 16 GDPR). The new
 * date follows the same rule as at the closing of version 1, seen from the day of that closing. A
 * mandate without a stored date never gets one here (FR-010).
 */
@Service
public class HandoverCorrections {

  /** Longest reason in characters (039 FR-003). */
  private static final int MAX_REASON = 500;

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final MandateService mandates;
  private final MandateVersionStore versions;
  private final HandoverDates dates;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates checks and storage of changes
   * @param versions the closed versions, for the day of the closing of version 1
   * @param dates the rule for the date
   * @param clock time source
   */
  HandoverCorrections(
      MandateService mandates, MandateVersionStore versions, HandoverDates dates, Clock clock) {
    this.mandates = mandates;
    this.versions = versions;
    this.dates = dates;
    this.clock = clock;
  }

  /**
   * What the dialog needs before a correction (039 FR-004).
   *
   * @param earliest the first allowed day
   * @param latest the last allowed day, the day of the closing of version 1
   * @param today today in Europe/Berlin
   * @param objectionPeriodDays the days after the handover in which an objection can be recorded
   */
  public record CorrectionRange(
      LocalDate earliest, LocalDate latest, LocalDate today, int objectionPeriodDays) {}

  /**
   * The allowed days for the correction at an own mandate; changes and decrypts nothing.
   *
   * @param id the public ID
   * @return the allowed days
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE} without a stored date or
   *     without a closed version 1
   */
  public CorrectionRange range(String id) {
    HandoverDates.Range range = dates.range(closingDay(mandates.findOwnDocument(id)));
    return new CorrectionRange(
        range.earliest(),
        range.latest(),
        LocalDate.now(clock.withZone(BERLIN)),
        MandateDeadlines.OBJECTION_DAYS);
  }

  /**
   * Corrects the handover of an own mandate, also of a terminated or archived one.
   *
   * @param id the public ID
   * @param version the version the correction is based on
   * @param handedOverOn the correct date as ISO text
   * @param reason the reason
   * @return the mandate with the correct date
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code STALE_VERSION} or {@code HANDOVER_NOT_CORRECTABLE}
   * @throws ValidationFailedException field {@code documentsHandedOverOn} with {@code REQUIRED},
   *     {@code FORMAT}, {@code DATE_RANGE} or {@code NOT_CHANGED}, field {@code reason} with {@code
   *     REQUIRED}, {@code LENGTH} or {@code INVALID_CHARACTERS}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView correct(
      String id, long version, @Nullable String handedOverOn, @Nullable String reason) {
    return mandates.correctHandover(id, version, current -> checked(current, handedOverOn, reason));
  }

  /**
   * Checks date and reason and reports the errors of both together.
   *
   * @param current the stored mandate
   * @param handedOverOn the entered date
   * @param reason the entered reason
   * @return the checked correction
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE}
   * @throws ValidationFailedException with the errors of both fields
   */
  private HandoverChange checked(
      MandateDocument current, @Nullable String handedOverOn, @Nullable String reason) {
    LocalDate closingDay = closingDay(current);
    List<FieldError> errors = new ArrayList<>();
    LocalDate date = dates.check(handedOverOn, closingDay, errors);
    if (date != null && date.equals(current.documentsHandedOverOn())) {
      errors.add(new FieldError(HandoverDates.FIELD, "NOT_CHANGED"));
    }
    String text = MandateInputValidator.requiredMultilineText("reason", reason, MAX_REASON, errors);
    if (date == null || text == null || !errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new HandoverChange(date, text);
  }

  /**
   * The day of the closing of version 1 of a mandate with a stored date.
   *
   * @param mandate the stored mandate
   * @return the day in Europe/Berlin
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE} without a stored date or
   *     without a closed version 1
   */
  private LocalDate closingDay(MandateDocument mandate) {
    if (mandate.documentsHandedOverOn() == null) {
      throw notCorrectable();
    }
    return versions
        .find(mandate.id(), 1)
        .map(first -> LocalDate.ofInstant(first.closedAt(), BERLIN))
        .orElseThrow(HandoverCorrections::notCorrectable);
  }

  /**
   * The conflict of a mandate without a date that can be corrected.
   *
   * @return the conflict to throw
   */
  private static StateConflictException notCorrectable() {
    return new StateConflictException("HANDOVER_NOT_CORRECTABLE");
  }
}
