package de.vera.next.identity.internal;

import de.vera.next.identity.RecentReauthentication;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** Implementation of {@link RecentReauthentication} on {@link Reauthentication} (research R15). */
@Component
class SessionReauthentication implements RecentReauthentication {

  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param clock time source
   */
  SessionReauthentication(Clock clock) {
    this.clock = clock;
  }

  @Override
  public boolean bothFactorsWithin5Minutes(HttpServletRequest request) {
    return Reauthentication.valid(request, clock.instant());
  }
}
