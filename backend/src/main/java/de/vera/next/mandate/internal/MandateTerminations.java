package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.LiftedVersion.Reason;
import de.vera.next.mandate.internal.MandateService.CertificateChange;
import de.vera.next.mandate.internal.MandateService.TerminationChange;
import de.vera.next.mandate.internal.MandateService.TerminationGuard;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Termination, exclusion and revocation of own mandates and their correction (001 FR-027, FR-063 to
 * FR-065, FR-069, FR-072; 030 FR-001 to FR-009; 042 FR-011).
 *
 * <p>{@link MandateService#changeTerminations} checks caller, ownership, status and version and
 * stores every change with counted use and change log entry in one transaction.
 */
@Service
public class MandateTerminations {

  private final MandateService mandates;
  private final AcquirerTerminations acquirers;
  private final ZeroVersions zeroVersions;
  private final ContentProtection protection;
  private final Clock clock;

  /**
   * A termination or exclusion as the person confirmed it.
   *
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO text, for terminations
   * @param endsOn the day of the notice as ISO text, for exclusions
   * @param warned whether the person was warned that the mandate is archived at once
   */
  public record Confirmed(
      Termination.Kind kind,
      @Nullable String receivedOn,
      @Nullable String endsOn,
      boolean warned) {}

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param acquirers the period of a termination by the acquirer of the farm
   * @param zeroVersions the version of 0,00 € of a termination (045)
   * @param protection the encryption
   * @param clock time source
   */
  MandateTerminations(
      MandateService mandates,
      AcquirerTerminations acquirers,
      ZeroVersions zeroVersions,
      ContentProtection protection,
      Clock clock) {
    this.mandates = mandates;
    this.acquirers = acquirers;
    this.zeroVersions = zeroVersions;
    this.protection = protection;
    this.clock = clock;
  }

  /**
   * Shows the end of a termination and whether it archives at once; changes nothing (001 FR-027,
   * FR-069).
   *
   * @param id the public ID
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO text, for terminations
   * @param endsOn the day of the notice as ISO text, for exclusions
   * @return the decision of the rules
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code ALREADY_TERMINATED}
   * @throws ValidationFailedException if the input is invalid
   */
  public TerminationRules.Decision preview(
      String id, Termination.Kind kind, @Nullable String receivedOn, @Nullable String endsOn) {
    MandateDocument current = mandates.findOwnDocument(id);
    Instant now = clock.instant();
    if (EffectiveStatus.of(current, now) != MandateStatus.ACTIVE) {
      throw new StateConflictException("ARCHIVED");
    }
    requireNotTerminated(current, kind);
    return decide(current, new Confirmed(kind, receivedOn, endsOn, false), now);
  }

  /**
   * Records a termination or an exclusion after explicit confirmation.
   *
   * <p>A termination keeps the mandate active until the turn of the year after its end, unless that
   * already lies in the past; an exclusion archives at once and replaces an earlier termination
   * unless the acquirer gave it (042 FR-016); the earlier one stays visible (030 FR-004). Archiving
   * is final, so it happens only if the person was warned: the turn of the year may lie between the
   * preview and the confirmation.
   *
   * @param id the public ID
   * @param version the version the termination is based on
   * @param confirmed the termination or exclusion with the warning the person was shown
   * @return the mandate after the termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code
   *     ALREADY_TERMINATED} or {@code WOULD_ARCHIVE} without the warning
   * @throws ValidationFailedException if the input is invalid
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView terminate(String id, long version, Confirmed confirmed) {
    return mandates.changeTerminations(
        id,
        version,
        TerminationGuard.ACTIVE_ONLY,
        (current, now) -> {
          requireNotTerminated(current, confirmed.kind());
          TerminationRules.Decision decision = decide(current, confirmed, now);
          requireWarned(decision.archivesImmediately(), confirmed.warned());
          MandateStatus status =
              decision.archivesImmediately() ? MandateStatus.ARCHIVED : MandateStatus.ACTIVE;
          return change(
              status,
              TerminationHistory.of(current).terminated(decision.termination()),
              ChangeAction.TERMINATED,
              MandateChanges.between(
                  values(current.termination(), current.status()),
                  values(decision.termination(), status)),
              null);
        });
  }

  /**
   * Revokes the termination of an active mandate with the receipt of the revocation (001 FR-064,
   * 030 FR-001 to FR-004). An exclusion cannot be revoked, because it archives the mandate at once.
   * A version of 0,00 € is lifted, the version before applies again (045 FR-013).
   *
   * @param id the public ID
   * @param version the version the revocation is based on
   * @param receivedOn the receipt of the revocation as ISO text
   * @return the mandate without current termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or {@code
   *     NOT_TERMINATED}
   * @throws ValidationFailedException field {@code receivedOn} with {@code REQUIRED}, {@code
   *     FORMAT}, {@code DATE_RANGE} or {@code BEFORE_TERMINATION}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView revoke(String id, long version, @Nullable String receivedOn) {
    return mandates.changeTerminations(
        id,
        version,
        TerminationGuard.ACTIVE_ONLY,
        (current, now) -> {
          Termination revoked = requireTerminated(current);
          LocalDate revokedOn =
              TerminationRules.revocation(revoked, date("receivedOn", receivedOn), now);
          Map<String, String> after = values(null, MandateStatus.ACTIVE);
          after.put("termination.revokedOn", revokedOn.toString());
          return change(
              MandateStatus.ACTIVE,
              TerminationHistory.of(current).revoked(revokedOn),
              ChangeAction.TERMINATION_REVOKED,
              MandateChanges.between(values(revoked, current.status()), after),
              lift(current, Reason.REVOKED, now));
        });
  }

  /**
   * Removes the current termination, because it was recorded by mistake, with its letter (030
   * FR-006, FR-007). A version of 0,00 € is lifted with it (045 FR-015).
   *
   * @param id the public ID
   * @param version the version the correction is based on
   * @return the mandate without this termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or {@code
   *     NOT_TERMINATED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView removeErroneous(String id, long version) {
    return mandates.changeTerminations(
        id,
        version,
        TerminationGuard.ACTIVE_ONLY,
        (current, now) -> {
          Termination removed = requireTerminated(current);
          Map<String, String> before = values(removed, current.status());
          putLetter(before, LetterKind.TERMINATION, removed.receivedOn(), removed.letter());
          return change(
              MandateStatus.ACTIVE,
              TerminationHistory.of(current).withoutCurrent(),
              ChangeAction.TERMINATION_RECORDED_IN_ERROR,
              MandateChanges.between(before, values(null, MandateStatus.ACTIVE)),
              lift(current, Reason.RECORDED_IN_ERROR, now));
        });
  }

  /**
   * Undoes the last revocation, because it was recorded by mistake; its letter is deleted (030
   * FR-008). The termination counts again; if its end lies in an earlier year, the mandate is
   * archived at once. That is final, so it happens only if the person was warned: the turn of the
   * year may lie between showing the question and the confirmation. A termination by the acquirer
   * counts again only if it still rests on the last change of the policyholder (042 FR-016). A
   * version of 0,00 € the revocation lifted applies again unless another one followed (045 FR-016).
   *
   * @param id the public ID
   * @param version the version the correction is based on
   * @param warned whether the person was warned that the mandate is archived at once
   * @return the mandate with the termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code NOT_REVOKED} or
   *     {@code WOULD_ARCHIVE} without the warning
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView undoRevocation(String id, long version, boolean warned) {
    return mandates.changeTerminations(
        id,
        version,
        TerminationGuard.ACTIVE_ONLY,
        (current, now) -> {
          TerminationHistory history = TerminationHistory.of(current);
          PastTermination undone = history.undoableRevocation();
          StoredContent stored = protection.decrypt(current);
          if (undone == null || !acquirers.stillFounded(stored.content(), undone.termination())) {
            throw new StateConflictException("NOT_REVOKED");
          }
          boolean archives = TerminationRules.archives(undone.termination(), now);
          requireWarned(archives, warned);
          MandateStatus status = archives ? MandateStatus.ARCHIVED : MandateStatus.ACTIVE;
          Map<String, String> before = values(null, current.status());
          putIfPresent(before, "termination.revokedOn", undone.revokedOn());
          putLetter(before, LetterKind.REVOCATION, undone.revokedOn(), undone.revocationLetter());
          CertificateChange certificate =
              zeroVersions.reapply(current, stored, undone.termination());
          TerminationHistory after = history.withoutLastRevocation();
          return change(
              status,
              certificate == null ? after.withoutZeroVersion() : after,
              ChangeAction.REVOCATION_RECORDED_IN_ERROR,
              MandateChanges.between(before, values(undone.termination(), status)),
              certificate);
        });
  }

  /**
   * A change that counts against the changes of the day and stores no letter.
   *
   * @param status the stored status after the change
   * @param after the terminations after the change
   * @param action the action in the change log
   * @param changes the changed values
   * @param certificate the insurance certificate that applies again, or null if it stays (045)
   * @return the change
   */
  private static TerminationChange change(
      MandateStatus status,
      TerminationHistory after,
      ChangeAction action,
      List<FieldChange> changes,
      @Nullable CertificateChange certificate) {
    return new TerminationChange(
        status, after, action, changes, UsageKind.MANDATE_CHANGE, null, certificate);
  }

  /**
   * Lifts the version of 0,00 € of the current termination (045 FR-013, FR-015).
   *
   * @param current the stored mandate
   * @param reason why the termination no longer counts
   * @param now the time of the change
   * @return the insurance certificate that applies again, or null without such a version
   */
  private @Nullable CertificateChange lift(MandateDocument current, Reason reason, Instant now) {
    return zeroVersions.lift(current, protection.decrypt(current), reason, now);
  }

  /**
   * Refuses to archive a mandate without a warning, because that is final.
   *
   * @param archives whether the change archives the mandate at once
   * @param warned whether the person was warned of that
   * @throws StateConflictException {@code WOULD_ARCHIVE}
   */
  private static void requireWarned(boolean archives, boolean warned) {
    if (archives && !warned) {
      throw new StateConflictException("WOULD_ARCHIVE");
    }
  }

  /**
   * Allows a second termination only as exclusion, which replaces the first (001 FR-069). A
   * termination by the acquirer stays, because it decides who pays the contribution (042 FR-016).
   *
   * @param current the stored mandate
   * @param kind the kind of the new termination
   * @throws StateConflictException {@code ALREADY_TERMINATED}
   */
  private static void requireNotTerminated(MandateDocument current, Termination.Kind kind) {
    if (current.termination() != null
        && (kind != Termination.Kind.NON_PAYMENT || AcquirerTerminations.terminated(current))) {
      throw new StateConflictException("ALREADY_TERMINATED");
    }
  }

  /**
   * The current termination.
   *
   * @param current the stored mandate
   * @return its termination
   * @throws StateConflictException {@code NOT_TERMINATED}
   */
  private static Termination requireTerminated(MandateDocument current) {
    Termination termination = current.termination();
    if (termination == null) {
      throw new StateConflictException("NOT_TERMINATED");
    }
    return termination;
  }

  /**
   * Parses the dates and applies the termination rules.
   *
   * @param current the stored mandate
   * @param entered kind and dates as entered
   * @param now the current time
   * @return the decision
   * @throws ValidationFailedException if a date is malformed or a rule is broken
   */
  private TerminationRules.Decision decide(
      MandateDocument current, Confirmed entered, Instant now) {
    List<FieldError> errors = new ArrayList<>();
    LocalDate received = IsoDates.parse("receivedOn", entered.receivedOn(), errors);
    LocalDate ends = IsoDates.parse("endsOn", entered.endsOn(), errors);
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return TerminationRules.decide(
        entered.kind(), received, ends, now, acquirers.periodFor(current, entered.kind()));
  }

  /**
   * Parses one optional date.
   *
   * @param field the field name
   * @param text the date as ISO text
   * @return the date, or null if missing
   * @throws ValidationFailedException {@code FORMAT} if malformed
   */
  private static @Nullable LocalDate date(String field, @Nullable String text) {
    List<FieldError> errors = new ArrayList<>();
    LocalDate date = IsoDates.parse(field, text, errors);
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return date;
  }

  /**
   * Values of termination and status for the change log (001 data-model.md: change_log).
   *
   * @param termination the termination, or null
   * @param status the stored status
   * @return field path to value, in the order of the change log
   */
  private static Map<String, String> values(
      @Nullable Termination termination, MandateStatus status) {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("status", status.name());
    if (termination != null) {
      values.put("termination.kind", termination.kind().name());
      values.put("termination.endsOn", termination.endsOn().toString());
      putIfPresent(values, "termination.receivedOn", termination.receivedOn());
    }
    return values;
  }

  /**
   * Adds a date.
   *
   * @param values the values
   * @param field the field path
   * @param date the date, or null
   */
  private static void putIfPresent(
      Map<String, String> values, String field, @Nullable LocalDate date) {
    if (date != null) {
      values.put(field, date.toString());
    }
  }

  /**
   * Adds a letter.
   *
   * @param values the values
   * @param kind the kind of letter
   * @param receivedOn the receipt the letter proves
   * @param letter the letter, or null
   */
  private static void putLetter(
      Map<String, String> values,
      LetterKind kind,
      @Nullable LocalDate receivedOn,
      @Nullable LetterReference letter) {
    if (letter != null && receivedOn != null) {
      values.put(kind.field(), letter.logValue(receivedOn));
    }
  }
}
