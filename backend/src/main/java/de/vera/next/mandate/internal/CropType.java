package de.vera.next.mandate.internal;

import org.jspecify.annotations.Nullable;

/**
 * Crop type of a harvest value position (014 FR-002, FR-003; research R1). It decides which inputs
 * the position has and how its amount follows from them.
 */
public enum CropType {
  /** Getreide: area × yield per ha × price per dt. */
  GRAIN(Input.AREA, "Getreide"),
  /** Stroh: area × yield per ha × price per dt. */
  STRAW(Input.AREA, "Stroh"),
  /** Futter: area × yield per ha × price per dt. */
  FORAGE(Input.AREA, "Futter"),
  /** Hackfrüchte: area × yield per ha × price per dt. */
  ROOT_CROPS(Input.AREA, "Hackfrüchte"),
  /** Sonderkultur: area × yield per ha × price, in a chosen unit; the title is required. */
  SPECIAL_CROP(Input.AREA, null),
  /** Futterzukauf: quantity in dt × price per dt. */
  PURCHASED_FEED(Input.QUANTITY, "Futterzukauf"),
  /** Silomais: quantity in m³ × price per m³. */
  SILAGE_MAIZE(Input.QUANTITY, "Silomais"),
  /** Vorräte aus alter Ernte: amount only. */
  OLD_HARVEST_STOCKS(Input.AMOUNT, "Vorräte aus alter Ernte"),
  /** Aufräumarbeiten: amount only; not the insured sum 7 of the mandate. */
  CLEARANCE_WORK(Input.AMOUNT, "Aufräumarbeiten");

  /** What the amount is calculated from. */
  private enum Input {
    /** Area, yield per ha and price. */
    AREA,
    /** Quantity and price. */
    QUANTITY,
    /** Nothing: the amount is entered. */
    AMOUNT
  }

  private final Input input;
  private final @Nullable String title;

  /**
   * Creates a crop type.
   *
   * @param input what the amount is calculated from
   * @param title the default title, or null if the title must be entered
   */
  CropType(Input input, @Nullable String title) {
    this.input = input;
    this.title = title;
  }

  /**
   * Whether the amount is calculated from area, yield per ha and price.
   *
   * @return true for Getreide, Stroh, Futter, Hackfrüchte and Sonderkultur
   */
  public boolean byArea() {
    return input == Input.AREA;
  }

  /**
   * Whether the amount is calculated from quantity and price.
   *
   * @return true for Futterzukauf and Silomais
   */
  public boolean byQuantity() {
    return input == Input.QUANTITY;
  }

  /**
   * Whether the server calculates the amount (FR-005).
   *
   * @return false for Vorräte aus alter Ernte and Aufräumarbeiten
   */
  public boolean calculated() {
    return input != Input.AMOUNT;
  }

  /**
   * The title used when none is entered (FR-006).
   *
   * @return the German name, or null for Sonderkultur, whose title is required
   */
  public @Nullable String title() {
    return title;
  }
}
