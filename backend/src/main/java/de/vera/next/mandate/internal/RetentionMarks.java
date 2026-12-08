package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * Marks of the retention run on an archived mandate (spec 004; data-model.md:
 * mandates.retention.reducedAt, mandates.retention.restrictedAt).
 *
 * @param reducedAt when the data without retention duty were deleted (FR-003), or {@code null}
 * @param restrictedAt when the processing was restricted (FR-010), or {@code null}
 */
public record RetentionMarks(@Nullable Instant reducedAt, @Nullable Instant restrictedAt) {

  /** Field of the marks in the mandate document. */
  public static final String FIELD = "retention";

  /** Field of {@link #reducedAt()} as path in the mandate document. */
  public static final String REDUCED_AT = FIELD + ".reducedAt";

  /** Field of {@link #restrictedAt()} as path in the mandate document. */
  public static final String RESTRICTED_AT = FIELD + ".restrictedAt";

  /**
   * Tells whether the data without retention duty were deleted.
   *
   * @return whether reduced
   */
  public boolean reduced() {
    return reducedAt != null;
  }

  /**
   * Tells whether the processing is restricted.
   *
   * @return whether restricted
   */
  public boolean restricted() {
    return restrictedAt != null;
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document with the present marks
   */
  Document toBson() {
    Document document = new Document();
    if (reducedAt != null) {
      document.append("reducedAt", Date.from(reducedAt));
    }
    if (restrictedAt != null) {
      document.append("restrictedAt", Date.from(restrictedAt));
    }
    return document;
  }

  /**
   * Reads the marks.
   *
   * @param document the sub-document, or {@code null}
   * @return the marks, or {@code null} without sub-document
   */
  static @Nullable RetentionMarks fromBson(@Nullable Document document) {
    if (document == null) {
      return null;
    }
    Date reduced = document.getDate("reducedAt");
    Date restricted = document.getDate("restrictedAt");
    return new RetentionMarks(
        reduced == null ? null : reduced.toInstant(),
        restricted == null ? null : restricted.toInstant());
  }
}
