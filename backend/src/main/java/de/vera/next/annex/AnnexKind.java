package de.vera.next.annex;

/** The annexes of the application (041 FR-001). Stored by name. */
public enum AnnexKind {

  /** Product information („Produktinformationsblatt“). */
  PRODUCT_INFORMATION("Produktinformationsblatt", "Produktinformationsblatt"),

  /** Record of the consultation („Beratungsprotokoll“). */
  CONSULTATION_RECORD("Beratungsprotokoll", "Beratungsprotokoll"),

  /** Receipt of the documents, to be signed („Empfangsbestätigung“). */
  RECEIPT("Empfangsbestätigung", "Empfangsbestaetigung"),

  /** Privacy notice („Datenschutzinformation“). */
  PRIVACY_NOTICE("Datenschutzinformation", "Datenschutzinformation"),

  /** SEPA direct debit mandate, to be signed („SEPA-Lastschriftmandat“). */
  SEPA_MANDATE("SEPA-Lastschriftmandat", "SEPA-Lastschriftmandat");

  private final String title;
  private final String fileName;

  /**
   * Creates a kind.
   *
   * @param title the title on the document
   * @param fileName the beginning of the file name, ASCII only
   */
  AnnexKind(String title, String fileName) {
    this.title = title;
    this.fileName = fileName;
  }

  /**
   * The title on the document.
   *
   * @return the German title
   */
  public String title() {
    return title;
  }

  /**
   * The beginning of the file name (FR-025).
   *
   * @return ASCII characters only
   */
  public String fileName() {
    return fileName;
  }
}
