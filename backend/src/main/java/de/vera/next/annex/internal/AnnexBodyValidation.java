package de.vera.next.annex.internal;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.SheetField;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Checks the input for an annex (041 FR-012, 043 FR-012, FR-013): the product information takes
 * only a sheet, every other annex only a text (plan T-S6).
 */
public final class AnnexBodyValidation {

  /** The field of the text in the contract. */
  static final String TEXT = "text";

  /** The field of the sheet in the contract. */
  static final String SHEET = "sheet";

  /** Utility class. */
  private AnnexBodyValidation() {}

  /**
   * Checks the input of a publication.
   *
   * @param kind the annex
   * @param version the number of the version read before, 0 without
   * @param text the text
   * @param sheet the fields of the sheet
   * @return the checked content
   * @throws ValidationFailedException with one code per invalid field
   */
  public static AnnexBody forPublishing(
      AnnexKind kind,
      @Nullable Long version,
      @Nullable String text,
      @Nullable Map<SheetField, ? extends @Nullable String> sheet) {
    List<FieldError> errors = new ArrayList<>();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    return check(kind, text, sheet, errors);
  }

  /**
   * Checks the input of a sample.
   *
   * @param kind the annex
   * @param text the text
   * @param sheet the fields of the sheet
   * @return the checked content
   * @throws ValidationFailedException with one code per invalid field
   */
  public static AnnexBody forSample(
      AnnexKind kind,
      @Nullable String text,
      @Nullable Map<SheetField, ? extends @Nullable String> sheet) {
    return check(kind, text, sheet, new ArrayList<>());
  }

  /**
   * Checks the content.
   *
   * @param kind the annex
   * @param text the text
   * @param sheet the fields of the sheet
   * @param errors errors of other fields; gets those of the content
   * @return the checked content
   */
  private static AnnexBody check(
      AnnexKind kind,
      @Nullable String text,
      @Nullable Map<SheetField, ? extends @Nullable String> sheet,
      List<FieldError> errors) {
    AnnexBody body;
    if (kind == AnnexKind.PRODUCT_INFORMATION) {
      if (text != null) {
        errors.add(new FieldError(TEXT, "NOT_ALLOWED"));
      }
      body = ProductSheetValidation.check(sheet, errors).map(Sheet::new).orElse(null);
    } else {
      if (sheet != null) {
        errors.add(new FieldError(SHEET, "NOT_ALLOWED"));
      }
      body = new PlainText(AnnexTextValidation.check(text, errors));
    }
    if (body == null || !errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return body;
  }
}
