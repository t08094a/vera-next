package de.vera.next.organisation.internal;

import java.util.Optional;

/** The two usages of a logo (022 data-model.md: Logo._id) with their history field. */
public enum LogoUsage {
  /** The logo of the program surface, public (FR-007). */
  PROGRAM("program", "logo_program", "PROGRAM_LOGO"),
  /** The logo of the insurance certificate (FR-004). */
  CERTIFICATE("certificate", "logo_certificate", "CERTIFICATE_LOGO");

  private final String path;
  private final String documentId;
  private final String historyField;

  /**
   * Creates the usage.
   *
   * @param path the part of the address
   * @param documentId the ID of the document in the collection {@code organisation}
   * @param historyField the field of the change history
   */
  LogoUsage(String path, String documentId, String historyField) {
    this.path = path;
    this.documentId = documentId;
    this.historyField = historyField;
  }

  /**
   * Finds the usage of an address part; only {@code program} and {@code certificate}.
   *
   * @param path the part of the address
   * @return the usage, or empty for anything else
   */
  public static Optional<LogoUsage> ofPath(String path) {
    for (LogoUsage usage : values()) {
      if (usage.path.equals(path)) {
        return Optional.of(usage);
      }
    }
    return Optional.empty();
  }

  /**
   * Returns the ID of the document.
   *
   * @return {@code logo_program} or {@code logo_certificate}
   */
  String documentId() {
    return documentId;
  }

  /**
   * Returns the field of the change history.
   *
   * @return {@code PROGRAM_LOGO} or {@code CERTIFICATE_LOGO}
   */
  String historyField() {
    return historyField;
  }
}
