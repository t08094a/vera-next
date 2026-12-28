package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * The version of the insurance certificate in progress of a mandate (020 FR-001; data-model.md:
 * MandateDocument.openVersion). Technical, no personal data.
 *
 * @param number the number of the version, from 1
 * @param startedAt when the version was opened
 * @param takenOver whether this is version 1 of a mandate taken over from the old system, which
 *     closes without handover of the documents (033 FR-013)
 */
public record OpenVersion(int number, Instant startedAt, boolean takenOver) {

  private static final String TAKEN_OVER = "takenOver";

  /**
   * Checks the number.
   *
   * @param number the number
   * @param startedAt the start
   * @param takenOver whether the mandate was taken over
   */
  public OpenVersion {
    if (number < 1) {
      throw new IllegalArgumentException("Version numbers start at 1");
    }
  }

  /**
   * Creates the open version of a mandate that was not taken over with it.
   *
   * @param number the number
   * @param startedAt the start
   */
  public OpenVersion(int number, Instant startedAt) {
    this(number, startedAt, false);
  }

  /**
   * Version 1 of a mandate taken over from the old system (024 FR-007).
   *
   * @param startedAt the start
   * @return the open version
   */
  static OpenVersion takenOver(Instant startedAt) {
    return new OpenVersion(1, startedAt, true);
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    Document document = new Document("number", number).append("startedAt", Date.from(startedAt));
    if (takenOver) {
      document.append(TAKEN_OVER, true);
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document, or {@code null}
   * @return the open version, or {@code null} without one
   */
  static @Nullable OpenVersion fromBson(@Nullable Document document) {
    if (document == null) {
      return null;
    }
    return new OpenVersion(
        document.get("number", Number.class).intValue(),
        document.getDate("startedAt").toInstant(),
        document.getBoolean(TAKEN_OVER, false));
  }
}
