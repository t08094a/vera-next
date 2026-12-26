package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.MandateService.TerminationChange;
import de.vera.next.mandate.internal.MandateService.TerminationGuard;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The scanned letters of terminations and revocations (030 FR-010 to FR-025; research R6, R8).
 *
 * <p>A file is checked before it is stored; every checked file counts against its own limit of the
 * day, also a rejected one. File, reference, version and change log entry are stored in one
 * transaction ({@link MandateService#changeTerminations}), so neither a file without reference nor
 * a reference without file can remain. Every reading access is logged before the file is delivered.
 */
@Service
public class MandateLetters {

  private final MandateService mandates;
  private final MandateLetterStore store;
  private final UploadSlots slots;
  private final UsageLimiter limiter;
  private final TrustedPersons trustedPersons;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param store the letters
   * @param slots limit of files checked at the same time
   * @param limiter usage limits
   * @param trustedPersons check of the caller
   * @param clock time source
   */
  MandateLetters(
      MandateService mandates,
      MandateLetterStore store,
      UploadSlots slots,
      UsageLimiter limiter,
      TrustedPersons trustedPersons,
      Clock clock) {
    this.mandates = mandates;
    this.store = store;
    this.slots = slots;
    this.limiter = limiter;
    this.trustedPersons = trustedPersons;
    this.clock = clock;
  }

  /**
   * The place of a letter.
   *
   * @param mandateId the public ID of the mandate
   * @param number the number of the termination, from 1
   * @param kind the kind of letter
   */
  public record Place(String mandateId, int number, LetterKind kind) {}

  /**
   * A letter to deliver.
   *
   * @param fileName the suggested file name (030 FR-015)
   * @param mediaType the format found when it was checked
   * @param content the bytes
   */
  // The bytes are only passed on to the answer; a copy of 10 MB would serve no one.
  @SuppressWarnings("ArrayRecordComponent")
  public record LetterFile(String fileName, LetterReference.MediaType mediaType, byte[] content) {

    /**
     * Compares the bytes by content.
     *
     * @param other the other object
     * @return true if equal
     */
    @Override
    public boolean equals(@Nullable Object other) {
      return other instanceof LetterFile that
          && fileName.equals(that.fileName)
          && mediaType == that.mediaType
          && Arrays.equals(content, that.content);
    }

    /**
     * Hash of name and format.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
      return Objects.hash(fileName, mediaType);
    }

    /**
     * Hides the content.
     *
     * @return the format only
     */
    @Override
    public String toString() {
      return "LetterFile[mediaType=" + mediaType + "]";
    }
  }

  /**
   * Stores a letter or replaces the stored one.
   *
   * @param place where it belongs
   * @param version the version of the mandate the change is based on
   * @param confirmed the confirmation needed at an archived mandate
   * @param upload the uploaded bytes
   * @return the mandate after the change
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException without own mandate or termination of this number
   * @throws StateConflictException {@code LETTER_NOT_POSSIBLE}, {@code ARCHIVED} or {@code
   *     STALE_VERSION}
   * @throws ValidationFailedException field {@code letter} with the reason, or {@code confirmed}
   *     with {@code REQUIRED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 files of the day
   */
  public MandateView store(Place place, long version, boolean confirmed, byte[] upload) {
    TerminationGuard guard = storing(place, version, confirmed);
    mandates.requireTerminationsChangeable(place.mandateId(), version, guard);
    limiter.consume(trustedPersons.current(), UsageKind.LETTER_CHANGE);
    CheckedLetter checked = check(upload);
    return mandates.changeTerminations(
        place.mandateId(),
        version,
        guard,
        (current, now) -> {
          boolean archived = EffectiveStatus.of(current, now) == MandateStatus.ARCHIVED;
          CheckedLetter letter =
              archived
                  ? new CheckedLetter(checked.reference().asAddedToArchived(), checked.content())
                  : checked;
          return change(current, place, letter, null);
        });
  }

  /**
   * Removes a letter.
   *
   * @param place where it belongs
   * @param version the version of the mandate the change is based on
   * @return the mandate after the change
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException without own mandate, termination or letter
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   * @throws de.vera.next.shared.UsageLimitExceededException after 100 changes of the day
   */
  public MandateView remove(Place place, long version) {
    return mandates.changeTerminations(
        place.mandateId(),
        version,
        (current, now) -> {
          LetterReference stored = stored(current, place);
          if (current.version() == version && stored == null) {
            throw new ResourceNotAccessibleException();
          }
          return LetterRules.removableUntil(stored, now) != null;
        },
        (current, now) -> change(current, place, null, UsageKind.LETTER_CHANGE));
  }

  /**
   * Reads a letter; the access is logged first (030 FR-022).
   *
   * @param place where it belongs
   * @return the letter with its suggested file name
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException without own mandate, termination or letter
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 readings in 10 minutes
   */
  public LetterFile read(Place place) {
    MandateDocument mandate = mandates.readOwn(place.mandateId()).document();
    LetterReference stored = stored(mandate, place);
    if (stored == null) {
      throw new ResourceNotAccessibleException();
    }
    byte[] content =
        store.read(stored.id(), mandate).orElseThrow(ResourceNotAccessibleException::new);
    String fileName =
        "%s-%d-%s.%s"
            .formatted(
                place.kind().fileName(),
                mandate.mandateNumber(),
                TerminationHistory.of(mandate).letterDate(place.number(), place.kind()),
                stored.mediaType().extension());
    return new LetterFile(fileName, stored.mediaType(), content);
  }

  /**
   * The rule for storing: an archived mandate accepts only a missing letter with confirmation.
   *
   * @param place where the letter belongs
   * @param version the version the change is based on
   * @param confirmed the confirmation
   * @return the rule
   */
  private static TerminationGuard storing(Place place, long version, boolean confirmed) {
    return (current, now) -> {
      TerminationHistory history = TerminationHistory.of(current);
      // The number belongs to the version the person saw; an outdated one is reported as such.
      if (current.version() == version) {
        requirePlace(history, place);
      }
      if (EffectiveStatus.of(current, now) != MandateStatus.ARCHIVED) {
        return false;
      }
      boolean allowed = LetterRules.addable(current, now) && stored(current, place) == null;
      if (allowed && !confirmed) {
        throw new ValidationFailedException(List.of(new FieldError("confirmed", "REQUIRED")));
      }
      return allowed;
    };
  }

  /**
   * Checks that the letter can belong to the termination.
   *
   * @param history the terminations
   * @param place the place
   * @throws ResourceNotAccessibleException without termination of this number
   * @throws StateConflictException {@code LETTER_NOT_POSSIBLE} for an exclusion or a termination
   *     that was not revoked
   */
  private static void requirePlace(TerminationHistory history, Place place) {
    if (!history.exists(place.number())) {
      throw new ResourceNotAccessibleException();
    }
    if (!history.hasPlace(place.number(), place.kind())) {
      throw new StateConflictException("LETTER_NOT_POSSIBLE");
    }
  }

  /**
   * The letter stored at a place.
   *
   * @param mandate the mandate
   * @param place the place
   * @return the reference, or null without termination or letter
   */
  private static @Nullable LetterReference stored(MandateDocument mandate, Place place) {
    TerminationHistory history = TerminationHistory.of(mandate);
    return history.exists(place.number()) ? history.letter(place.number(), place.kind()) : null;
  }

  /**
   * The change of one letter.
   *
   * @param current the stored mandate
   * @param place the place
   * @param letter the new letter, or null to remove the stored one
   * @param usage the usage limit, or null if already counted
   * @return the change
   */
  private static TerminationChange change(
      MandateDocument current,
      Place place,
      @Nullable CheckedLetter letter,
      @Nullable UsageKind usage) {
    TerminationHistory history = TerminationHistory.of(current);
    LocalDate receivedOn = history.letterDate(place.number(), place.kind());
    LetterReference before = stored(current, place);
    LetterReference after = letter == null ? null : letter.reference();
    ChangeAction action = ChangeAction.LETTER_REPLACED;
    if (after == null) {
      action = ChangeAction.LETTER_REMOVED;
    } else if (before == null) {
      action = ChangeAction.LETTER_STORED;
    }
    return new TerminationChange(
        current.status(),
        history.withLetter(place.number(), place.kind(), after),
        action,
        List.of(
            new FieldChange(
                place.kind().field(),
                before == null ? null : before.logValue(receivedOn),
                after == null ? null : after.logValue(receivedOn))),
        usage,
        letter);
  }

  /**
   * Checks an uploaded file, at most two at the same time; the declared type is not trusted.
   *
   * @param upload the bytes
   * @return the letter to store
   * @throws ValidationFailedException field {@code letter} with the reason
   */
  private CheckedLetter check(byte[] upload) {
    try {
      return slots.run(() -> checked(upload));
    } catch (LetterRejectedException rejected) {
      throw rejected(rejected.code());
    } catch (PhotoProcessing.PhotoRejectedException rejected) {
      throw rejected(rejected.code());
    }
  }

  /**
   * Checks a PDF or rewrites an image.
   *
   * @param upload the bytes
   * @return the letter to store
   */
  private CheckedLetter checked(byte[] upload) {
    if (upload.length == 0 || upload.length > LetterReference.MAX_BYTES) {
      throw new LetterRejectedException("SIZE");
    }
    if (PdfLetterCheck.looksLikePdf(upload)) {
      PdfLetterCheck.require(upload);
      return letter(LetterReference.MediaType.PDF, upload);
    }
    byte[] image = PhotoProcessing.letter(upload);
    if (image.length > LetterReference.MAX_BYTES) {
      throw new LetterRejectedException("SIZE");
    }
    return letter(LetterReference.MediaType.JPEG, image);
  }

  /**
   * A letter with a new ID.
   *
   * @param mediaType the format
   * @param content the bytes to store
   * @return the letter
   */
  private CheckedLetter letter(LetterReference.MediaType mediaType, byte[] content) {
    return new CheckedLetter(
        new LetterReference(RandomIds.next(), mediaType, content.length, clock.instant(), false),
        content);
  }

  /**
   * The answer for a rejected file.
   *
   * @param code the reason
   * @return the exception
   */
  private static ValidationFailedException rejected(String code) {
    return new ValidationFailedException(List.of(new FieldError("letter", code)));
  }
}
