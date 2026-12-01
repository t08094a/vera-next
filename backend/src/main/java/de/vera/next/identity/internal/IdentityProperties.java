package de.vera.next.identity.internal;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the login (quickstart.md, research R2, R4, R6).
 *
 * @param publicOrigin own origin of the instance, for example {@code https://vera.example.org};
 *     passkeys are bound to its host name ({@code VERA_PUBLIC_ORIGIN})
 * @param cookieHostPrefix whether cookies carry the {@code __Host-} prefix; only local development
 *     over HTTP switches it off
 * @param pwnedBaseUrl address of the check for compromised passwords
 */
@ConfigurationProperties("vera.identity")
public record IdentityProperties(
    URI publicOrigin,
    @DefaultValue("true") boolean cookieHostPrefix,
    @DefaultValue("https://api.pwnedpasswords.com") URI pwnedBaseUrl) {

  /**
   * Checks the origin.
   *
   * @param publicOrigin own origin of the instance
   * @param cookieHostPrefix whether cookies carry the {@code __Host-} prefix
   * @param pwnedBaseUrl address of the check for compromised passwords
   */
  public IdentityProperties {
    if (publicOrigin == null || publicOrigin.getHost() == null) {
      throw new IllegalArgumentException(
          "vera.identity.public-origin (VERA_PUBLIC_ORIGIN) must be set");
    }
  }

  /**
   * Returns the name of a cookie with or without {@code __Host-} prefix.
   *
   * @param name the base name
   * @return the cookie name
   */
  public String cookie(String name) {
    return cookieHostPrefix ? "__Host-" + name : name;
  }

  /**
   * Returns the relying party ID of the passkeys: the host name of the origin.
   *
   * @return the host name
   */
  public String relyingPartyId() {
    return publicOrigin.getHost();
  }

  /**
   * Returns the origin as browsers send it, without trailing slash.
   *
   * @return the origin
   */
  public String origin() {
    String text = publicOrigin.toString();
    return text.endsWith("/") ? text.substring(0, text.length() - 1) : text;
  }
}
