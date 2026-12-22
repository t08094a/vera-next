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
 */
public record OpenVersion(int number, Instant startedAt) {

  /**
   * Checks the number.
   *
   * @param number the number
   * @param startedAt the start
   */
  public OpenVersion {
    if (number < 1) {
      throw new IllegalArgumentException("Version numbers start at 1");
    }
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    return new Document("number", number).append("startedAt", Date.from(startedAt));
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
        document.get("number", Number.class).intValue(), document.getDate("startedAt").toInstant());
  }
}
