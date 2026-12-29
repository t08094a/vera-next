package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Date;
import org.bson.Document;

/**
 * A closed version of 0,00 € that no longer counts, because the termination it belongs to was
 * revoked or recorded by mistake (045 FR-013 to FR-015; data-model.md: mandates.liftedVersions).
 * The version itself stays unchanged (020 FR-006); its number is never given again.
 *
 * @param number the number of the version
 * @param liftedAt when it was lifted
 * @param reason why it was lifted
 */
public record LiftedVersion(int number, Instant liftedAt, Reason reason) {

  /** Why a version was lifted (contracts/openapi.yaml: VersionListEntry.liftedReason). */
  public enum Reason {
    /** The termination was revoked. */
    REVOKED,
    /** The termination was recorded by mistake. */
    RECORDED_IN_ERROR
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    return new Document("number", number)
        .append("liftedAt", Date.from(liftedAt))
        .append("reason", reason.name());
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the lifted version
   */
  static LiftedVersion fromBson(Document document) {
    return new LiftedVersion(
        document.get("number", Number.class).intValue(),
        document.getDate("liftedAt").toInstant(),
        Reason.valueOf(document.getString("reason")));
  }
}
