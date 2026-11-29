package de.vera.next.audit;

import org.jspecify.annotations.Nullable;

/**
 * Old and new value of one field (FR-033). Values are personal data; {@link #toString()} shows only
 * the field name (research R11).
 *
 * @param field path of the field, for example {@code bankAccount.iban}
 * @param oldValue the value before, or null if there was none
 * @param newValue the value after, or null if there is none
 */
public record FieldChange(String field, @Nullable String oldValue, @Nullable String newValue) {

  /**
   * Checks the field name.
   *
   * @param field path of the field
   * @param oldValue the value before
   * @param newValue the value after
   */
  public FieldChange {
    if (field.isBlank()) {
      throw new IllegalArgumentException("A field change needs a field name");
    }
  }

  /**
   * Tells whether the change carries any value.
   *
   * @return true if the old or the new value is present
   */
  public boolean hasValues() {
    return oldValue != null || newValue != null;
  }

  /**
   * Returns the field name only.
   *
   * @return {@code FieldChange[field=...]}
   */
  @Override
  public String toString() {
    return "FieldChange[field=" + field + "]";
  }
}
