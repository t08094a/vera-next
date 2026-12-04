package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.identity.internal.IdentityProperties;
import java.net.URI;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Key for invitation codes in the settings of the login (002 tasks.md T002, research R5, plan
 * T-A7).
 *
 * <p>Without a key of at least 256 bits the settings cannot be created, so the application does not
 * start in any profile; the message never contains the key.
 */
class InvitationKeyStartupTest {

  private static final URI ORIGIN = URI.create("https://vera.example.org");

  /** A Base64 key of 32 bytes is accepted and decoded. */
  @Test
  @DisplayName("Schlüssel mit 256 Bit wird angenommen")
  void acceptsKeyOf256Bits() {
    byte[] key = new byte[32];
    key[0] = 7;

    IdentityProperties properties = properties(Base64.getEncoder().encodeToString(key));

    assertThat(properties.invitationKeyBytes()).containsExactly(key);
  }

  /** A missing key stops the start. */
  @Test
  @DisplayName("ohne Schlüssel kein Start")
  void refusesMissingKey() {
    assertThatThrownBy(() -> properties(""))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("VERA_INVITATION_KEY");
  }

  /** A key shorter than 256 bits stops the start without revealing it. */
  @Test
  @DisplayName("zu kurzer Schlüssel kein Start, ohne ihn zu nennen")
  void refusesShortKey() {
    String shortKey = Base64.getEncoder().encodeToString(new byte[16]);

    assertThatThrownBy(() -> properties(shortKey))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("256")
        .hasMessageNotContaining(shortKey);
  }

  /** A value that is not Base64 stops the start without revealing it. */
  @Test
  @DisplayName("kein Base64 kein Start, ohne ihn zu nennen")
  void refusesInvalidEncoding() {
    assertThatThrownBy(() -> properties("kein-base64-%%%"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageNotContaining("kein-base64");
  }

  /**
   * Creates the settings with the given key.
   *
   * @param key the configured key
   * @return the settings
   */
  private static IdentityProperties properties(String key) {
    return new IdentityProperties(ORIGIN, true, URI.create("https://api.pwnedpasswords.com"), key);
  }
}
