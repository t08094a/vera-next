package de.vera.next.identity;

/**
 * Setup codes of the operator for the first administrator (002 FR-026, contracts/modules.md).
 *
 * <p>Used only by the maintenance tool; there is deliberately no HTTP endpoint. The value of a code
 * leaves only through the return value, which the tool prints on its own console.
 */
public interface SetupCodes {

  /**
   * Creates a setup code valid for 24 hours; earlier open setup codes become invalid. Recorded as
   * {@code SETUP_CODE_CREATED} with actor {@code OPERATOR}, never with its value.
   *
   * @return the code in blocks, for example {@code K7QM-4XHT-9WRP}
   * @throws IllegalStateException if an active administrator exists
   */
  String create();
}
