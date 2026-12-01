package de.vera.next.audit;

import de.vera.next.shared.UserId;
import org.jspecify.annotations.Nullable;

/**
 * Who caused a change: a user, or the system for the automatic archiving (FR-033).
 *
 * @param userId the user, or null for the system
 */
public record ChangeActor(@Nullable UserId userId) {

  /** The system as actor. */
  private static final ChangeActor SYSTEM = new ChangeActor(null);

  /**
   * A change made by a user.
   *
   * @param userId the user
   * @return the actor
   */
  public static ChangeActor user(UserId userId) {
    return new ChangeActor(userId);
  }

  /**
   * A change made by the system without a user (automatic archiving).
   *
   * @return the system actor
   */
  public static ChangeActor system() {
    return SYSTEM;
  }

  /**
   * Tells whether the system caused the change.
   *
   * @return true for the system actor
   */
  public boolean isSystem() {
    return userId == null;
  }
}
