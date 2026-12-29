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
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Correction of a wrongly recorded handover of policy and statutes (039, Art. 16 GDPR). The new
 * date follows the same rule as at the closing of version 1, seen from the day of that closing. A
 * mandate without a stored date never gets one here (FR-010). The handover to a new policyholder is
 * corrected the same way, seen from the closing of the version of the change (042 FR-010).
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
  private final ContentProtection protection;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates checks and storage of changes
   * @param versions the closed versions, for the day of the closing
   * @param dates the rule for the date
   * @param protection the encryption, for the handovers to new policyholders
   * @param clock time source
   */
  HandoverCorrections(
      MandateService mandates,
      MandateVersionStore versions,
      HandoverDates dates,
      ContentProtection protection,
      Clock clock) {
    this.mandates = mandates;
    this.versions = versions;
    this.dates = dates;
    this.protection = protection;
    this.clock = clock;
  }

  /**
   * What the dialog needs before a correction (039 FR-004).
   *
   * @param earliest the first allowed day
   * @param latest the last allowed day, the day of the closing of the version
   * @param today today in Europe/Berlin
   * @param objectionPeriodDays the days after the handover in which an objection can be recorded
   */
  public record CorrectionRange(
      LocalDate earliest, LocalDate latest, LocalDate today, int objectionPeriodDays) {}

  /**
   * The allowed days for the correction at an own mandate; changes nothing.
   *
   * @param id the public ID
   * @param versionNumber the version whose handover is meant: 1 or one whose policyholder changed
   * @return the allowed days
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE} without a stored date or
   *     without this closed version
   */
  public CorrectionRange range(String id, int versionNumber) {
    Stored stored = stored(mandates.findOwnDocument(id), versionNumber);
    HandoverDates.Range range = dates.range(stored.closingDay());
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
   * @param entered which handover, the correct date and the reason
   * @return the mandate with the correct date
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code STALE_VERSION} or {@code HANDOVER_NOT_CORRECTABLE}
   * @throws ValidationFailedException field {@code documentsHandedOverOn} with {@code REQUIRED},
   *     {@code FORMAT}, {@code DATE_RANGE} or {@code NOT_CHANGED}, field {@code reason} with {@code
   *     REQUIRED}, {@code LENGTH} or {@code INVALID_CHARACTERS}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView correct(String id, long version, Entered entered) {
    return mandates.correctHandover(id, version, current -> checked(current, entered));
  }

  /**
   * A correction as entered.
   *
   * @param versionNumber the version whose handover is meant
   * @param handedOverOn the correct date as ISO text
   * @param reason the reason
   */
  public record Entered(int versionNumber, @Nullable String handedOverOn, @Nullable String reason) {

    /**
     * Hides the reason and the date.
     *
     * @return the version only
     */
    @Override
    public String toString() {
      return "Entered[version=" + versionNumber + "]";
    }
  }

  /**
   * A stored handover.
   *
   * @param handover the stored date
   * @param closingDay the day of the closing it belongs to
   * @param content the content that holds the date, or null for the handover of version 1
   */
  private record Stored(
      LocalDate handover, LocalDate closingDay, @Nullable StoredContent content) {}

  /**
   * Checks date and reason and reports the errors of both together.
   *
   * @param current the stored mandate
   * @param entered the entered correction
   * @return the checked correction
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE}
   * @throws ValidationFailedException with the errors of both fields
   */
  private HandoverChange checked(MandateDocument current, Entered entered) {
    Stored stored = stored(current, entered.versionNumber());
    List<FieldError> errors = new ArrayList<>();
    LocalDate date = dates.check(entered.handedOverOn(), stored.closingDay(), errors);
    if (date != null && date.equals(stored.handover())) {
      errors.add(new FieldError(HandoverDates.FIELD, "NOT_CHANGED"));
    }
    String text =
        MandateInputValidator.requiredMultilineText("reason", entered.reason(), MAX_REASON, errors);
    if (date == null || text == null || !errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    StoredContent content = stored.content();
    return new HandoverChange(
        entered.versionNumber(),
        stored.handover(),
        date,
        text,
        content == null
            ? null
            : new StoredContent(
                content.content().withPolicyholderHandover(entered.versionNumber(), date),
                content.totals()));
  }

  /**
   * The stored handover of a version and the day of its closing.
   *
   * @param mandate the stored mandate
   * @param versionNumber the version
   * @return the handover
   * @throws StateConflictException {@code HANDOVER_NOT_CORRECTABLE} without a stored date or
   *     without this closed version
   */
  private Stored stored(MandateDocument mandate, int versionNumber) {
    StoredContent content = versionNumber == 1 ? null : protection.decrypt(mandate);
    LocalDate handover =
        content == null
            ? mandate.documentsHandedOverOn()
            : content.content().policyholderChanges().stream()
                .filter(change -> change.versionNumber() == versionNumber)
                .map(PolicyholderChange::documentsHandedOverOn)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    if (handover == null) {
      throw notCorrectable();
    }
    LocalDate closingDay =
        versions
            .find(mandate.id(), versionNumber)
            .map(closed -> LocalDate.ofInstant(closed.closedAt(), BERLIN))
            .orElseThrow(HandoverCorrections::notCorrectable);
    return new Stored(handover, closingDay, content);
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
