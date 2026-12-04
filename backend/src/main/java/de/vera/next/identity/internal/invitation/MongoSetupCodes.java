package de.vera.next.identity.internal.invitation;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.SetupCodes;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.SecurityEvents;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Setup codes in the collection of codes with kind {@code SETUP} (002 FR-026, research R3;
 * data-model.md: invitations.kind, invitations.expiresAt).
 */
@Component
class MongoSetupCodes implements SetupCodes {

  /** Validity of a setup code (FR-026). */
  static final Duration VALIDITY = Duration.ofHours(24);

  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final RoleChanges roles;
  private final SecurityEvents events;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param invitations storage of the codes
   * @param codes generation and hash of codes
   * @param roles count of administrators
   * @param events security events
   * @param clock time source
   */
  MongoSetupCodes(
      InvitationRepository invitations,
      InvitationCodes codes,
      RoleChanges roles,
      SecurityEvents events,
      Clock clock) {
    this.invitations = invitations;
    this.codes = codes;
    this.roles = roles;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Creates a setup code if no administrator exists.
   *
   * @return the code in blocks
   */
  @Override
  public String create() {
    Instant now = clock.instant();
    String code = codes.generate();
    Invitation invitation =
        Invitation.open(
            UUID.randomUUID(), InvitationKind.SETUP, null, null, now, now.plus(VALIDITY));
    // Check and event in the transaction of the code: no code while an administrator exists, and
    // an event only for a stored code (FR-021, FR-026; review of PR #3).
    invitations.replaceSetupCode(
        invitation,
        codes.hash(InvitationCodes.withoutSeparators(code)),
        () -> {
          roles.lockAdministrators();
          if (roles.activeAdministrators() > 0) {
            throw new IllegalStateException("An administrator exists; no setup code is given");
          }
          events.requireInTransaction(
              SecurityEventType.SETUP_CODE_CREATED,
              null,
              List.of(invitation.id().toString()),
              Map.of(SecurityEvent.DETAIL_ACTOR, "OPERATOR"),
              null,
              null);
        });
    return code;
  }
}
