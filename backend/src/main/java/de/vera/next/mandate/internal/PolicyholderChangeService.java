package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import de.vera.next.mandate.internal.MandateService.VersionStepResult;
import de.vera.next.mandate.internal.PolicyholderChange.Holder;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.MandateInputValidator.CheckedChange;
import de.vera.next.mandate.internal.web.PolicyholderChangeInput;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Change of the policyholder by transfer of the farm or succession (042 FR-001 to FR-006, FR-016).
 * The new policyholder is part of the open version from version 2; number, positions and everything
 * else of the mandate stay. {@link MandateService#versionStep} checks caller, ownership, status and
 * version and stores change, counted use and change log entry in one transaction.
 */
@Service
public class PolicyholderChangeService {

  private final MandateService mandates;
  private final MandateVersionStore versions;
  private final MandateInputValidator validator;
  private final ContentProtection protection;

  /**
   * Creates the service.
   *
   * @param mandates checks and storage of the steps
   * @param versions the closed versions, for the next number
   * @param validator check of the input
   * @param protection the encryption, for the name of the last closed version
   */
  PolicyholderChangeService(
      MandateService mandates,
      MandateVersionStore versions,
      MandateInputValidator validator,
      ContentProtection protection) {
    this.mandates = mandates;
    this.versions = versions;
    this.validator = validator;
    this.protection = protection;
  }

  /**
   * Records the change in the open version or replaces the one recorded there; without open version
   * the next one is opened (FR-003).
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param input the unchecked input
   * @return the mandate with the new policyholder
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code FIRST_VERSION}
   *     while version 1 is not closed, {@code TERMINATED} after a termination by the acquirer,
   *     {@code POLICYHOLDER_EDITED} if the open version already names somebody else, {@code ZEROED}
   *     after setting the terminated mandate to 0,00 € (045 FR-007)
   * @throws de.vera.next.shared.ValidationFailedException if the input is invalid
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView change(String id, long version, PolicyholderChangeInput input) {
    return mandates.versionStep(
        id,
        version,
        (current, stored, now) -> {
          requireNotTerminatedByAcquirer(current);
          OpenVersion open = current.openVersion();
          OpenVersion target = open == null ? next(current, now) : open;
          if (target.number() == 1) {
            throw new StateConflictException("FIRST_VERSION");
          }
          // Without the change of this version, if one is replaced.
          MandateContent before = stored.content().asOfVersion(target.number() - 1);
          if (open != null) {
            requireSameName(current, before);
          }
          CheckedChange checked = validator.validateChange(input, earliest(before));
          return new VersionStepResult(
              with(before, target.number(), checked),
              target,
              null,
              ChangeAction.POLICYHOLDER_CHANGED,
              open == null ? List.of(opened(target)) : List.of(),
              UsageKind.MANDATE_CHANGE,
              null,
              current.documentsHandedOverOn());
        });
  }

  /**
   * Takes the change of the open version back: name, contact, address and bank account of the
   * previous policyholder count again; the version stays open (FR-006).
   *
   * @param id the public ID
   * @param version the version the step is based on
   * @return the mandate with the previous policyholder
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code
   *     NO_POLICYHOLDER_CHANGE} without a change in an open version, {@code TERMINATED} after a
   *     termination by the acquirer
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView withdraw(String id, long version) {
    return mandates.versionStep(
        id,
        version,
        (current, stored, now) -> {
          OpenVersion open = current.openVersion();
          if (open == null || !stored.content().policyholderChangedIn(open.number())) {
            throw new StateConflictException("NO_POLICYHOLDER_CHANGE");
          }
          requireNotTerminatedByAcquirer(current);
          return new VersionStepResult(
              stored.content().asOfVersion(open.number() - 1),
              open,
              null,
              ChangeAction.POLICYHOLDER_CHANGE_WITHDRAWN,
              List.of(),
              UsageKind.MANDATE_CHANGE,
              null,
              current.documentsHandedOverOn());
        });
  }

  /**
   * The version that recording the change opens.
   *
   * @param current the mandate without open version
   * @param now the time of the step
   * @return the next version
   * @throws StateConflictException {@code FIRST_VERSION} without a closed version, {@code ZEROED}
   *     while a termination with a version of 0,00 € counts (045 FR-007)
   */
  private OpenVersion next(MandateDocument current, Instant now) {
    ZeroVersions.requireNotZeroed(current);
    return new OpenVersion(
        versions
            .nextNumber(current.id())
            .orElseThrow(() -> new StateConflictException("FIRST_VERSION")),
        now);
  }

  /**
   * Refuses a change if the open version already names somebody else than the last closed one:
   * address and bank account may then belong to the successor, and a direct debit would mix two
   * persons (SC-003).
   *
   * @param current the mandate
   * @param before the content without the change
   * @throws StateConflictException {@code POLICYHOLDER_EDITED}
   */
  private void requireSameName(MandateDocument current, MandateContent before) {
    Policyholder named = before.policyholder().withContact(null);
    versions
        .latest(current)
        .map(latest -> protection.decryptVersion(latest, current.dataKey()).content())
        .filter(closed -> !closed.policyholder().withContact(null).equals(named))
        .ifPresent(closed -> {
          throw new StateConflictException("POLICYHOLDER_EDITED");
        });
  }

  /**
   * The earliest day of the transfer (FR-002).
   *
   * @param before the content without the change
   * @return the start of the insurance or the day of the change before
   */
  private static LocalDate earliest(MandateContent before) {
    PolicyholderChange last = before.lastPolicyholderChange();
    return last == null || last.effectiveOn().isBefore(before.validFrom())
        ? before.validFrom()
        : last.effectiveOn();
  }

  /**
   * The content with the new policyholder.
   *
   * @param before the content with the previous policyholder
   * @param number the version of the change
   * @param checked the checked input
   * @return the content after the change
   */
  private static MandateContent with(MandateContent before, int number, CheckedChange checked) {
    Holder previous = before.holder();
    List<PolicyholderChange> changes = new ArrayList<>(before.policyholderChanges());
    changes.add(
        new PolicyholderChange(
            number, checked.reason(), checked.effectiveOn(), checked.knownOn(), null, previous));
    return before.withHolder(checked.holder(), changes);
  }

  /**
   * The change log field of an opened version, as at opening it alone.
   *
   * @param opened the version
   * @return the field
   */
  private static FieldChange opened(OpenVersion opened) {
    return new FieldChange("versionNumber", null, Integer.toString(opened.number()));
  }

  /**
   * Refuses every step at the change after a termination by the acquirer, which rests on it
   * (FR-016).
   *
   * @param current the mandate
   * @throws StateConflictException {@code TERMINATED}
   */
  private static void requireNotTerminatedByAcquirer(MandateDocument current) {
    if (AcquirerTerminations.terminated(current)) {
      throw new StateConflictException("TERMINATED");
    }
  }
}
