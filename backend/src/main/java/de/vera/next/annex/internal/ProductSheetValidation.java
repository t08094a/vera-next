package de.vera.next.annex.internal;

import de.vera.next.annex.internal.document.AnnexMarkup;
import de.vera.next.annex.internal.document.ProductSheet;
import de.vera.next.annex.internal.document.SheetField;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Checks the fields of a product information sheet (043 FR-011, FR-012, plan T-S3, T-S4;
 * data-model.md „Prüfregeln“). The limits of the fields are in {@link SheetField}. The number of
 * pages is checked only when publishing, by {@link AnnexTexts}.
 */
final class ProductSheetValidation {

  /** Most characters of a sheet. */
  static final int MAX_LENGTH = 20_000;

  /** Utility class. */
  private ProductSheetValidation() {}

  /**
   * Checks a sheet.
   *
   * @param input the fields as sent
   * @param errors gets one code per invalid field, in the order of the form
   * @return the sheet without blanks at both ends of its fields, or empty if a field is invalid
   */
  static Optional<ProductSheet> check(
      @Nullable Map<SheetField, ? extends @Nullable String> input, List<FieldError> errors) {
    if (input == null) {
      errors.add(new FieldError(AnnexBodyValidation.SHEET, "REQUIRED"));
      return Optional.empty();
    }
    Map<SheetField, String> texts = new EnumMap<>(SheetField.class);
    boolean valid = true;
    for (SheetField field : SheetField.values()) {
      String sent = input.get(field);
      String trimmed = sent == null ? "" : AnnexTextValidation.trimmed(sent);
      String error = error(field, sent == null ? "" : sent, trimmed);
      if (error != null) {
        errors.add(new FieldError(AnnexBodyValidation.SHEET + "." + field.key(), error));
        valid = false;
      }
      texts.put(field, trimmed);
    }
    if (valid && texts.values().stream().mapToInt(String::length).sum() > MAX_LENGTH) {
      errors.add(new FieldError(AnnexBodyValidation.SHEET, "TOO_LONG"));
      valid = false;
    }
    return valid ? Optional.of(new ProductSheet(texts)) : Optional.empty();
  }

  /**
   * The first rule a field breaks.
   *
   * @param field the field
   * @param sent the text as sent
   * @param trimmed the text without blanks at both ends
   * @return the code, or {@code null}
   */
  private static @Nullable String error(SheetField field, String sent, String trimmed) {
    String error = AnnexTextValidation.error(sent, trimmed, field.maxLength(), field.maxLines());
    if (error == null && field.needsItem() && !AnnexMarkup.hasItem(trimmed)) {
      return "ITEM_REQUIRED";
    }
    return error;
  }
}
