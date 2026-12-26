package de.vera.next.mandate.internal;

/** The two letters a termination can have (030 FR-010; contracts/api.md: kind). */
public enum LetterKind {

  /** The letter of the termination. */
  TERMINATION("termination", "Kuendigung", "termination.letter"),

  /** The letter of the revocation. */
  REVOCATION("revocation", "Ruecknahme", "termination.revocationLetter");

  private final String path;
  private final String fileName;
  private final String field;

  /**
   * Names the kind.
   *
   * @param path the segment in the path of the endpoints
   * @param fileName the beginning of the suggested file name
   * @param field the field path in the change log
   */
  LetterKind(String path, String fileName, String field) {
    this.path = path;
    this.fileName = fileName;
    this.field = field;
  }

  /**
   * The segment in the path of the endpoints.
   *
   * @return the segment
   */
  public String path() {
    return path;
  }

  /**
   * The beginning of the suggested file name (030 FR-015).
   *
   * @return the kind in German without umlauts
   */
  public String fileName() {
    return fileName;
  }

  /**
   * The field path in the change log.
   *
   * @return the field path
   */
  String field() {
    return field;
  }
}
