package de.vera.next.identity.internal.webauthn;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountPrincipal;
import de.vera.next.identity.internal.AccountRepository;
import org.jspecify.annotations.Nullable;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.stereotype.Component;

/**
 * WebAuthn user entities, read from the accounts (data-model.md: accounts.webAuthnUserHandle).
 *
 * <p>Every account gets its random handle when it is provisioned, so entities are never created
 * here. The returned entity is the {@link AccountPrincipal}, so the principal of a passkey login
 * carries the account ID (docs/adr/0004).
 */
@Component
public class AccountUserEntities implements PublicKeyCredentialUserEntityRepository {

  private final AccountRepository accounts;

  /**
   * Creates the repository.
   *
   * @param accounts the accounts
   */
  AccountUserEntities(AccountRepository accounts) {
    this.accounts = accounts;
  }

  /**
   * Finds the entity of a handle.
   *
   * @param id the WebAuthn user handle
   * @return the principal, or null
   */
  @Override
  public @Nullable PublicKeyCredentialUserEntity findById(Bytes id) {
    Account account = accounts.findByWebAuthnUserHandle(id.getBytes());
    return account == null ? null : AccountPrincipal.of(account);
  }

  /**
   * Finds the entity of a user name.
   *
   * @param username the user name
   * @return the principal, or null
   */
  @Override
  public @Nullable PublicKeyCredentialUserEntity findByUsername(String username) {
    Account account = accounts.findByUsername(username);
    return account == null ? null : AccountPrincipal.of(account);
  }

  /**
   * Accepts only entities of existing accounts; there is nothing to store.
   *
   * @param userEntity the entity
   */
  @Override
  public void save(PublicKeyCredentialUserEntity userEntity) {
    if (findById(userEntity.getId()) == null) {
      throw new IllegalStateException("WebAuthn user entities exist only for provisioned accounts");
    }
  }

  /**
   * Entities live as long as their accounts; nothing is deleted here.
   *
   * @param id the WebAuthn user handle
   */
  @Override
  public void delete(Bytes id) {
    // Accounts are never deleted by the application (research R9).
  }
}
