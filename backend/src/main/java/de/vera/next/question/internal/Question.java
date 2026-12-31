package de.vera.next.question.internal;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;

/**
 * A stored question with its entries (050 data-model.md: office_questions). Holds the rules of the
 * transitions; the texts are encrypted, see {@link QuestionTexts}.
 *
 * @param id the ID
 * @param askedBy the trusted person who asked
 * @param mandate the mandate it is about, or {@code null}
 * @param status where it stands
 * @param dataKey the wrapped data key of its texts
 * @param subject the encrypted subject
 * @param entries the entries in their order, the question first; empty when read for a list
 * @param askedAt when it was asked
 * @param changedAt last entry or closing
 * @param since since when the status holds
 * @param unread whether the trusted person has not seen the last change of the office yet
 */
record Question(
    String id,
    UserId askedBy,
    @Nullable Mandate mandate,
    QuestionStatus status,
    WrappedDataKey dataKey,
    Binary subject,
    List<Entry> entries,
    Instant askedAt,
    Instant changedAt,
    Instant since,
    boolean unread) {

  /** Time a question is kept after its last change: two years (docs/data-retention.md, D5). */
  static final Duration KEPT = Duration.ofDays(731);

  /** Most entries of a question; a technical limit (FR-011). */
  static final int MAX_ENTRIES = 50;

  /** Field with who asked. */
  static final String ASKED_BY = "askedBy";

  /** Field with the ID of the mandate. */
  static final String MANDATE_ID = "mandateId";

  /** Field with the status. */
  static final String STATUS_FIELD = "status";

  /** Field with the entries. */
  static final String ENTRIES_FIELD = "entries";

  /** Field with the time of the last change. */
  static final String CHANGED_AT = "changedAt";

  /** Field with the time since when the status holds. */
  static final String SINCE_FIELD = "since";

  /** Field with whether something is new for the trusted person. */
  static final String UNREAD_FIELD = "unread";

  /** Field with the time the database removes the question; missing while it waits (FR-019). */
  static final String EXPIRES_AT = "expiresAt";

  private static final String MANDATE_NUMBER = "mandateNumber";
  private static final String DATA_KEY = "dataKey";
  private static final String SUBJECT_FIELD = "subject";
  private static final String ASKED_AT = "askedAt";

  /**
   * Copies the entries.
   *
   * @param id the ID
   * @param askedBy who asked
   * @param mandate the mandate, or {@code null}
   * @param status the status
   * @param dataKey the wrapped data key
   * @param subject the encrypted subject
   * @param entries the entries
   * @param askedAt when asked
   * @param changedAt when changed last
   * @param since since when the status holds
   * @param unread whether something is new for the trusted person
   */
  Question {
    entries = List.copyOf(entries);
  }

  /**
   * The mandate a question is about (FR-005).
   *
   * @param id the ID
   * @param number the number, the only thing the office sees of it
   */
  record Mandate(String id, int number) {}

  /**
   * An entry of the question; never changed after it was sent.
   *
   * @param by who wrote it
   * @param office whether for the office
   * @param at when
   * @param text the encrypted text
   */
  record Entry(UserId by, boolean office, Instant at, Binary text) {

    /**
     * The stored form.
     *
     * @return the document
     */
    private Document toBson() {
      return new Document("by", by.value())
          .append("office", office)
          .append("at", Date.from(at))
          .append("text", text);
    }

    /**
     * Reads the stored form.
     *
     * @param stored the document
     * @return the entry
     */
    private static Entry fromBson(Document stored) {
      return new Entry(
          new UserId(stored.get("by", UUID.class)),
          stored.getBoolean("office"),
          stored.getDate("at").toInstant(),
          stored.get("text", Binary.class));
    }
  }

  /**
   * Checks that the question can still be changed by somebody who saw all of it (FR-013, FR-015).
   *
   * @param seenEntries how many entries the person saw
   * @throws StateConflictException {@code QUESTION_CLOSED} or {@code QUESTION_CHANGED}
   */
  void requireOpenAndSeen(int seenEntries) {
    if (status == QuestionStatus.CLOSED) {
      throw new StateConflictException("QUESTION_CLOSED");
    }
    if (entries.size() != seenEntries) {
      throw new StateConflictException("QUESTION_CHANGED");
    }
  }

  /**
   * Adds an entry (FR-011, FR-012).
   *
   * @param entry the entry
   * @return the changed question
   * @throws StateConflictException {@code TOO_MANY_ENTRIES}
   */
  Question with(Entry entry) {
    if (entries.size() >= MAX_ENTRIES) {
      throw new StateConflictException("TOO_MANY_ENTRIES");
    }
    List<Entry> all = new ArrayList<>(entries);
    all.add(entry);
    return changed(
        entry.office() ? QuestionStatus.ANSWERED : QuestionStatus.WAITING,
        all,
        entry.at(),
        entry.office());
  }

  /**
   * Closes the question (FR-013).
   *
   * @param office whether the office closes it
   * @param at when
   * @return the changed question
   * @throws StateConflictException {@code QUESTION_UNANSWERED} if the office never answered
   */
  Question closed(boolean office, Instant at) {
    if (office && entries.stream().noneMatch(Entry::office)) {
      throw new StateConflictException("QUESTION_UNANSWERED");
    }
    return changed(QuestionStatus.CLOSED, entries, at, office);
  }

  /**
   * The question after a change.
   *
   * @param next the new status
   * @param all the entries
   * @param at when
   * @param news whether it is new for the trusted person
   * @return the changed question
   */
  private Question changed(QuestionStatus next, List<Entry> all, Instant at, boolean news) {
    return new Question(
        id,
        askedBy,
        mandate,
        next,
        dataKey,
        subject,
        all,
        askedAt,
        at,
        next == status ? since : at,
        news);
  }

  /**
   * The same question with newly encrypted texts.
   *
   * @param key the new wrapped data key
   * @param newSubject the subject under it
   * @param texts the texts under it, one per entry
   * @return the question
   */
  Question encryptedWith(WrappedDataKey key, Binary newSubject, List<Binary> texts) {
    List<Entry> all = new ArrayList<>();
    for (int i = 0; i < entries.size(); i++) {
      Entry entry = entries.get(i);
      all.add(new Entry(entry.by(), entry.office(), entry.at(), texts.get(i)));
    }
    return new Question(
        id, askedBy, mandate, status, key, newSubject, all, askedAt, changedAt, since, unread);
  }

  /**
   * The stored form.
   *
   * @return the document
   */
  Document toBson() {
    Document document = new Document("_id", id).append(ASKED_BY, askedBy.value());
    if (mandate != null) {
      document.append(MANDATE_ID, mandate.id()).append(MANDATE_NUMBER, mandate.number());
    }
    document
        .append(STATUS_FIELD, status.name())
        .append(DATA_KEY, new Binary(dataKey.bytes()))
        .append(SUBJECT_FIELD, subject)
        .append(ENTRIES_FIELD, entries.stream().map(Entry::toBson).toList())
        .append(ASKED_AT, Date.from(askedAt))
        .append(CHANGED_AT, Date.from(changedAt))
        .append(SINCE_FIELD, Date.from(since))
        .append(UNREAD_FIELD, unread);
    if (status != QuestionStatus.WAITING) {
      document.append(EXPIRES_AT, Date.from(changedAt.plus(KEPT)));
    }
    return document;
  }

  /**
   * Reads the stored form.
   *
   * @param stored the document, for a list without its entries
   * @return the question
   */
  static Question fromBson(Document stored) {
    String mandateId = stored.getString(MANDATE_ID);
    return new Question(
        stored.getString("_id"),
        new UserId(stored.get(ASKED_BY, UUID.class)),
        mandateId == null ? null : new Mandate(mandateId, stored.getInteger(MANDATE_NUMBER)),
        QuestionStatus.valueOf(stored.getString(STATUS_FIELD)),
        WrappedDataKey.of(stored.get(DATA_KEY, Binary.class).getData()),
        stored.get(SUBJECT_FIELD, Binary.class),
        Objects.requireNonNullElse(
                stored.getList(ENTRIES_FIELD, Document.class), List.<Document>of())
            .stream()
            .map(Entry::fromBson)
            .toList(),
        stored.getDate(ASKED_AT).toInstant(),
        stored.getDate(CHANGED_AT).toInstant(),
        stored.getDate(SINCE_FIELD).toInstant(),
        stored.getBoolean(UNREAD_FIELD));
  }
}
