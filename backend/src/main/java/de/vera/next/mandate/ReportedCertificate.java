package de.vera.next.mandate;

/** The certificate page of a closed version, to be delivered to the office (046 FR-011). */
public final class ReportedCertificate {

  private final String fileName;
  private final byte[] pdf;

  /**
   * Creates the file.
   *
   * @param fileName the file name, ASCII only, without personal data
   * @param pdf the page
   */
  public ReportedCertificate(String fileName, byte[] pdf) {
    this.fileName = fileName;
    this.pdf = pdf.clone();
  }

  /**
   * The file name.
   *
   * @return ASCII characters only
   */
  public String fileName() {
    return fileName;
  }

  /**
   * The page.
   *
   * @return a copy of the PDF
   */
  public byte[] pdf() {
    return pdf.clone();
  }
}
