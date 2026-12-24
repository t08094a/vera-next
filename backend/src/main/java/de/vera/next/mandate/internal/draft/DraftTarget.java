package de.vera.next.mandate.internal.draft;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The form target of a draft: form, mandate and object, or new (025 FR-003, research R4; data-model
 * .md: {@code mandate_drafts.targetKey}). There is at most one draft per account and target.
 *
 * @param form the form
 * @param mandateId the mandate; null only when a mandate is created
 * @param objectId the building, position or group; null for a new one and for the mandate forms
 */
public record DraftTarget(DraftForm form, @Nullable String mandateId, @Nullable String objectId) {

  /** Form of the random IDs of mandates and their objects: 128 bits in Base64url. */
  private static final Pattern RANDOM_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

  /** Part of the key for a mandate or object that does not exist yet. */
  private static final String NEW = "new";

  /** Part of the key of the mandate forms, which have no object. */
  private static final String NONE = "-";

  /** Field name of the mandate in errors. */
  private static final String MANDATE_ID = "mandateId";

  /** Field name of the object in errors. */
  private static final String OBJECT_ID = "objectId";

  /**
   * Checks and creates a target.
   *
   * @param form the form
   * @param mandateId the mandate, null when a mandate is created
   * @param objectId the object, null for a new one and for the mandate forms
   * @return the target
   * @throws ValidationFailedException with the fields {@code mandateId} and {@code objectId}
   */
  public static DraftTarget of(
      DraftForm form, @Nullable String mandateId, @Nullable String objectId) {
    List<FieldError> errors = new ArrayList<>();
    if (form.createsMandate()) {
      refuse(mandateId, MANDATE_ID, errors);
    } else {
      require(mandateId, MANDATE_ID, errors);
    }
    if (form.hasObject()) {
      wellFormed(objectId, OBJECT_ID, errors);
    } else {
      refuse(objectId, OBJECT_ID, errors);
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return new DraftTarget(form, mandateId, objectId);
  }

  /**
   * The key that is unique per account.
   *
   * @return form, mandate and object separated by slashes
   */
  public String key() {
    String object = form.hasObject() ? (objectId == null ? NEW : objectId) : NONE;
    return form.name() + "/" + (mandateId == null ? NEW : mandateId) + "/" + object;
  }

  /**
   * Tells whether the mandate or object of the target does not exist yet.
   *
   * @return true for a new mandate or a new object
   */
  public boolean isNew() {
    return form.createsMandate() || (form.hasObject() && objectId == null);
  }

  /**
   * The target after a new mandate or object was saved: the draft then belongs to it, so its
   * retention applies (FR-003, FR-011).
   *
   * @param createdMandateId the mandate that was created or that holds the new object
   * @param createdObjectId the object that was created, null for a new mandate
   * @return the target as when editing
   * @throws ValidationFailedException if the target is not new or the IDs do not fit
   */
  public DraftTarget bound(String createdMandateId, @Nullable String createdObjectId) {
    List<FieldError> errors = new ArrayList<>();
    if (form.createsMandate()) {
      wellFormed(createdMandateId, MANDATE_ID, errors);
      refuse(createdObjectId, OBJECT_ID, errors);
    } else {
      if (!createdMandateId.equals(mandateId)) {
        errors.add(new FieldError(MANDATE_ID, "NOT_ALLOWED"));
      }
      if (!isNew()) {
        refuse(createdObjectId, OBJECT_ID, errors);
      } else {
        require(createdObjectId, OBJECT_ID, errors);
      }
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return form.createsMandate()
        ? new DraftTarget(DraftForm.MANDATE_EDIT, createdMandateId, null)
        : new DraftTarget(form, mandateId, createdObjectId == null ? objectId : createdObjectId);
  }

  /**
   * Adds an error if the ID is missing or malformed.
   *
   * @param id the ID
   * @param field the field name
   * @param errors collected errors
   */
  private static void require(@Nullable String id, String field, List<FieldError> errors) {
    if (id == null) {
      errors.add(new FieldError(field, "REQUIRED"));
    } else {
      wellFormed(id, field, errors);
    }
  }

  /**
   * Adds an error if the ID is given but malformed.
   *
   * @param id the ID, may be missing
   * @param field the field name
   * @param errors collected errors
   */
  private static void wellFormed(@Nullable String id, String field, List<FieldError> errors) {
    if (id != null && !RANDOM_ID.matcher(id).matches()) {
      errors.add(new FieldError(field, "INVALID"));
    }
  }

  /**
   * Adds an error if the ID is given although not allowed.
   *
   * @param id the ID
   * @param field the field name
   * @param errors collected errors
   */
  private static void refuse(@Nullable String id, String field, List<FieldError> errors) {
    if (id != null) {
      errors.add(new FieldError(field, "NOT_ALLOWED"));
    }
  }
}
