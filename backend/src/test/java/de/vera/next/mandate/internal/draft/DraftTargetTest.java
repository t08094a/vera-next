package de.vera.next.mandate.internal.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Form target of a draft (025 FR-003, data-model.md: mandate_drafts.targetKey). */
class DraftTargetTest {

  private static final String MANDATE = "AAAAAAAAAAAAAAAAAAAAAB";

  private static final String OBJECT = "BBBBBBBBBBBBBBBBBBBBBB";

  /** The key names form, mandate and object, with {@code new} for what does not exist yet. */
  @Test
  @DisplayName("Schlüssel je Formular")
  void keys() {
    assertThat(DraftTarget.of(DraftForm.MANDATE_CREATE, null, null).key())
        .isEqualTo("MANDATE_CREATE/new/-");
    assertThat(DraftTarget.of(DraftForm.MANDATE_EDIT, MANDATE, null).key())
        .isEqualTo("MANDATE_EDIT/" + MANDATE + "/-");
    assertThat(DraftTarget.of(DraftForm.POSITION, MANDATE, null).key())
        .isEqualTo("POSITION/" + MANDATE + "/new");
    assertThat(DraftTarget.of(DraftForm.BUILDING, MANDATE, OBJECT).key())
        .isEqualTo("BUILDING/" + MANDATE + "/" + OBJECT);
  }

  /** A target is new if its mandate or object does not exist yet. */
  @Test
  @DisplayName("neue Ziele")
  void newTargets() {
    assertThat(DraftTarget.of(DraftForm.MANDATE_CREATE, null, null).isNew()).isTrue();
    assertThat(DraftTarget.of(DraftForm.POSITION_GROUP, MANDATE, null).isNew()).isTrue();
    assertThat(DraftTarget.of(DraftForm.POSITION, MANDATE, OBJECT).isNew()).isFalse();
    assertThat(DraftTarget.of(DraftForm.MANDATE_EDIT, MANDATE, null).isNew()).isFalse();
  }

  /** The mandate is required except at creation, and refused there. */
  @Test
  @DisplayName("Mandat Pflicht außer beim Anlegen")
  void mandateRules() {
    assertErrors(() -> DraftTarget.of(DraftForm.MANDATE_EDIT, null, null), "mandateId", "REQUIRED");
    assertErrors(() -> DraftTarget.of(DraftForm.POSITION, null, OBJECT), "mandateId", "REQUIRED");
    assertErrors(
        () -> DraftTarget.of(DraftForm.MANDATE_CREATE, MANDATE, null), "mandateId", "NOT_ALLOWED");
  }

  /** The mandate forms have no object. */
  @Test
  @DisplayName("Mandatsformulare ohne Objekt")
  void objectRules() {
    assertErrors(
        () -> DraftTarget.of(DraftForm.MANDATE_EDIT, MANDATE, OBJECT), "objectId", "NOT_ALLOWED");
    assertErrors(
        () -> DraftTarget.of(DraftForm.MANDATE_CREATE, null, OBJECT), "objectId", "NOT_ALLOWED");
  }

  /** IDs must have the form of the random IDs, so nothing else reaches a query. */
  @Test
  @DisplayName("IDs mit falscher Form abgewiesen")
  void malformedIds() {
    assertErrors(() -> DraftTarget.of(DraftForm.MANDATE_EDIT, "x", null), "mandateId", "INVALID");
    assertErrors(
        () -> DraftTarget.of(DraftForm.POSITION, MANDATE, "{\"$ne\":1}"), "objectId", "INVALID");
  }

  /** After saving a new mandate or object the draft points to what was created (FR-003). */
  @Test
  @DisplayName("Bindung nach dem Speichern")
  void binding() {
    assertThat(DraftTarget.of(DraftForm.MANDATE_CREATE, null, null).bound(MANDATE, null))
        .isEqualTo(DraftTarget.of(DraftForm.MANDATE_EDIT, MANDATE, null));
    assertThat(DraftTarget.of(DraftForm.POSITION, MANDATE, null).bound(MANDATE, OBJECT))
        .isEqualTo(DraftTarget.of(DraftForm.POSITION, MANDATE, OBJECT));
    assertErrors(
        () -> DraftTarget.of(DraftForm.POSITION, MANDATE, null).bound(MANDATE, null),
        "objectId",
        "REQUIRED");
    assertErrors(
        () -> DraftTarget.of(DraftForm.POSITION, MANDATE, null).bound(OBJECT, OBJECT),
        "mandateId",
        "NOT_ALLOWED");
    assertErrors(
        () -> DraftTarget.of(DraftForm.MANDATE_CREATE, null, null).bound(MANDATE, OBJECT),
        "objectId",
        "NOT_ALLOWED");
  }

  /**
   * Asserts that an action fails with exactly one field error.
   *
   * @param action the action
   * @param field the expected field
   * @param code the expected code
   */
  private static void assertErrors(Runnable action, String field, String code) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e -> assertThat(e.errors()).containsExactly(new FieldError(field, code)));
  }
}
