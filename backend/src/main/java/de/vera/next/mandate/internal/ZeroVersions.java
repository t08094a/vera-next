package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.ContributionFloors.Floor;
import de.vera.next.mandate.internal.LiftedVersion.Reason;
import de.vera.next.mandate.internal.MandateService.CertificateChange;
import de.vera.next.mandate.internal.MandateService.VersionStepResult;
import de.vera.next.organisation.VersionRules;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Sets a terminated mandate to 0,00 € before the contract ends (spec 045). One step closes a
 * version without positions and sums; its number is kept with the termination. While it counts, no
 * other version can be opened. When the termination is revoked or was recorded by mistake, the
 * version is lifted and the insurance certificate of the version before applies again.
 */
@Service
public class ZeroVersions {

  private final MandateService mandates;
  private final MandateVersionStore store;
  private final MandateVersions versions;
  private final VersionDocuments documents;
  private final VersionRules rules;
  private final ContributionFloors floors;

  /**
   * Creates the service.
   *
   * @param mandates checks and storage of the steps
   * @param store the closed versions
   * @param versions builds and reads the snapshots of the versions
   * @param documents creates the PDF of the version
   * @param rules the limit of the valid-from date (020 FR-019)
   * @param floors the totals at the cutoffs for reductions (027)
   */
  ZeroVersions(
      MandateService mandates,
      MandateVersionStore store,
      MandateVersions versions,
      VersionDocuments documents,
      VersionRules rules,
      ContributionFloors floors) {
    this.mandates = mandates;
    this.store = store;
    this.versions = versions;
    this.documents = documents;
    this.rules = rules;
    this.floors = floors;
  }

  /**
   * The days the insurance cover may end on and the totals at the cutoffs, for the dialog.
   *
   * @param earliest today or the valid-from date of the last version, whichever is later
   * @param latest the end of the contract or the limit of the settings, whichever is earlier
   * @param floors the totals at the cutoffs of the fiscal years between them, oldest first
   */
  public record Options(LocalDate earliest, LocalDate latest, List<Floor> floors) {}

  /**
   * The version that sets a mandate to 0,00 € and the one that applies again after a revocation
   * (contracts/openapi.yaml: ZeroVersion).
   *
   * @param number the number of the version of 0,00 €
   * @param validFrom from when there is no insurance cover
   * @param previousNumber the number of the version before
   * @param previousValidFrom from when the version before applies
   */
  public record Zeroed(
      int number, LocalDate validFrom, int previousNumber, LocalDate previousValidFrom) {}

  /**
   * The version of 0,00 € that the last revocation lifted (contracts/openapi.yaml:
   * Mandate.revocationUndo.zeroVersion).
   *
   * @param number its number
   * @param validFrom from when there was no insurance cover
   * @param appliesAgain whether it applies again if the revocation was recorded by mistake
   */
  public record Lifted(int number, LocalDate validFrom, boolean appliesAgain) {}

  /**
   * Shows when the mandate can be set to 0,00 € (FR-002, FR-004); the read is recorded before.
   *
   * @param id the public ID
   * @return the possible days and the totals at the cutoffs
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException as {@link #set}, without {@code STALE_VERSION}
   */
  public Options options(String id) {
    MandateView view = mandates.readOwn(id);
    if (view.status() != MandateStatus.ACTIVE) {
      throw new StateConflictException("ARCHIVED");
    }
    Window window = window(view.document(), view.stored());
    return new Options(
        window.earliest(),
        window.latest(),
        floors.between(view.document(), window.earliest(), window.latest()));
  }

