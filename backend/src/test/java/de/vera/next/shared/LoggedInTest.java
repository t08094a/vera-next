package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

/** Unit tests of the check of role and factors in the services (constitution V). */
class LoggedInTest {

  private static final UserId ID = UserId.random();
  private static final Set<String> ROLES =
      Set.of(Authorities.OFFICE_MANAGER_ROLE, Authorities.OFFICE_CLERK_ROLE);

  /** Ends the login. */
  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  /** One of the roles and both factors are enough. */
  @Test
  @DisplayName("eine der Rollen und beide Faktoren reichen")
  void acceptsRoleAndFactors() {
    login(
        ID, Authorities.OFFICE_CLERK_ROLE, Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);

    LoggedIn account = LoggedIn.withOneOf(ROLES);

    assertThat(account.id()).isEqualTo(ID);
    assertThat(account.authorities()).contains(Authorities.OFFICE_CLERK_ROLE);
  }

  /** Without login, role or one of the factors nobody passes. */
  @Test
  @DisplayName("ohne Anmeldung, Rolle oder einen Faktor abgewiesen")
  void refusesOthers() {
    refused();
    login(ID, Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);
    refused();
    login(ID, Authorities.OFFICE_CLERK_ROLE, Authorities.PASSWORD_FACTOR);
    refused();
    login(ID, Authorities.OFFICE_CLERK_ROLE, Authorities.PASSKEY_FACTOR);
    refused();
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                "somebody", null, AuthorityUtils.createAuthorityList(ROLES)));
    refused();
  }

  /** Expects a refusal of the current login. */
  private static void refused() {
    assertThatThrownBy(() -> LoggedIn.withOneOf(ROLES)).isInstanceOf(AccessDeniedException.class);
  }

  /**
   * Logs an account in.
   *
   * @param id the account
   * @param authorities the granted authorities
   */
  private static void login(UserId id, String... authorities) {
    AuthenticatedUser user = () -> id;
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(authorities)));
  }
}
