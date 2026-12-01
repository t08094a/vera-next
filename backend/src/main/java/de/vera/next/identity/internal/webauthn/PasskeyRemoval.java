package de.vera.next.identity.internal.webauthn;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.stereotype.Component;

/**
 * Removal of an own passkey (FR-050; contracts/openapi.yaml: removePasskey).
 *
 * <p>Only passkeys of the logged in account are found; a foreign or unknown ID gives the same
 * answer. The last passkey stays, so the account keeps its second factor. The removal is recorded
 * first; if that fails, nothing is removed (FR-037). The caller checks the renewed login.
 * Assumption: two removals of the same account at the same moment are not expected; the check of
 * the last passkey is not serialised across them.
 */
@Component
public class PasskeyRemoval {

  /** Outcome of a removal. */
  public enum Result {
    /** The passkey was removed. */
    REMOVED,
    /** No own passkey with this ID. */
    NOT_FOUND,
    /** The passkey is the last one of the account. */
    LAST_PASSKEY
  }

  private final PasskeyStore passkeys;
  private final SecurityEvents events;

  /**
   * Creates the component.
   *
   * @param passkeys the passkey store
   * @param events security events
   */
  PasskeyRemoval(PasskeyStore passkeys, SecurityEvents events) {
    this.passkeys = passkeys;
    this.events = events;
  }

  /**
   * Removes an own passkey.
   *
   * @param user the account
   * @param userHandle the WebAuthn user handle of the account
   * @param credentialId the credential ID from the path, Base64url
   * @param request the request
   * @return the outcome
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the removal cannot be recorded
   */
  public Result remove(
      UserId user, byte[] userHandle, String credentialId, HttpServletRequest request) {
    List<CredentialRecord> own = passkeys.findByUserId(new Bytes(userHandle));
    CredentialRecord target =
        own.stream()
            .filter(record -> record.getCredentialId().toBase64UrlString().equals(credentialId))
            .filter(record -> Arrays.equals(record.getUserEntityUserId().getBytes(), userHandle))
            .findFirst()
            .orElse(null);
    if (target == null) {
      return Result.NOT_FOUND;
    }
    if (own.size() <= 1) {
      return Result.LAST_PASSKEY;
    }
    events.require(SecurityEventType.PASSKEY_REMOVED, user, SecurityFactor.PASSKEY, request);
    passkeys.delete(target.getCredentialId());
    return Result.REMOVED;
  }
}
