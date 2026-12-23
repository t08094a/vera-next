package de.vera.next.organisation;

/**
 * Whether trusted persons may take over mandates from the old system VERA (024 FR-001): switched on
 * by an administrator and only with a configured key.
 */
public interface LegacyImportSetting {

  /**
   * Whether the import is available now.
   *
   * @return {@code true} only if an administrator switched it on and the key is configured
   */
  boolean enabled();
}
