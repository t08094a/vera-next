package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.ResponseEntity;

/**
 * The steps of a running reset that use the endpoints of the account creation: recovery codes and
 * their acknowledgement (003 research R6). Implemented in {@code identity.internal.reset}.
 */
public interface ResetCompletion {

  /**
   * Issues the new recovery codes of a running reset; the old ones stay until the completion.
   *
   * @param account the account waiting for its reset
   * @return the codes, or empty without a new passkey or running reset
   */
  Optional<List<String>> issueRecoveryCodes(Account account);

  /**
   * Completes a running reset when the new recovery codes are acknowledged.
   *
   * @param account the account waiting for its reset
   * @param request the request
   * @param response the response
   * @return the AuthState, or {@code 410 RESET_EXPIRED}
   */
  ResponseEntity<Map<String, Object>> complete(
      Account account, HttpServletRequest request, HttpServletResponse response);
}
