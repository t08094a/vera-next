package de.vera.next.identity.localdev;

import de.vera.next.identity.internal.CompromisedPasswordCheck;
import java.util.Locale;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Small list of compromised passwords for local development, without network access (research R4).
 * Never part of the production artifact (FR-059).
 */
@Component
@Profile("local")
class LocalPasswordBlocklist implements CompromisedPasswordCheck {

  /** Well-known weak passwords of at least 15 characters. */
  private static final Set<String> LIST =
      Set.of(
          "123456789012345",
          "passwortpasswort",
          "passwordpassword",
          "qwertzuiopasdfgh",
          "qwertyuiopasdfgh",
          "aaaaaaaaaaaaaaa",
          "1234567890123456");

  /**
   * Looks the password up in the list.
   *
   * @param password the password
   * @return true if listed
   */
  @Override
  public boolean isCompromised(String password) {
    return LIST.contains(password.toLowerCase(Locale.ROOT));
  }
}
