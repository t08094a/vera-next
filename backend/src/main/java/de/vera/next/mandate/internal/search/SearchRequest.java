package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A checked search (026 FR-005 to FR-007; data-model.md: SearchRequest). Whether the mandate exists
 * and belongs to the account is decided later, so a malformed ID is no field error here.
 *
 * @param query the term without outer spaces
 * @param mandateId the mandate to search in, or null for all own mandates
 * @param versionNumber the opened closed version, or null for the state of the mandate page
 * @param includeArchived whether archived mandates are searched too
 * @param includeEarlierVersions whether older closed versions are searched too
 */
public record SearchRequest(
    String query,
    @Nullable String mandateId,
    @Nullable Integer versionNumber,
    boolean includeArchived,
    boolean includeEarlierVersions) {

  /** Fewest characters of a term. */
  static final int MIN_LENGTH = 2;

  /** Most characters of a term. */
  static final int MAX_LENGTH = 100;

  private static final String QUERY_FIELD = "query";

  /**
   * Checks the input.
   *
   * @param query the term as entered
   * @param mandateId the mandate, if any
   * @param versionNumber the version, if any
   * @param includeArchived whether archived mandates are searched too; missing means no
   * @param includeEarlierVersions whether older versions are searched too; missing means no
   * @return the checked search
   * @throws ValidationFailedException with field errors that never repeat the term
   */
  public static SearchRequest of(
      @Nullable String query,
      @Nullable String mandateId,
      @Nullable Integer versionNumber,
      @Nullable Boolean includeArchived,
      @Nullable Boolean includeEarlierVersions) {
    List<FieldError> errors = new ArrayList<>();
    String term = query == null ? "" : query.strip();
    String code = check(term);
    if (code != null) {
      errors.add(new FieldError(QUERY_FIELD, code));
    }
    boolean archived = Boolean.TRUE.equals(includeArchived);
    if (mandateId == null && versionNumber != null) {
      errors.add(new FieldError("versionNumber", "NOT_ALLOWED"));
    }
    if (mandateId != null && archived) {
      errors.add(new FieldError("includeArchived", "NOT_ALLOWED"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new SearchRequest(
        term, mandateId, versionNumber, archived, Boolean.TRUE.equals(includeEarlierVersions));
  }

  /**
   * Checks the term.
   *
   * @param term the term without outer spaces
   * @return the error code, or null if allowed
   */
  private static @Nullable String check(String term) {
    if (term.isEmpty()) {
      return "REQUIRED";
    }
    int length = term.codePointCount(0, term.length());
    if (length > MAX_LENGTH) {
      return "TOO_LONG";
    }
    if (length < MIN_LENGTH) {
      return "TOO_SHORT";
    }
    boolean allowed =
        term.codePoints().allMatch(c -> c == ' ' || MandateInputValidator.allowed(c, false));
    // The words decide, so a term always has at least one to compare.
    return allowed && !SearchText.words(term).isEmpty() ? null : "INVALID_CHARACTERS";
  }

  /**
   * Hides the term, because it must not reach logs (FR-016).
   *
   * @return the options only
   */
  @Override
  public String toString() {
    return "SearchRequest[oneMandate=" + (mandateId != null) + "]";
  }
}
