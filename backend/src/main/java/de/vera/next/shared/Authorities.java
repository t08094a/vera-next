package de.vera.next.shared;

/**
 * Names of the roles and of the login factors (FR-001, FR-010; 002 FR-023; 003 research R6).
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

  /** Role name of a person who may export mandate data, without prefix (005 FR-001). */
  public static final String EXPORT = "EXPORT";

  /** Granted authority of the role „Export“. */
  public static final String EXPORT_ROLE = "ROLE_" + EXPORT;

  /** Role name of a person who may create the direct debit file, without prefix (009 FR-001). */
  public static final String DIRECT_DEBIT = "DIRECT_DEBIT";

  /** Granted authority of the role „Lastschrift“. */
  public static final String DIRECT_DEBIT_ROLE = "ROLE_" + DIRECT_DEBIT;

  /** Role name of the managing director of the office, without prefix (046 FR-001). */
  public static final String OFFICE_MANAGER = "OFFICE_MANAGER";

  /** Granted authority of the role „Geschäftsführer“. */
  public static final String OFFICE_MANAGER_ROLE = "ROLE_" + OFFICE_MANAGER;

  /** Role name of a clerk of the office, without prefix (046 FR-001). */
  public static final String OFFICE_CLERK = "OFFICE_CLERK";

  /** Granted authority of the role „Schreibkraft“. */
  public static final String OFFICE_CLERK_ROLE = "ROLE_" + OFFICE_CLERK;

  /** Granted authority of an accepted password (first factor). */
  public static final String PASSWORD_FACTOR = "FACTOR_PASSWORD";

  /**
   * Granted authority of an accepted passkey (second factor). A recovery code grants the same
   * factor, as it replaces the passkey (FR-001).
   */
  public static final String PASSKEY_FACTOR = "FACTOR_WEBAUTHN";

  /**
   * Granted authority of a redeemed reset code after the new password (003 research R6). It is no
   * login factor: it only allows the steps of the reset, never mandates or administration, and no
   * check for {@link #PASSWORD_FACTOR} is met by it.
   */
  public static final String RESET_CODE_FACTOR = "FACTOR_RESET_CODE";

  /** Not instantiable; holds constants only. */
  private Authorities() {}
}
