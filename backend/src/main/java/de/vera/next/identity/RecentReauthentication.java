package de.vera.next.identity;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Tells other modules whether the current session completed a reauthentication with both factors
 * within the last 5 minutes (spec 004 FR-005a, FR-011a, FR-016; research R15; as 003).
 */
public interface RecentReauthentication {

  /**
   * Tells whether both factors were confirmed again within the last 5 minutes.
   *
   * @param request the current request
   * @return whether the reauthentication is recent
   */
  boolean bothFactorsWithin5Minutes(HttpServletRequest request);
}
