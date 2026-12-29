package de.vera.next.annex.internal.document;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The checked texts of a product information sheet (043 FR-010): exactly one for each {@link
 * SheetField}. Cannot be changed.
 *
 * @param texts the texts, in the order of the fields
 */
public record ProductSheet(Map<SheetField, String> texts) {

  /**
   * Copies the texts.
   *
   * @param texts the texts
   * @throws IllegalArgumentException if one is missing
   */
  public ProductSheet {
    Map<SheetField, String> copy = new EnumMap<>(SheetField.class);
    copy.putAll(texts);
    if (copy.size() != SheetField.values().length) {
      throw new IllegalArgumentException("a sheet needs all its fields");
    }
    texts = Collections.unmodifiableMap(copy);
  }

  /**
   * The text of a field.
   *
   * @param field the field
   * @return the text
   */
  public String text(SheetField field) {
    return Objects.requireNonNull(texts.get(field));
  }

  /**
   * Hides the texts.
   *
   * @return the name only
   */
  @Override
  public String toString() {
    return "ProductSheet";
  }
}
