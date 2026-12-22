package de.vera.next.organisation;

/**
 * Head or foot of the insurance certificate do not fit on the page with this letterhead (021
 * FR-020); nothing is shortened.
 */
public final class LetterheadTooLongException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** The part of the page that overflows. */
  public enum Part {
    /** The head of every page: name, web address, office, board. */
    HEADER,
    /** The foot of page 1: chairman, manager, office, bank account. */
    FOOTER
  }

  private final Part part;

  /**
   * Creates the exception.
   *
   * @param part the part that overflows
   */
  public LetterheadTooLongException(Part part) {
    super("letterhead too long for the " + part.name().toLowerCase(java.util.Locale.ROOT));
    this.part = part;
  }

  /**
   * Returns the part that overflows.
   *
   * @return the part
   */
  public Part part() {
    return part;
  }
}
