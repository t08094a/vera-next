package de.vera.next.shared;

import java.util.regex.Pattern;

/**
 * A request conflicts with the current state, for example a stale version or an archived mandate.
 * The code is one of the conflict codes of contracts/openapi.yaml.
 */
public final class StateConflictException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Codes are upper case words joined by underscores, as in the contract. */
  private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*");

  /** The conflict code. */
  private final String code;

  /**
   * Creates the exception.
   *
   * @param code conflict code from the contract, for example {@code STALE_VERSION}
   * @throws IllegalArgumentException if the code does not have the format of the contract
   */
  public StateConflictException(String code) {
    super("State conflict: " + requireCode(code));
    this.code = code;
  }

  /**
   * Returns the conflict code.
   *
   * @return the code
   */
  public String code() {
    return code;
  }

  /**
   * Checks the format of a code.
   *
   * @param code the code
   * @return the same code
   */
  private static String requireCode(String code) {
    if (!CODE.matcher(code).matches()) {
      throw new IllegalArgumentException("Conflict code must be upper case: " + code);
    }
    return code;
  }
}
