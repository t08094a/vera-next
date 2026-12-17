package de.vera.next.reference.internal;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the reference values (014 research R6 to R9, R11).
 *
 * @param genesisToken the personal API token of GENESIS-Online (VERA_GENESIS_TOKEN); empty means
 *     not configured; never logged
 * @param yieldsDownload whether VERA fetches yields from Destatis (VERA_REFERENCE_YIELDS_DOWNLOAD)
 * @param pricesDownload whether VERA fetches the LfL-Preistelegramm
 *     (VERA_REFERENCE_PRICES_DOWNLOAD); off until the LfL has agreed (R-21)
 * @param pageUrl the overview page of the price telegram; must be on {@code
 *     https://www.lfl.bayern.de/}
 * @param genesisUrl the origin of GENESIS-Online; must be {@code https://genesis.destatis.de}
 */
@ConfigurationProperties("vera.reference")
public record ReferenceProperties(
    String genesisToken,
    boolean yieldsDownload,
    boolean pricesDownload,
    URI pageUrl,
    URI genesisUrl) {

  /**
   * Fills empty values.
   *
   * @param genesisToken the token or {@code null}
   * @param yieldsDownload the switch for yields
   * @param pricesDownload the switch for prices
   * @param pageUrl the overview page
   * @param genesisUrl the origin of GENESIS-Online
   */
  public ReferenceProperties {
    genesisToken = genesisToken == null ? "" : genesisToken.strip();
  }

  /**
   * Whether yields can be fetched: switched on and a token is set.
   *
   * @return true if configured
   */
  public boolean yieldsConfigured() {
    return yieldsDownload && !genesisToken.isEmpty();
  }

  /**
   * Hides the token.
   *
   * @return a text without the token
   */
  @Override
  public String toString() {
    return "ReferenceProperties[yieldsDownload="
        + yieldsDownload
        + ", pricesDownload="
        + pricesDownload
        + ", pageUrl="
        + pageUrl
        + ", genesisUrl="
        + genesisUrl
        + ", genesisToken="
        + (genesisToken.isEmpty() ? "unset" : "set")
        + "]";
  }
}
