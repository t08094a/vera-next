package de.vera.next.identity.internal.invitation;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A stored code without its value (002 and 003 data-model.md: invitations).
 *
 * @param id ID of the code ({@code invitations._id}), used in events instead of the value
 * @param kind invitation, setup or reset code ({@code invitations.kind})
 * @param note note of the administrator, until the decision ({@code invitations.note})
 * @param status the status ({@code invitations.status})
 * @param createdBy the administrator, or null for the operator ({@code invitations.createdBy})
 * @param createdAt time of creation ({@code invitations.createdAt})
 * @param expiresAt end of validity ({@code invitations.expiresAt})
 * @param accountId account created with the code, or for a reset code the account it is bound to
 *     from its creation ({@code invitations.accountId})
 * @param replacedAt time a reset code was replaced by a newer one ({@code invitations.replacedAt})
 */
public record Invitation(
    UUID id,
    InvitationKind kind,
    @Nullable String note,
    InvitationStatus status,
    @Nullable UserId createdBy,
    Instant createdAt,
    Instant expiresAt,
    @Nullable UserId accountId,
    @Nullable Instant replacedAt) {

  /**
   * Creates a new open code.
   *
   * @param id the ID
   * @param kind the kind
   * @param note the note, or null for setup codes
   * @param createdBy the administrator, or null for the operator
   * @param createdAt time of creation
   * @param expiresAt end of validity
   * @return the code
   */
  public static Invitation open(
      UUID id,
      InvitationKind kind,
      @Nullable String note,
      @Nullable UserId createdBy,
      Instant createdAt,
      Instant expiresAt) {
    return new Invitation(
        id, kind, note, InvitationStatus.OPEN, createdBy, createdAt, expiresAt, null, null);
  }

  /**
   * Creates a new open reset code bound to an account (003 FR-010).
   *
   * @param id the ID
   * @param accountId the account it resets
   * @param createdBy the administrator, or null for the operator
   * @param createdAt time of creation
   * @param expiresAt end of validity
   * @return the code
   */
  public static Invitation openReset(
      UUID id, UserId accountId, @Nullable UserId createdBy, Instant createdAt, Instant expiresAt) {
    return new Invitation(
        id,
        InvitationKind.RESET,
        null,
        InvitationStatus.OPEN,
        createdBy,
        createdAt,
        expiresAt,
        accountId,
        null);
  }

  /**
   * Tells whether the code can still be used.
   *
   * @param now the current time
   * @return true if open and not expired
   */
  public boolean validAt(Instant now) {
    return status == InvitationStatus.OPEN && now.isBefore(expiresAt);
  }
}
