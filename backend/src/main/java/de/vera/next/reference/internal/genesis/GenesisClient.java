package de.vera.next.reference.internal.genesis;

import de.vera.next.reference.internal.BoundedHttp;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * Fetches table 41241-0001 from GENESIS-Online (014 research R6). The personal token goes in the
 * header {@code username}, never in the address, and is never logged.
 */
public final class GenesisClient {

  /** Largest answer. */
  static final int MAX_BYTES = 2 * 1024 * 1024;

  /** Longest time for the request. */
  static final Duration TIMEOUT = Duration.ofSeconds(60);

  /** Path of the method „tablefile“. */
  static final String PATH = "/genesisWS/rest/2020/data/tablefile";

  private final BoundedHttp http;

  private final URI address;

  private final String token;

  /**
   * A client.
   *
   * @param origin the origin of GENESIS
   * @param token the personal token
   */
  public GenesisClient(URI origin, String token) {
    this.http = new BoundedHttp(origin);
    this.address = origin.resolve(PATH);
    this.token = token;
  }

  /**
   * Fetches the table from two years before the current one on.
   *
   * @param currentYear the current year
   * @return the answer, CSV or ZIP
   */
  public byte[] fetch(int currentYear) {
    String form =
        "name="
            + URLEncoder.encode(GenesisYields.TABLE, StandardCharsets.UTF_8)
            + "&area=all&startyear="
            + (currentYear - 2)
            + "&format=ffcsv&language=de&compress=false";
    return http.post(address, Map.of("username", token, "password", ""), form, MAX_BYTES, TIMEOUT);
  }

  @Override
  public String toString() {
    return "GenesisClient[" + address + "]";
  }
}
