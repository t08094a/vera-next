package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.SignedDocuments.Details;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What belongs to a signed document and when it can be removed (044 FR-002, FR-003, FR-020, FR-021;
 * data-model.md: Prüfregeln, Zustände). When documents can be added is the rule of the letters
 * ({@link LetterRules#addable}): until 31 December X+3.
 */
final class SignedDocumentRules {

  /** Longest label; a technical limit of the display (044 FR-002). */
  static final int MAX_LABEL = 100;

  /** Utility class. */
  private SignedDocumentRules() {}

  /**
   * Checks what was entered for a document.
   *
   * @param details the input
   * @param closedVersions the numbers of the closed versions of the mandate
   * @return the label to store, without white space at its ends, or null
   * @throws ValidationFailedException with all errors of {@code versionNumber} and {@code label}
   */
  static @Nullable String checkedLabel(Details details, Collection<Integer> closedVersions) {
    List<FieldError> errors = new ArrayList<>();
    Integer version = details.versionNumber();
    if (version == null) {
      if (details.kind().needsVersion()) {
        errors.add(new FieldError("versionNumber", "REQUIRED"));
      }
    } else if (!closedVersions.contains(version)) {
      errors.add(new FieldError("versionNumber", "UNKNOWN"));
    }
    String label = details.label() == null ? "" : details.label().strip();
    String problem = labelProblem(details.kind(), label);
    if (problem != null) {
      errors.add(new FieldError("label", problem));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return label.isEmpty() ? null : label;
  }

  /**
   * Checks a label.
   *
   * @param kind the kind of the document
   * @param label the label without white space at its ends
   * @return the code of the error, or null
   */
  private static @Nullable String labelProblem(SignedDocumentKind kind, String label) {
    if (!kind.needsLabel()) {
      return label.isEmpty() ? null : "NOT_ALLOWED";
    }
    if (label.isEmpty()) {
      return "REQUIRED";
    }
    if (!label.codePoints().allMatch(c -> MandateInputValidator.allowed(c, false))) {
      return "INVALID_CHARACTERS";
    }
    return label.codePointCount(0, label.length()) > MAX_LABEL ? "LENGTH" : null;
  }

  /**
   * Whether a document can be removed now.
   *
   * @param document the document
   * @param mandate its mandate
   * @param now the current time
   * @return true until the mandate is archived, afterwards for 24 hours if added since
   */
  static boolean removable(SignedDocument document, MandateDocument mandate, Instant now) {
    return EffectiveStatus.of(mandate, now) == MandateStatus.ACTIVE
        || removableUntil(document, mandate, now) != null;
  }

  /**
   * Until when a document added to the archived mandate can be removed.
   *
   * @param document the document
   * @param mandate its mandate
   * @param now the current time
   * @return the end of the 24 hours, or null if it is over or does not apply: at an active mandate,
   *     for a document stored before and after the reduction of the retention run
   */
  static @Nullable Instant removableUntil(
      SignedDocument document, MandateDocument mandate, Instant now) {
    RetentionMarks marks = mandate.retention();
    if (EffectiveStatus.of(mandate, now) == MandateStatus.ACTIVE
        || !document.addedToArchived()
        || (marks != null && marks.reducedAt() != null)) {
      return null;
    }
    Instant end = document.storedAt().plus(LetterRules.REMOVABLE);
    return now.isBefore(end) ? end : null;
  }
}
