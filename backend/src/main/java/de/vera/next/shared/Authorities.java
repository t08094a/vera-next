package de.vera.next.shared;

/**
 * Names of the roles and of the login factors (FR-001, FR-010; 002 FR-023).
 *
 * <p>The factor names are those of Spring Security's multi-factor support, so that access rules can
 * require both factors (docs/adr/0004).
 */
public final class Authorities {

  /** Role name of a trusted person, without prefix. */
  public static final String TRUSTED_PERSON = "TRUSTED_PERSON";

  /** Granted authority of the role of a trusted person. */
  public static final String TRUSTED_PERSON_ROLE = "ROLE_" + TRUSTED_PERSON;

  /** Role name of an administrator, without prefix (002 FR-023). */
  public static final String ADMINISTRATOR = "ADMINISTRATOR";

  /** Granted authority of the role of an administrator. */
  public static final String ADMINISTRATOR_ROLE = "ROLE_" + ADMINISTRATOR;

  /** Granted authority of an accepted password (first factor). */
  public static final String PASSWORD_FACTOR = "FACTOR_PASSWORD";

  /**
   * Granted authority of an accepted passkey (second factor). A recovery code grants the same
   * factor, as it replaces the passkey (FR-001).
   */
  public static final String PASSKEY_FACTOR = "FACTOR_WEBAUTHN";

  /** Not instantiable; holds constants only. */
  private Authorities() {}
}
