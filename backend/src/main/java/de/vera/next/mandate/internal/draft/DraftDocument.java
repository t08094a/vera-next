package de.vera.next.mandate.internal.draft;

import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;

/**
 * A stored draft (data-model.md: {@code mandate_drafts}). Values and label are ciphertext; the rest
 * is needed to find, list and remove drafts without decrypting them.
 *
 * @param id the ID, 22 characters
 * @param accountId the account that saved the draft; only it may see it (FR-016)
 * @param target form, mandate and object
 * @param baseVersion version of the mandate the input is based on; null at creation (FR-008)
 * @param state stored state, {@code OPEN} or {@code SAVED} (FR-007)
 * @param dataKey own data key of the draft (research R2)
 * @param values encrypted values
 * @param label encrypted name for the list, only for a new mandate; empty without one
 * @param createdAt first save
 * @param savedAt last save
 * @param boundAt when a draft of a new object was bound to what was created (FR-003)
 */
// The ciphertexts are copied in and out; equals and hashCode are overridden below.
@SuppressWarnings("ArrayRecordComponent")
record DraftDocument(
    String id,
    String accountId,
    DraftTarget target,
    @Nullable Long baseVersion,
    StoredState state,
    WrappedDataKey dataKey,
    byte[] values,
    byte[] label,
    Instant createdAt,
    Instant savedAt,
    @Nullable Instant boundAt) {

  /** Copies the ciphertexts so the record cannot be changed from outside. */
  DraftDocument {
    values = values.clone();
    label = label.clone();
  }

  /**
   * The encrypted values.
   *
   * @return a copy of the ciphertext
   */
  @Override
  public byte[] values() {
    return values.clone();
  }

  /**
   * The encrypted label.
   *
   * @return a copy of the ciphertext, empty without a label
   */
  @Override
  public byte[] label() {
    return label.clone();
  }

  /**
   * Tells whether the draft has a label.
   *
   * @return true if a name was entered for a new mandate
   */
  boolean hasLabel() {
    return label.length > 0;
  }

  /**
   * Hides the ciphertexts.
   *
   * @return ID, form and state only
   */
  @Override
  public String toString() {
    return "DraftDocument[id=" + id + ", form=" + target.form() + ", state=" + state + "]";
  }

  /**
   * Same content.
   *
   * @param other the other object
   * @return true for the same ID and save time
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof DraftDocument draft
        && draft.id.equals(id)
        && draft.savedAt.equals(savedAt);
  }

  /**
   * Hash of ID and save time.
   *
   * @return the hash
   */
  @Override
  public int hashCode() {
    return id.hashCode() * 31 + savedAt.hashCode();
  }

  /**
   * Converts to the stored document.
   *
   * @return the BSON document
   */
  Document toBson() {
    Document document =
        new Document("_id", id)
            .append("accountId", accountId)
            .append("form", target.form().name())
            .append("mandateId", target.mandateId())
            .append("objectId", target.objectId())
            .append("targetKey", target.key())
            .append("baseVersion", baseVersion)
            .append("state", state.name())
            .append("dataKey", new Binary(dataKey.bytes()))
            .append("values", new Binary(values))
            .append("label", label.length == 0 ? null : new Binary(label))
            .append("createdAt", Date.from(createdAt))
            .append("savedAt", Date.from(savedAt))
            .append("boundAt", boundAt == null ? null : Date.from(boundAt));
    return document;
  }

  /**
   * Reads a stored document.
   *
   * @param document the BSON document
   * @return the draft
   */
  static DraftDocument fromBson(Document document) {
    Binary label = document.get("label", Binary.class);
    Binary values = document.get("values", Binary.class);
    Date boundAt = document.getDate("boundAt");
    Number baseVersion = document.get("baseVersion", Number.class);
    return new DraftDocument(
        document.getString("_id"),
        document.getString("accountId"),
        new DraftTarget(
            DraftForm.valueOf(document.getString("form")),
            document.getString("mandateId"),
            document.getString("objectId")),
        baseVersion == null ? null : baseVersion.longValue(),
        StoredState.valueOf(document.getString("state")),
        WrappedDataKey.of(document.get("dataKey", Binary.class).getData()),
        values == null ? new byte[0] : values.getData(),
        label == null ? new byte[0] : label.getData(),
        document.getDate("createdAt").toInstant(),
        document.getDate("savedAt").toInstant(),
        boundAt == null ? null : boundAt.toInstant());
  }

  /** Stored state of a draft; archived and deleted objects are derived on read (research R4). */
  enum StoredState {
    /** Saved after the last successful save of the form. */
    OPEN,
    /** The form was saved after the last draft save. */
    SAVED
  }
}
