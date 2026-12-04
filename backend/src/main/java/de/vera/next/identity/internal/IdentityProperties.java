package de.vera.next.identity.internal;

import java.net.URI;
import java.util.Base64;
import org.jspecify.annotations.Nullable;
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
 * @param invitationKey secret key for the HMAC of invitation and setup codes, Base64, at least 256
 *     bits ({@code VERA_INVITATION_KEY}, 002 research R5); kept apart from the database so that
 *     stored codes cannot be guessed offline. {@link #toString()} leaves it out.
 */
@ConfigurationProperties("vera.identity")
public record IdentityProperties(
    URI publicOrigin,
    @DefaultValue("true") boolean cookieHostPrefix,
    @DefaultValue("https://api.pwnedpasswords.com") URI pwnedBaseUrl,
    @DefaultValue("") String invitationKey) {

  /** Minimum length of the key for invitation codes: 256 bits. */
  private static final int MIN_INVITATION_KEY_BYTES = 32;

  /**
   * Checks the origin and the key for invitation codes.
   *
   * @param publicOrigin own origin of the instance
   * @param cookieHostPrefix whether cookies carry the {@code __Host-} prefix
   * @param pwnedBaseUrl address of the check for compromised passwords
   * @param invitationKey key for invitation codes in Base64
   * @throws IllegalArgumentException if the origin is missing or the key is missing, not Base64 or
   *     shorter than 256 bits; the message never contains the key
   */
  public IdentityProperties {
    if (publicOrigin == null || publicOrigin.getHost() == null) {
      throw new IllegalArgumentException(
          "vera.identity.public-origin (VERA_PUBLIC_ORIGIN) must be set");
    }
    if (decodeKey(invitationKey).length < MIN_INVITATION_KEY_BYTES) {
      throw new IllegalArgumentException(
          "vera.identity.invitation-key (VERA_INVITATION_KEY) must be at least 256 bits in Base64");
    }
  }

  /**
   * Returns the decoded key for invitation codes.
   *
   * @return a fresh copy of the key bytes
   */
  public byte[] invitationKeyBytes() {
    return decodeKey(invitationKey);
  }

  /**
   * Describes the settings without the key.
   *
   * @return a description for logs
   */
  @Override
  public String toString() {
    return "IdentityProperties[publicOrigin="
        + publicOrigin
        + ", cookieHostPrefix="
        + cookieHostPrefix
        + ", pwnedBaseUrl="
        + pwnedBaseUrl
        + "]";
  }

  /**
   * Decodes the key; an absent or malformed value yields no bytes.
   *
   * @param key the key in Base64
   * @return the bytes, empty if absent or not Base64
   */
  private static byte[] decodeKey(@Nullable String key) {
    if (key == null || key.isBlank()) {
      return new byte[0];
    }
    try {
      return Base64.getDecoder().decode(key.strip());
    } catch (IllegalArgumentException malformed) {
      return new byte[0];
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
