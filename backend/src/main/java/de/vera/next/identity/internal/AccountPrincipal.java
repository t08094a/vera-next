package de.vera.next.identity.internal;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.UserId;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.AuthenticatedPrincipal;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;

/**
 * Principal of a logged-in trusted person, for both login steps (docs/adr/0004).
 *
 * <p>The same object is the WebAuthn user entity of the account, so that after the passkey step
 * Spring Security keeps a principal that the business modules can read as {@link
 * AuthenticatedUser}. It holds no personal data beyond the user name and is stored as JSON in the
 * session; its type is allowed in the session's type validator.
 */
public final class AccountPrincipal
    implements PublicKeyCredentialUserEntity, AuthenticatedUser, AuthenticatedPrincipal {

  private static final long serialVersionUID = 1L;

  /** Account ID as text, so that the session holds only allowed types. */
  private final String userId;

  /** The user name. */
  private final String name;

  /** The random WebAuthn user handle. */
  private final Bytes id;

  /**
   * Creates the principal.
   *
   * @param userId the account ID as text
   * @param name the user name
   * @param id the WebAuthn user handle
   */
  @JsonCreator
  public AccountPrincipal(
      @JsonProperty("userId") String userId,
      @JsonProperty("name") String name,
      @JsonProperty("id") Bytes id) {
    this.userId = userId;
    this.name = name;
    this.id = id;
  }

  /**
   * Creates the principal of an account.
   *
   * @param account the account
   * @return the principal
   */
  public static AccountPrincipal of(Account account) {
    return new AccountPrincipal(
        account.id().toString(), account.username(), new Bytes(account.webAuthnUserHandle()));
  }

  /**
   * Returns the account ID.
   *
   * @return the user ID
   */
  @Override
  public UserId id() {
    return UserId.parse(userId);
  }

  /**
   * Returns the user name.
   *
   * @return the user name
   */
  @Override
  public String getName() {
    return name;
  }

  /**
   * Returns the WebAuthn user handle.
   *
   * @return the handle
   */
  @Override
  public Bytes getId() {
    return id;
  }

  /**
   * Returns the user name as display name; there is no other name.
   *
   * @return the user name
   */
  @Override
  public String getDisplayName() {
    return name;
  }

  /**
   * Compares the account ID.
   *
   * @param other the other object
   * @return true for the same account
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof AccountPrincipal principal && userId.equals(principal.userId);
  }

  /**
   * Hashes the account ID.
   *
   * @return the hash code
   */
  @Override
  public int hashCode() {
    return userId.hashCode();
  }

  /**
   * Returns the account ID only.
   *
   * @return a description for logs
   */
  @Override
  public String toString() {
    return "AccountPrincipal[userId=" + userId + "]";
  }
}