  /**
   * Sets the mandate to 0,00 € (FR-001 to FR-008): closes a version without positions and with all
   * insured sums at 0,00 €. Groups, rooms, buildings, remarks and master data stay, and so do the
   * photos, which a revocation needs again (FR-009).
   *
   * @param id the public ID
   * @param version the version the step is based on
   * @param validFrom from when there is no insurance cover, as ISO text
   * @return the mandate after the step
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code NOT_TERMINATED},
   *     {@code ZEROED}, {@code CONTRACT_ENDED} if no day is left, {@code VERSION_ALREADY_OPEN},
   *     {@code NOTHING_INSURED}, and those of {@link VersionDocuments#create}
   * @throws ValidationFailedException field {@code validFrom} with {@code REQUIRED}, {@code FORMAT}
   *     or {@code DATE_RANGE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView set(String id, long version, @Nullable String validFrom) {
    return mandates.versionStep(
        id,
        version,
        (current, before, now) -> {
          Window window = window(current, before);
          LocalDate from = window.require(validFrom);
          MandateContent content = before.content().withoutInsuredValues();
          StoredContent stored =
              new StoredContent(content, before.totals().afterChange(content.insuredSums()));
          VersionSummary summary =
              VersionChanges.between(
                  versions.snapshot(current, window.previous()).content(), content);
          int number = store.nextNumber(id).orElseThrow();
          MandateVersion closed =
              versions.closed(current, new OpenVersion(number, now), now, from, summary, stored);
          return new VersionStepResult(
              content,
              null,
              closed,
              ChangeAction.MANDATE_ZEROED,
              List.of(
                  new FieldChange("versionNumber", null, Integer.toString(number)),
                  new FieldChange("versionValidFrom", null, from.toString())),
              UsageKind.MANDATE_CHANGE,
              documents.create(current, closed, stored),
              current.documentsHandedOverOn(),
              true);
        });
  }

  /**
   * The version that currently sets the mandate to 0,00 €, for the mandate page (FR-007).
   *
   * @param mandate the mandate
   * @return the version and the one before, or empty if the mandate is not set to 0,00 €
   */
  public Optional<Zeroed> describe(MandateDocument mandate) {
    Integer number = zeroVersion(mandate.termination());
    if (number == null) {
      return Optional.empty();
    }
    MandateVersion previous = before(mandate, number);
    return store
        .find(mandate.id(), number)
        .map(zero -> new Zeroed(number, zero.validFrom(), previous.number(), previous.validFrom()));
  }

  /**
   * The content of the version that applies again if the termination of a mandate set to 0,00 € is
   * revoked, for the photos it needs then (FR-009).
   *
   * @param mandate the mandate with its content
   * @return the content, or empty if the mandate is not set to 0,00 €
   */
  Optional<MandateContent> contentBefore(MandateDocument mandate) {
    Integer number = zeroVersion(mandate.termination());
    return number == null
        ? Optional.empty()
        : Optional.of(versions.snapshot(mandate, before(mandate, number)).content());
  }

  /**
   * The version of 0,00 € that the last revocation lifted, for the question before undoing it
   * (FR-017).
   *
   * @param mandate the mandate
   * @param revoked the revoked termination
   * @return the version, or empty if the revocation lifted none
   */
  public Optional<Lifted> lifted(MandateDocument mandate, Termination revoked) {
    Integer number = zeroVersion(revoked);
    return number == null
        ? Optional.empty()
        : store
            .find(mandate.id(), number)
            .map(zero -> new Lifted(number, zero.validFrom(), appliesAgain(mandate, number)));
  }

  /**
   * Lifts the version of 0,00 € of the current termination: the insurance certificate of the
   * version before applies again as closed then, the master data stay as they are now (FR-013,
   * FR-015).
   *
   * @param current the mandate
   * @param stored its decrypted content
   * @param reason why the termination no longer counts
   * @param now the time of the change
   * @return the insurance certificate after the change, or null if the mandate is not set to 0,00 €
   */
  @Nullable CertificateChange lift(
      MandateDocument current, StoredContent stored, Reason reason, Instant now) {
    Integer number = zeroVersion(current.termination());
    if (number == null) {
      return null;
    }
    List<LiftedVersion> lifted = new ArrayList<>(current.liftedVersions());
    lifted.add(new LiftedVersion(number, now, reason));
    return certificate(
        current,
        stored,
        before(current, number),
        lifted,
        new FieldChange("versionLifted", null, Integer.toString(number)));
  }

  /**
   * Lets the version of 0,00 € apply again after its revocation was recorded by mistake, unless
   * another version was opened or closed since (FR-016).
   *
   * @param current the mandate
   * @param stored its decrypted content
   * @param revoked the termination that counts again
   * @return the insurance certificate after the change, or null if the version stays lifted or
   *     there is none
   */
  @Nullable CertificateChange reapply(
      MandateDocument current, StoredContent stored, Termination revoked) {
    Integer number = zeroVersion(revoked);
    if (number == null || !appliesAgain(current, number)) {
      return null;
    }
    return certificate(
        current,
        stored,
        store.find(current.id(), number).orElseThrow(),
        current.liftedVersions().stream().filter(lifted -> lifted.number() != number).toList(),
        new FieldChange("versionLifted", Integer.toString(number), null));
  }

  /**
   * Refuses a new version while the mandate is set to 0,00 € (FR-007).
   *
   * @param current the mandate
   * @throws StateConflictException {@code ZEROED}
   */
  static void requireNotZeroed(MandateDocument current) {
    if (zeroVersion(current.termination()) != null) {
      throw new StateConflictException("ZEROED");
    }
  }

