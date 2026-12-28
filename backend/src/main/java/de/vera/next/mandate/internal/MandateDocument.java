package de.vera.next.mandate.internal;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;

/**
 * A stored mandate (data-model.md: mandates).
 *
 * <p>The content is encrypted with the data key of the mandate, which is itself encrypted with the
 * key of the organisation (research R20); this record holds the ciphertext only.
 *
 * @param id public ID, 128 random bits in Base64url (FR-014, FR-057)
 * @param mandateNumber number from 10000 to 99999, never reassigned (FR-020)
 * @param ownerId the responsible trusted person, unchangeable (FR-011, FR-012)
 * @param status the stored status
 * @param documentsHandedOverOn handover of policy and statutes (FR-071)
 * @param termination the termination, if any (FR-063, FR-069)
 * @param pastTerminations earlier terminations, revoked or replaced by an exclusion, the oldest
 *     first (030 FR-004)
 * @param dataKey the wrapped data key of the mandate
 * @param version 0 at creation, plus 1 per effective change
 * @param creationRequestId ID of the creation form against double submission (FR-021)
 * @param createdAt creation time
 * @param updatedAt time of the last change
 * @param content the encrypted {@link StoredContent}
 * @param retention marks of the retention run (spec 004), {@code null} before any
 * @param openVersion the version of the insurance certificate in progress (spec 020), {@code null}
 *     without one
 */
