package de.vera.next.banking.internal.download;

import java.net.URI;
import java.util.Locale;

/** Compares addresses by origin: scheme, host and port, without user information. */
final class Origins {

  /** Utility class. */
  private Origins() {}

  /**
   * Tells whether an address has exactly the allowed origin.
   *
   * @param address the address
   * @param origin the allowed origin
   * @return true if scheme, host and port are equal and the address has no user information
   */
  static boolean sameOrigin(URI address, URI origin) {
    return address.isAbsolute()
        && address.getRawUserInfo() == null
        && address.getHost() != null
        && lower(address.getScheme()).equals(lower(origin.getScheme()))
        && lower(address.getHost()).equals(lower(origin.getHost()))
        && port(address) == port(origin);
  }

  /**
   * Returns the port, with the default of the scheme.
   *
   * @param address the address
   * @return the port
   */
  private static int port(URI address) {
    if (address.getPort() != -1) {
      return address.getPort();
    }
    return "https".equalsIgnoreCase(address.getScheme()) ? 443 : 80;
  }

  /**
   * Lower case without locale effects.
   *
   * @param text the text or null
   * @return the lower-case text, empty for null
   */
  private static String lower(@org.jspecify.annotations.Nullable String text) {
    return text == null ? "" : text.toLowerCase(Locale.ROOT);
  }
}
