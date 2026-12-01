package de.vera.next.shared;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of a user account; also the responsible trusted person of a mandate ({@code
 * accounts._id} = {@code mandates.ownerId}, data-model.md).
 *
 * @param value the UUID of the account
 */
public record UserId(UUID value) {

  /**
   * Checks the value.
   *
   * @param value the UUID of the account
   */
  public UserId {
    Objects.requireNonNull(value, "value");
  }

  /**
   * Wraps an existing UUID.
   *
   * @param value the UUID
   * @return the user ID
   */
  public static UserId of(UUID value) {
    return new UserId(value);
  }

  /**
   * Creates a new random user ID.
   *
   * @return the user ID
   */
  public static UserId random() {
    return new UserId(UUID.randomUUID());
  }

  /**
   * Reads a user ID from its text form.
   *
   * @param text the UUID as text
   * @return the user ID
   * @throws IllegalArgumentException if the text is not a UUID
   */
  public static UserId parse(String text) {
    return new UserId(UUID.fromString(text));
  }

  /**
   * Returns the UUID as text.
   *
   * @return the text form
   */
  @Override
  public String toString() {
    return value.toString();
  }
}
