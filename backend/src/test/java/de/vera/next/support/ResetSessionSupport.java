package de.vera.next.support;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountPrincipal;
import de.vera.next.identity.internal.ResetSession;
import de.vera.next.shared.Authorities;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

/**
 * Puts a browser into the steps of a reset of the own access by writing its session directly (003
 * research R6), as the redemption of a reset code and the new password would leave it.
 *
 * <p>Used by tests of access rules and session limits that need the steps {@code RESET_PASSWORD}
 * and {@code RESET_PASSKEY} without running the whole reset.
 */
public final class ResetSessionSupport {

  /** Not instantiable; static access only. */
  private ResetSessionSupport() {}

  /**
   * Starts a session in step {@code RESET_PASSWORD}: reset code accepted, new password missing.
   *
   * @param sessions the session store
   * @param browser the browser that gets the session
   * @param codeId ID of the redeemed reset code
   * @param accountId ID of the account
   * @param deadline end of the reset
   */
  public static void resetPassword(
      MongoIndexedSessionRepository sessions,
      LoginBrowser browser,
      UUID codeId,
      UUID accountId,
      Instant deadline) {
    MockHttpSession attributes = new MockHttpSession();
    ResetSession.start(attributes, codeId, accountId, deadline);
    use(sessions, browser, attributes);
  }

  /**
   * Starts a session in step {@code RESET_PASSKEY}: new password set, only the factor of the reset
   * code. The account must wait for the reset with a running {@code reset}.
   *
   * @param sessions the session store
   * @param browser the browser that gets the session
   * @param account the account waiting for the reset
   * @param codeId ID of the redeemed reset code
   * @param deadline end of the reset
   * @param now the time of the factor
   */
  public static void resetPasskey(
      MongoIndexedSessionRepository sessions,
      LoginBrowser browser,
      Account account,
      UUID codeId,
      Instant deadline,
      Instant now) {
    MockHttpSession attributes = new MockHttpSession();
    ResetSession.start(attributes, codeId, account.id().value(), deadline);
    attributes.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                AccountPrincipal.of(account),
                null,
                List.of(
                    FactorGrantedAuthority.withAuthority(Authorities.RESET_CODE_FACTOR)
                        .issuedAt(now)
                        .build()))));
    use(sessions, browser, attributes);
  }

  /**
   * Stores a new session with the given attributes and hands its cookie to the browser.
   *
   * @param sessions the session store
   * @param browser the browser
   * @param attributes the attributes
   */
  private static void use(
      MongoIndexedSessionRepository sessions, LoginBrowser browser, MockHttpSession attributes) {
    MongoSession session = sessions.createSession();
    for (String name : Collections.list(attributes.getAttributeNames())) {
      session.setAttribute(name, attributes.getAttribute(name));
    }
    sessions.save(session);
    browser.useSessionCookie(new Cookie(LoginBrowser.SESSION_COOKIE, session.getId()));
  }
}
