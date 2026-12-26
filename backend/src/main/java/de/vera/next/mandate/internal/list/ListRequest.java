package de.vera.next.mandate.internal.list;

import de.vera.next.mandate.internal.ListedStatus;
import de.vera.next.mandate.internal.search.SearchText;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A checked request for the list (028 FR-003; data-model.md: MandateListRequest).
 *
 * @param query the term without outer spaces, or null without filter
 * @param status which mandates are listed
 * @param sort the column
 * @param direction the direction
 * @param page the page, starting at 0
 * @param size the page size
 */
public record ListRequest(
    @Nullable String query,
    ListedStatus status,
    ListSort sort,
    ListDirection direction,
    int page,
    int size) {

  private static final int MAX_PAGE = 100_000;

  private static final int DEFAULT_SIZE = 50;

  private static final int MAX_SIZE = 100;

  /** Error code of a page or size that is not allowed. */
  private static final String OUT_OF_RANGE = "OUT_OF_RANGE";

  /**
   * Checks a request; missing values give the default list.
   *
   * @param input the unchecked request
   * @return the checked request
   * @throws ValidationFailedException with field errors that never repeat the term
   */
  public static ListRequest of(Input input) {
    List<FieldError> errors = new ArrayList<>();
    String term = input.query() == null ? null : input.query().strip();
    String problem = term == null ? null : SearchText.problem(term);
    if (problem != null) {
      errors.add(new FieldError("query", problem));
    }
    int page = Objects.requireNonNullElse(input.page(), 0);
    if (page < 0 || page > MAX_PAGE) {
      errors.add(new FieldError("page", OUT_OF_RANGE));
    }
    int size = Objects.requireNonNullElse(input.size(), DEFAULT_SIZE);
    if (size < 1 || size > MAX_SIZE) {
      errors.add(new FieldError("size", OUT_OF_RANGE));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new ListRequest(
        term,
        Objects.requireNonNullElse(input.status(), ListedStatus.RUNNING),
        Objects.requireNonNullElse(input.sort(), ListSort.MANDATE_NUMBER),
        Objects.requireNonNullElse(input.direction(), ListDirection.ASC),
        page,
        size);
  }

  /**
   * Hides the term, because it must not reach logs (FR-017).
   *
   * @return the choice without the term
   */
  @Override
  public String toString() {
    return "ListRequest[filtered=" + (query != null) + ", status=" + status + "]";
  }

  /**
   * An unchecked request as sent (contracts/openapi.yaml: MandateListRequest).
   *
   * @param query the term
   * @param status which mandates are listed
   * @param sort the column
   * @param direction the direction
   * @param page the page
   * @param size the page size
   */
  public record Input(
      @Nullable String query,
      @Nullable ListedStatus status,
      @Nullable ListSort sort,
      @Nullable ListDirection direction,
      @Nullable Integer page,
      @Nullable Integer size) {

    /**
     * Hides the term.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Input[]";
    }
  }
}