  /**
   * The version of 0,00 € that belongs to a termination.
   *
   * @param termination the termination, or null
   * @return its number, or null
   */
  private static @Nullable Integer zeroVersion(@Nullable Termination termination) {
    return termination == null ? null : termination.zeroVersion();
  }

  /**
   * Whether a lifted version of 0,00 € would apply again: nothing was opened or closed after it.
   *
   * @param mandate the mandate
   * @param number the number of the lifted version
   * @return true if it is still the last version
   */
  private boolean appliesAgain(MandateDocument mandate, int number) {
    return mandate.openVersion() == null
        && store.nextNumber(mandate.id()).orElseThrow() == number + 1;
  }

  /**
   * The last version that counts before a version of 0,00 €.
   *
   * @param mandate the mandate
   * @param number the number of the version of 0,00 €
   * @return the version before
   */
  private MandateVersion before(MandateDocument mandate, int number) {
    return store.counting(mandate).stream()
        .filter(version -> version.number() < number)
        .reduce((earlier, later) -> later)
        .orElseThrow(() -> new IllegalStateException("No version before the one of 0.00"));
  }

  /**
   * Puts the insurance certificate of a closed version back into the mandate.
   *
   * @param current the mandate
   * @param stored its decrypted content
   * @param version the version that applies again
   * @param lifted the versions that no longer count after the change
   * @param marker the change log entry about the lifted version
   * @return the change
   */
  private CertificateChange certificate(
      MandateDocument current,
      StoredContent stored,
      MandateVersion version,
      List<LiftedVersion> lifted,
      FieldChange marker) {
    StoredContent snapshot = versions.snapshot(current, version);
    StoredContent restored =
        new StoredContent(
            versions.withExistingPhotos(
                current, stored.content().withCertificateOf(snapshot.content())),
            snapshot.totals());
    List<FieldChange> changes = new ArrayList<>(List.of(marker));
    changes.addAll(
        MandateChanges.between(
            MandateChanges.values(stored, null), MandateChanges.values(restored, null)));
    return new CertificateChange(restored, List.copyOf(lifted), changes);
  }

  /**
   * Checks that a mandate can be set to 0,00 € and finds the possible days (FR-001, FR-002).
   *
   * @param current the active mandate
   * @param stored its decrypted content
   * @return the possible days
   * @throws StateConflictException {@code NOT_TERMINATED}, {@code ZEROED}, {@code CONTRACT_ENDED},
   *     {@code VERSION_ALREADY_OPEN} or {@code NOTHING_INSURED}
   */
  private Window window(MandateDocument current, StoredContent stored) {
    Termination termination = current.termination();
    if (termination == null) {
      throw new StateConflictException("NOT_TERMINATED");
    }
    requireNotZeroed(current);
    LocalDate today = versions.today();
    LocalDate limit = today.plusMonths(rules.validFromMaxMonths());
    LocalDate latest = termination.endsOn().isBefore(limit) ? termination.endsOn() : limit;
    MandateVersion previous = store.latest(current).orElse(null);
    LocalDate earliest =
        previous == null || previous.validFrom().isBefore(today) ? today : previous.validFrom();
    if (termination.kind() == Termination.Kind.ACQUIRER_IMMEDIATE || earliest.isAfter(latest)) {
      throw new StateConflictException("CONTRACT_ENDED");
    }
    if (previous == null || current.openVersion() != null) {
      throw new StateConflictException("VERSION_ALREADY_OPEN");
    }
    if (stored.totals().totalSumNew().signum() == 0) {
      throw new StateConflictException("NOTHING_INSURED");
    }
    return new Window(previous, earliest, latest);
  }

  /**
   * The days the version of 0,00 € may apply from.
   *
   * @param previous the version before
   * @param earliest the first possible day
   * @param latest the last possible day
   */
  private record Window(MandateVersion previous, LocalDate earliest, LocalDate latest) {

    /**
     * Checks the entered day.
     *
     * @param text the day as ISO text
     * @return the day
     * @throws ValidationFailedException field {@code validFrom}
     */
    LocalDate require(@Nullable String text) {
      List<FieldError> errors = new ArrayList<>();
      LocalDate day = IsoDates.parseRequired("validFrom", text, errors);
      if (day != null && (day.isBefore(earliest) || day.isAfter(latest))) {
        errors.add(new FieldError("validFrom", "DATE_RANGE"));
      }
      if (day == null || !errors.isEmpty()) {
        throw new ValidationFailedException(errors);
      }
      return day;
    }
  }
}
