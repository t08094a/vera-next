package de.vera.next.question.internal;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * An own question in a list (contracts/openapi.yaml: Question).
 *
 * @param id the ID
 * @param subject the subject, or {@code null} if it cannot be read
 * @param mandateNumber number of the mandate it is about, or {@code null}
 * @param status where it stands
 * @param askedAt when it was asked
 * @param since since when the status holds
 * @param changedAt last entry or closing
 * @param unread whether the office wrote or closed it since it was opened last
 */
public record QuestionView(
    String id,
    @Nullable String subject,
    @Nullable Integer mandateNumber,
    QuestionStatus status,
    Instant askedAt,
    Instant since,
    Instant changedAt,
    boolean unread) {

  /**
   * Hides the subject.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "QuestionView[" + id + "]";
  }

  /** Who wrote an entry. */
  public enum Side {
    /** The trusted person who asked. */
    TRUSTED_PERSON,
    /** The office. */
    OFFICE
  }

  /**
   * An entry (contracts/openapi.yaml: QuestionEntry).
   *
   * @param side who wrote it
   * @param writtenBy user name, only for the office and only for its own entries (FR-007, FR-016)
   * @param writtenAt when
   * @param text the text, or {@code null} if it cannot be read
   */
  public record Entry(
      Side side, @Nullable String writtenBy, Instant writtenAt, @Nullable String text) {

    /**
     * Hides the text.
     *
     * @return the side only
     */
    @Override
    public String toString() {
      return "Entry[" + side + "]";
    }
  }

  /**
   * An opened own question (contracts/openapi.yaml: QuestionDetails).
   *
   * @param question the question
   * @param entries its entries, oldest first
   */
  public record Details(QuestionView question, List<Entry> entries) {

    /**
     * Copies the entries.
     *
     * @param question the question
     * @param entries the entries
     */
    public Details {
      entries = List.copyOf(entries);
    }
  }

  /**
   * A page of a list (contracts/openapi.yaml: QuestionPage, OfficeQuestionPage).
   *
   * @param <T> type of the rows
   * @param items the rows
   * @param page the shown page, starting at 0
   * @param size rows per page
   * @param totalItems rows of all pages
   */
  public record Page<T>(List<T> items, int page, int size, long totalItems) {

    /**
     * Copies the rows.
     *
     * @param items the rows
     * @param page the page
     * @param size the size
     * @param totalItems all rows
     */
    public Page {
      items = List.copyOf(items);
    }
  }

  /**
   * A question in a list of the office (contracts/openapi.yaml: OfficeQuestion).
   *
   * @param id the ID
   * @param subject the subject, or {@code null} if it cannot be read
   * @param mandateNumber number of the mandate it is about, or {@code null}
   * @param status where it stands
   * @param askedAt when it was asked
   * @param since since when the status holds
   * @param changedAt last entry or closing
   * @param trustedPerson name of who asked
   */
  public record Office(
      String id,
      @Nullable String subject,
      @Nullable Integer mandateNumber,
      QuestionStatus status,
      Instant askedAt,
      Instant since,
      Instant changedAt,
      String trustedPerson) {

    /**
     * Hides subject and name.
     *
     * @return the ID only
     */
    @Override
    public String toString() {
      return "Office[" + id + "]";
    }
  }

  /**
   * A question opened by the office (contracts/openapi.yaml: OfficeQuestionDetails).
   *
   * @param question the question
   * @param phone phone number of who asked, or {@code null}
   * @param entries its entries, oldest first
   */
  public record OfficeDetails(Office question, @Nullable String phone, List<Entry> entries) {

    /**
     * Copies the entries.
     *
     * @param question the question
     * @param phone the phone number
     * @param entries the entries
     */
    public OfficeDetails {
      entries = List.copyOf(entries);
    }

    /**
     * Hides the phone number.
     *
     * @return the question only
     */
    @Override
    public String toString() {
      return "OfficeDetails[" + question + "]";
    }
  }
}
