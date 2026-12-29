package de.vera.next.annex.internal.document;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/**
 * The fields of a product information sheet in the order of the regulation (043 FR-001 to FR-005,
 * FR-010, FR-012; data-model.md). Order, headings, icons and signs are prescribed by Art. 1, 4, 6
 * and 7 of Implementing Regulation (EU) 2017/1469; the limits are technical.
 */
public enum SheetField {
  /** Name, seat and member state of the insurer (Art. 1). */
  @JsonProperty("company")
  COMPANY("company", 200, 1),
  /** Regulatory status of the insurer (Art. 1). */
  @JsonProperty("status")
  STATUS("status", 200, 1),
  /** Supervisory authority with its address; explains the status (Art. 1). */
  @JsonProperty("authority")
  AUTHORITY("authority", 200, 1),
  /** Name of the product. */
  @JsonProperty("product")
  PRODUCT("product", 150, 1),
  /** Where the complete information is (Art. 2). */
  @JsonProperty("notice")
  NOTICE("notice", 500, 10),
  /** Kind of insurance; the only section without an icon. */
  @JsonProperty("type")
  TYPE("type", "Um welche Art von Versicherung handelt es sich?", null, SheetSign.NEUTRAL),
  /** What is covered. */
  @JsonProperty("insured")
  INSURED("insured", "Was ist versichert?", "insured", SheetSign.CHECK_GREEN),
  /** What is not covered. */
  @JsonProperty("notInsured")
  NOT_INSURED("notInsured", "Was ist nicht versichert?", "not-insured", SheetSign.CROSS_RED),
  /** Restrictions of the cover. */
  @JsonProperty("restrictions")
  RESTRICTIONS(
      "restrictions",
      "Gibt es Deckungsbeschränkungen?",
      "restrictions",
      SheetSign.EXCLAMATION_ORANGE),
  /** Where the cover applies. */
  @JsonProperty("area")
  AREA("area", "Wo bin ich versichert?", "area", SheetSign.CHECK_BLUE),
  /** Obligations of the member. */
  @JsonProperty("obligations")
  OBLIGATIONS("obligations", "Welche Verpflichtungen habe ich?", "obligations", SheetSign.NEUTRAL),
  /** When and how to pay. */
  @JsonProperty("payment")
  PAYMENT("payment", "Wann und wie zahle ich?", "payment", SheetSign.NEUTRAL),
  /** Beginning and end of the cover. */
  @JsonProperty("term")
  TERM("term", "Wann beginnt und endet die Deckung?", "term", SheetSign.NEUTRAL),
  /** How to cancel. */
  @JsonProperty("cancellation")
  CANCELLATION(
      "cancellation", "Wie kann ich den Vertrag kündigen?", "cancellation", SheetSign.NEUTRAL);

  /** Most characters of a section. */
  private static final int SECTION_LENGTH = 5_000;

  /** Most lines of a section. */
  private static final int SECTION_LINES = 200;

  private final String key;
  private final int maxLength;
  private final int maxLines;
  private final @Nullable String heading;
  private final @Nullable String icon;
  private final SheetSign sign;

  /**
   * Creates a field of the head.
   *
   * @param key the name in the contract and the database
   * @param maxLength most characters
   * @param maxLines most lines
   */
  SheetField(String key, int maxLength, int maxLines) {
    this.key = key;
    this.maxLength = maxLength;
    this.maxLines = maxLines;
    this.heading = null;
    this.icon = null;
    this.sign = SheetSign.NEUTRAL;
  }

  /**
   * Creates a section.
   *
   * @param key the name in the contract and the database
   * @param heading the prescribed heading
   * @param icon the name of the prescribed icon, or {@code null}
   * @param sign the sign of its items
   */
  SheetField(String key, String heading, @Nullable String icon, SheetSign sign) {
    this.key = key;
    this.maxLength = SECTION_LENGTH;
    this.maxLines = SECTION_LINES;
    this.heading = heading;
    this.icon = icon;
    this.sign = sign;
  }

  /**
   * The name of the field.
   *
   * @return the name in the contract and the database
   */
  public String key() {
    return key;
  }

  /**
   * The largest length.
   *
   * @return most characters
   */
  public int maxLength() {
    return maxLength;
  }

  /**
   * The largest number of lines.
   *
   * @return most lines
   */
  public int maxLines() {
    return maxLines;
  }

  /**
   * Whether the section needs an item, because the regulation wants its sign (FR-011).
   *
   * @return {@code true} for sections with a coloured sign
   */
  public boolean needsItem() {
    return sign != SheetSign.NEUTRAL;
  }

  /**
   * The heading of a section.
   *
   * @return the heading, or {@code null} for the fields of the head
   */
  @Nullable String heading() {
    return heading;
  }

  /**
   * The icon of a section.
   *
   * @return the name of the drawing, or {@code null} without
   */
  @Nullable String icon() {
    return icon;
  }

  /**
   * The sign of the items.
   *
   * @return the sign
   */
  SheetSign sign() {
    return sign;
  }
}
