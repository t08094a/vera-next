package de.vera.next.identity.internal.invitation;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A stored code without its value (002 data-model.md: invitations).
 *
 * @param id ID of the code ({@code invitations._id}), used in events instead of the value
 * @param kind invitation or setup code ({@code invitations.kind})
 * @param note note of the administrator, until the decision ({@code invitations.note})
 * @param status the status ({@code invitations.status})
 * @param createdBy the administrator, or null for the operator ({@code invitations.createdBy})
 * @param createdAt time of creation ({@code invitations.createdAt})
 * @param expiresAt end of validity ({@code invitations.expiresAt})
 * @param accountId account created with the code ({@code invitations.accountId})
 */
public record Invitation(
    UUID id,
    InvitationKind kind,
    @Nullable String note,
    InvitationStatus status,
    @Nullable UserId createdBy,
    Instant createdAt,
    Instant expiresAt,
    @Nullable UserId accountId) {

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
        id, kind, note, InvitationStatus.OPEN, createdBy, createdAt, expiresAt, null);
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
