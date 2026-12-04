package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

/**
 * Completion of an account creation when its recovery codes are acknowledged (002 research R4).
 * Implemented by the package {@code registration}, so the login flow does not depend on it.
 */
public interface RegistrationCompletion {

  /**
   * Completes the account creation of the provisional record.
   *
   * @param account the provisional record in status {@code REGISTERING}
   * @param passwordStep the authentication of the session
   * @param request the request
   * @param response the response
   * @return the AuthState, or {@code 410 REGISTRATION_EXPIRED}
   */
  ResponseEntity<Map<String, Object>> complete(
      Account account,
      Authentication passwordStep,
      HttpServletRequest request,
      HttpServletResponse response);
}