// The ciphertext is copied in and out; equals and hashCode are overridden below.
@SuppressWarnings("ArrayRecordComponent")
public record MandateDocument(
    String id,
    int mandateNumber,
    UserId ownerId,
    MandateStatus status,
    @Nullable LocalDate documentsHandedOverOn,
    @Nullable Termination termination,
    List<PastTermination> pastTerminations,
    WrappedDataKey dataKey,
    long version,
    UUID creationRequestId,
    Instant createdAt,
    Instant updatedAt,
    byte[] content,
    @Nullable RetentionMarks retention,
    @Nullable OpenVersion openVersion) {

  /** Copies the ciphertext and the list so the record cannot be changed from outside. */
  public MandateDocument {
    pastTerminations = List.copyOf(pastTerminations);
    content = content.clone();
  }

  /**
   * Creates a mandate without marks of the retention run, as all changes of the trusted persons do:
   * marks exist only on archived mandates, which these changes never reach (001 FR-028).
   *
   * @param id public ID
   * @param mandateNumber mandate number
   * @param ownerId responsible trusted person
   * @param status stored status
   * @param documentsHandedOverOn handover date
   * @param termination termination
   * @param pastTerminations earlier terminations
   * @param dataKey wrapped data key
   * @param version version
   * @param creationRequestId creation request
   * @param createdAt creation time
   * @param updatedAt last change
   * @param content encrypted content
   * @param openVersion the version in progress, if any (spec 020)
   */
  public MandateDocument(
      String id,
      int mandateNumber,
      UserId ownerId,
      MandateStatus status,
      @Nullable LocalDate documentsHandedOverOn,
      @Nullable Termination termination,
      List<PastTermination> pastTerminations,
      WrappedDataKey dataKey,
      long version,
      UUID creationRequestId,
      Instant createdAt,
      Instant updatedAt,
      byte[] content,
      @Nullable OpenVersion openVersion) {
    this(
        id,
        mandateNumber,
        ownerId,
        status,
        documentsHandedOverOn,
        termination,
        pastTerminations,
        dataKey,
        version,
        creationRequestId,
        createdAt,
        updatedAt,
        content,
        null,
        openVersion);
  }

  /**
   * Returns this mandate with another version in progress, for the steps of the versioning.
   *
   * @param version the version in progress, or {@code null}
   * @return the copy
   */
  MandateDocument withOpenVersion(@Nullable OpenVersion version) {
    return new MandateDocument(
        id,
        mandateNumber,
        ownerId,
        status,
        documentsHandedOverOn,
        termination,
        pastTerminations,
        dataKey,
        this.version,
        creationRequestId,
        createdAt,
        updatedAt,
        content,
        retention,
        version);
  }

  /**
   * Returns this mandate with other terminations and the next version; content and marks of the
   * retention run stay (030).
   *
   * @param newStatus the new stored status
   * @param terminations the new terminations
   * @param now the time of the change
   * @return the changed mandate
   */
  MandateDocument withTerminations(
      MandateStatus newStatus, TerminationHistory terminations, Instant now) {
    return new MandateDocument(
        id,
        mandateNumber,
        ownerId,
        newStatus,
        documentsHandedOverOn,
        terminations.current(),
        terminations.past(),
        dataKey,
        version + 1,
        creationRequestId,
        createdAt,
        now,
        content,
        retention,
        openVersion);
  }

  /**
   * Returns this mandate with other content and the next version; status, termination and marks of
   * the retention run stay (027 FR-024).
   *
   * @param encrypted the new encrypted content
   * @param now the time of the change
   * @return the changed mandate
   */
  MandateDocument withContent(byte[] encrypted, Instant now) {
    return new MandateDocument(
        id,
        mandateNumber,
        ownerId,
        status,
        documentsHandedOverOn,
        termination,
        pastTerminations,
        dataKey,
        version + 1,
        creationRequestId,
        createdAt,
        now,
        encrypted,
        retention,
        openVersion);
  }

  /**
   * Returns this mandate with a corrected handover and the next version; everything else stays (039
   * FR-009).
   *
   * @param handedOverOn the correct date
   * @param now the time of the correction
   * @return the changed mandate
   */
  MandateDocument withHandover(LocalDate handedOverOn, Instant now) {
    return new MandateDocument(
        id,
        mandateNumber,
        ownerId,
        status,
        handedOverOn,
        termination,
        pastTerminations,
        dataKey,
        version + 1,
        creationRequestId,
        createdAt,
        now,
        content,
        retention,
        openVersion);
  }

  /**
   * Returns a copy of the ciphertext.
   *
   * @return the encrypted content
   */
  @Override
  public byte[] content() {
    return content.clone();
  }

  /**
   * Converts to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    Document document =
        new Document("_id", id)
            .append("mandateNumber", mandateNumber)
            .append("ownerId", ownerId.value())
            .append("status", status.name())
            .append("dataKey", new Binary(dataKey.bytes()))
            .append("version", version)
            .append("creationRequestId", creationRequestId)
            .append("createdAt", Date.from(createdAt))
            .append("updatedAt", Date.from(updatedAt))
            .append("content", new Binary(content));
    if (documentsHandedOverOn != null) {
      document.append("documentsHandedOverOn", documentsHandedOverOn.toString());
    }
    if (termination != null) {
      document.append("termination", termination.toBson());
    }
    if (!pastTerminations.isEmpty()) {
      document.append(
          "pastTerminations", pastTerminations.stream().map(PastTermination::toBson).toList());
    }
    if (retention != null) {
      document.append("retention", retention.toBson());
    }
    if (openVersion != null) {
      document.append("openVersion", openVersion.toBson());
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the mandate
   */
  static MandateDocument fromBson(Document document) {
    String handover = document.getString("documentsHandedOverOn");
    return new MandateDocument(
        document.getString("_id"),
        document.getInteger("mandateNumber"),
        UserId.of(document.get("ownerId", UUID.class)),
        MandateStatus.valueOf(document.getString("status")),
        handover == null ? null : LocalDate.parse(handover),
        Termination.fromBson(document.get("termination", Document.class)),
        document.getList("pastTerminations", Document.class, List.of()).stream()
            .map(PastTermination::fromBson)
            .toList(),
        WrappedDataKey.of(document.get("dataKey", Binary.class).getData()),
        document.get("version", Number.class).longValue(),
        document.get("creationRequestId", UUID.class),
        document.getDate("createdAt").toInstant(),
        document.getDate("updatedAt").toInstant(),
        document.get("content", Binary.class).getData(),
        RetentionMarks.fromBson(document.get("retention", Document.class)),
        OpenVersion.fromBson(document.get("openVersion", Document.class)));
  }

  /**
   * Names the mandate without content.
   *
   * @return ID and status only
   */
  @Override
  public String toString() {
    return "MandateDocument[id=" + id + ", status=" + status + "]";
  }

  /**
   * Compares all values, the ciphertext by content.
   *
   * @param other the other object
   * @return true if equal
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof MandateDocument that
        && id.equals(that.id)
        && version == that.version
        && java.util.Arrays.equals(content, that.content);
  }

  /**
   * Hash of ID and version.
   *
   * @return the hash code
   */
  @Override
  public int hashCode() {
    return java.util.Objects.hash(id, version);
  }
}
