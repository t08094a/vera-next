package de.vera.next.mandate.internal.legacy;

/** The import from the old system is switched off or has no key (024 FR-001). */
public class LegacyImportDisabledException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Creates the exception. */
  public LegacyImportDisabledException() {
    super("IMPORT_DISABLED", null, false, false);
  }
}
