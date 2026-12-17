package de.vera.next.shared;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A request conflicts with the current state, for example a stale version or an archived mandate.
 * The code is one of the conflict codes of contracts/openapi.yaml. Some conflicts name the mandate
 * they refer to, for example {@code ALREADY_CREATED}; the ID is a random public ID (FR-014).
 */
public final class StateConflictException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Codes are upper case words joined by underscores, as in the contract. The possessive {@code *+}
   * keeps long input from overflowing the stack.
   */
  private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9]*(_[A-Z0-9]+)*+");

  /** The conflict code. */
  private final String code;

  /** Public ID of the mandate the conflict refers to, if any. */
  private final @Nullable String mandateId;

  /**
   * Creates the exception.
   *
   * @param code conflict code from the contract, for example {@code STALE_VERSION}
   * @throws IllegalArgumentException if the code does not have the format of the contract
   */
  public StateConflictException(String code) {
    this(code, null);
  }

  /**
   * Creates the exception for a conflict with a named mandate.
   *
   * @param code conflict code from the contract, for example {@code ALREADY_CREATED}
   * @param mandateId public ID of the mandate, or null
   * @throws IllegalArgumentException if the code does not have the format of the contract
   */
  public StateConflictException(String code, @Nullable String mandateId) {
    super("State conflict: " + requireCode(code));
    this.code = code;
    this.mandateId = mandateId;
  }

  /**
   * Returns the public ID of the mandate the conflict refers to.
   *
   * @return the ID, or null
   */
  public @Nullable String mandateId() {
    return mandateId;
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
