package de.vera.next.annex.internal.document;

/**
 * The signs before the items of a product information sheet (043 FR-005; Art. 6 of Implementing
 * Regulation (EU) 2017/1469). They differ in shape, so they work without colour, too.
 */
enum SheetSign {
  /** Covered: a green tick. */
  CHECK_GREEN("check-green"),
  /** Not covered: a red X. */
  CROSS_RED("cross-red"),
  /** A restriction: an orange exclamation mark. */
  EXCLAMATION_ORANGE("exclamation-orange"),
  /** A place of cover: a blue tick. */
  CHECK_BLUE("check-blue"),
  /** Any other item and every optional cover: a plain bullet. */
  NEUTRAL("bullet");

  private final String icon;

  /**
   * Creates a sign.
   *
   * @param icon the name of the drawing
   */
  SheetSign(String icon) {
    this.icon = icon;
  }

  /**
   * The drawing of the sign.
   *
   * @return its name
   */
  String icon() {
    return icon;
  }
}
