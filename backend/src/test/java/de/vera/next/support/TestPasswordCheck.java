package de.vera.next.support;

import de.vera.next.identity.internal.CompromisedPasswordCheck;
import de.vera.next.identity.internal.PasswordCheckUnavailableException;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Check for compromised passwords in tests: a fixed list instead of the network service, which
 * tests must not reach (constitution VII). Can simulate an unreachable service.
 */
@Component
@Profile("test")
public final class TestPasswordCheck implements CompromisedPasswordCheck {

  /** A password every test may use as "known to be compromised". */
  public static final String COMPROMISED = "passwort1234567890";

  private static final Set<String> LIST = Set.of(COMPROMISED, "123456789012345");

  private volatile boolean available = true;

  /**
   * Switches the simulated service on or off.
   *
   * @param available false lets every check fail as unreachable
   */
  public void setAvailable(boolean available) {
    this.available = available;
  }

  /**
   * Looks the password up in the fixed list.
   *
   * @param password the password
   * @return true if listed
   * @throws PasswordCheckUnavailableException if switched off
   */
  @Override
  public boolean isCompromised(String password) {
    if (!available) {
      throw new PasswordCheckUnavailableException("simulated outage", null);
    }
    return LIST.contains(password);
  }
}
