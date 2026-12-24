package de.vera.next.mandate.internal.draft;

import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The forms with drafts and the allowlist of their values (025 FR-001, FR-010, research R3).
 *
 * <p>The allowlist comes from {@value #RESOURCE}, which the frontend checks its field lists
 * against. Values are raw inputs of the form: text or truth values. Only technical rules apply
 * (known field, type, length, characters); business rules apply when the form is saved.
 */
public enum DraftForm {

  /** Creation of a mandate. */
  MANDATE_CREATE,

  /** Change of the master data and bank account of a mandate. */
  MANDATE_EDIT,

  /** Creation or renaming of a building. */
  BUILDING,

  /** Creation or change of a position. */
  POSITION,

  /** Creation or change of a position group. */
  POSITION_GROUP;

  /** Classpath resource with the allowlist. */
  static final String RESOURCE = "/mandate/draft-fields.json";

  /** Most fields of one draft (contracts/api.md: DraftValues). */
  static final int MAX_FIELDS = 80;

  /** Field of the errors that concern the values as a whole. */
  private static final String VALUES = "values";

  /** Allowlists per form, read once. */
  private static final Map<DraftForm, Map<String, Field>> FIELDS = read();

  /**
   * The allowed fields of this form.
   *
   * @return field name to rule, unmodifiable
   */
  public Map<String, Field> fields() {
    return Objects.requireNonNull(FIELDS.get(this));
  }

  /**
   * Tells whether the form creates a mandate, so a draft of it has no mandate yet.
   *
   * @return true for {@link #MANDATE_CREATE}
   */
  public boolean createsMandate() {
    return this == MANDATE_CREATE;
  }

  /**
   * Tells whether the form edits an object of a mandate (building, position, group).
   *
   * @return true for the forms of objects
   */
  public boolean hasObject() {
    return this == BUILDING || this == POSITION || this == POSITION_GROUP;
  }

  /**
   * Checks values against the allowlist. Unknown fields are reported without their name, so an
   * answer never repeats input.
   *
   * @param values the raw values of the form
   * @return the field errors, empty if the values may be stored
   */
  public List<FieldError> check(Map<String, ? extends @Nullable Object> values) {
    if (values.size() > MAX_FIELDS) {
      return List.of(new FieldError(VALUES, "TOO_MANY_FIELDS"));
    }
    Map<String, Field> allowed = fields();
    List<FieldError> errors = new ArrayList<>();
    boolean unknown = false;
    for (Map.Entry<String, ? extends @Nullable Object> entry : values.entrySet()) {
      Field field = allowed.get(entry.getKey());
      if (field == null) {
        unknown = true;
      } else {
        String code = field.check(entry.getValue());
        if (code != null) {
          errors.add(new FieldError(VALUES + "." + entry.getKey(), code));
        }
      }
    }
    if (unknown) {
      errors.add(0, new FieldError(VALUES, "UNKNOWN_FIELD"));
    }
    return List.copyOf(errors);
  }

  /**
   * Reads the allowlist from the classpath.
   *
   * @return the fields per form
   */
  private static Map<DraftForm, Map<String, Field>> read() {
    ObjectMapper json = JsonMapper.builder().build();
    JsonNode root;
    try (InputStream in =
        Objects.requireNonNull(DraftForm.class.getResourceAsStream(RESOURCE), RESOURCE)) {
      root = json.readTree(in);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    Map<DraftForm, Map<String, Field>> result = new LinkedHashMap<>();
    for (DraftForm form : values()) {
      String set = root.required("forms").required(form.name()).asString();
      Map<String, Field> fields = new LinkedHashMap<>();
      root.required("fieldSets")
          .required(set)
          .properties()
          .forEach(entry ->
              fields.put(
                  entry.getKey(),
                  new Field(
                      FieldType.valueOf(
                          entry
                              .getValue()
                              .required("type")
                              .asString()
                              .toUpperCase(java.util.Locale.ROOT)),
                      entry.getValue().path("max").asInt(0))));
      result.put(form, Map.copyOf(fields));
    }
    return Map.copyOf(result);
  }

  /** Kind of a field. */
  public enum FieldType {
    /** Single line text. */
    TEXT,
    /** Text with line breaks. */
    MULTILINE,
    /** Truth value of a switch. */
    BOOL
  }

  /**
   * Rule of one field.
   *
   * @param type kind of the field
   * @param maxLength most characters of a text field; 0 for truth values
   */
  public record Field(FieldType type, int maxLength) {

    /**
     * Checks one value.
     *
     * @param value the raw value
     * @return the error code, or null if allowed
     */
    @Nullable String check(@Nullable Object value) {
      if (type == FieldType.BOOL) {
        return value instanceof Boolean ? null : "INVALID_TYPE";
      }
      if (!(value instanceof String text)) {
        return "INVALID_TYPE";
      }
      boolean multiline = type == FieldType.MULTILINE;
      if (!text.codePoints().allMatch(c -> allowedCharacter(c, multiline))) {
        return "INVALID_CHARACTERS";
      }
      return text.codePointCount(0, text.length()) > maxLength ? "TOO_LONG" : null;
    }

    /**
     * Characters as in the forms of the mandate; a space counts, so half typed inputs stay.
     *
     * @param codePoint the character
     * @param multiline whether line breaks are allowed
     * @return true if allowed
     */
    private static boolean allowedCharacter(int codePoint, boolean multiline) {
      return codePoint == ' ' || MandateInputValidator.allowed(codePoint, multiline);
    }
  }
}
