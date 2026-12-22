package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.Objects;
import org.bson.Document;
import org.bson.types.Binary;
import org.bson.types.Decimal128;
import org.jspecify.annotations.Nullable;

/**
 * A closed version of the insurance certificate (020 FR-001, FR-006; data-model.md:
 * MandateVersion). Stored once and never changed by the application; only the retention run reduces
 * it (004).
 *
 * @param id random ID
 * @param mandateId the mandate
 * @param number 1, 2, … without gaps per mandate (MandateVersion.number)
 * @param startedAt when the version was opened
 * @param closedAt when it was closed
 * @param validFrom from when it applies (MandateVersion.validFrom)
 * @param kind derived kind (MandateVersion.kind)
 * @param totalSumNew the total of this version
 * @param totalSumPrevious the total of the previous version, 0.00 for version 1
 * @param content the encrypted snapshot {@link StoredContent} (MandateVersion.content)
 * @param summary the encrypted {@link VersionSummary} (MandateVersion.summary)
 * @param reducedAt when the retention run deleted the data without retention duty, if ever
 */
// The ciphertexts are copied in and out; equals and hashCode are overridden below.
@SuppressWarnings("ArrayRecordComponent")
public record MandateVersion(
    String id,
    String mandateId,
    int number,
    Instant startedAt,
    Instant closedAt,
    LocalDate validFrom,
    VersionKind kind,
    BigDecimal totalSumNew,
    BigDecimal totalSumPrevious,
    byte[] content,
    byte[] summary,
    @Nullable Instant reducedAt) {

  /** Status of every stored version; „aufgehoben“ comes with #94 as an entry of its own. */
  static final String CLOSED = "CLOSED";

  /**
   * Copies the ciphertexts.
   *
   * @param id ID
   * @param mandateId mandate
   * @param number number
   * @param startedAt start
   * @param closedAt end
   * @param validFrom valid from
   * @param kind kind
   * @param totalSumNew total
   * @param totalSumPrevious previous total
   * @param content snapshot
   * @param summary summary
   * @param reducedAt reduction
   */
  public MandateVersion {
    content = content.clone();
    summary = summary.clone();
  }

  @Override
  public byte[] content() {
    return content.clone();
  }

  @Override
  public byte[] summary() {
    return summary.clone();
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    Document document =
        new Document("_id", id)
            .append("mandateId", mandateId)
            .append("number", number)
            .append("status", CLOSED)
            .append("startedAt", Date.from(startedAt))
            .append("closedAt", Date.from(closedAt))
            .append("validFrom", validFrom.toString())
            .append("kind", kind.name())
            .append("totalSumNew", new Decimal128(totalSumNew))
            .append("totalSumPrevious", new Decimal128(totalSumPrevious))
            .append("content", new Binary(content))
            .append("summary", new Binary(summary));
    if (reducedAt != null) {
      document.append("reducedAt", Date.from(reducedAt));
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the version
   */
  static MandateVersion fromBson(Document document) {
    Date reduced = document.getDate("reducedAt");
    return new MandateVersion(
        document.getString("_id"),
        document.getString("mandateId"),
        document.get("number", Number.class).intValue(),
        document.getDate("startedAt").toInstant(),
        document.getDate("closedAt").toInstant(),
        LocalDate.parse(document.getString("validFrom")),
        VersionKind.valueOf(document.getString("kind")),
        document.get("totalSumNew", Decimal128.class).bigDecimalValue(),
        document.get("totalSumPrevious", Decimal128.class).bigDecimalValue(),
        document.get("content", Binary.class).getData(),
        document.get("summary", Binary.class).getData(),
        reduced == null ? null : reduced.toInstant());
  }

  @Override
  public String toString() {
    return "MandateVersion[mandateId=" + mandateId + ", number=" + number + "]";
  }

  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof MandateVersion that
        && id.equals(that.id)
        && Arrays.equals(content, that.content)
        && Arrays.equals(summary, that.summary);
  }

  @Override
  public int hashCode() {
    // Only fields that equals compares: the ID and the ciphertexts.
    return Objects.hash(id, Arrays.hashCode(content), Arrays.hashCode(summary));
  }
}
