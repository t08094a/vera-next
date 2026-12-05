package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Known devices of an account (FR-062, research R6, data-model.md: known_devices).
 *
 * <p>After a complete login the browser keeps a cookie with 256 random bits; the server stores only
 * its SHA-256 hash. The cookie grants no access at all; it only gives the device its own path for
 * waiting times. One browser may be known for several accounts with the same cookie. At most 10
 * devices per account, the oldest drops out; a device expires 180 days after its last successful
 * login.
 */
@Component
class KnownDevices {

  /** Collection of the devices. */
  static final String COLLECTION = "known_devices";

  /** Base name of the cookie. */
  static final String COOKIE = "VERA_DEVICE";

  /** Validity after the last successful login. */
  private static final Duration VALIDITY = Duration.ofDays(180);

  /** Maximum number of devices per account. */
  private static final int MAX_DEVICES = 10;

  /** 32 bytes are 256 bits. */
  private static final int TOKEN_BYTES = 32;

  /** 16 bytes are 128 bits. */
  private static final int REF_BYTES = 16;

  private final MongoTemplate mongo;
  private final Clock clock;
  private final String cookieName;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param clock time source
   * @param properties the cookie settings
   */
  KnownDevices(MongoTemplate mongo, Clock clock, IdentityProperties properties) {
    this.mongo = mongo;
    this.clock = clock;
    this.cookieName = properties.cookie(COOKIE);
  }

  /**
   * Determines the path of waiting times of a request.
   *
   * @param user the account, or null if the user name is unknown
   * @param request the request with the device cookie, if any
   * @return the device reference, or {@link LoginThrottle#UNKNOWN_DEVICE}
   */
  String pathFor(@Nullable UserId user, HttpServletRequest request) {
    Document device = find(user, request);
    return device == null ? LoginThrottle.UNKNOWN_DEVICE : device.getString("_id");
  }

  /**
   * Remembers the device after a complete login and refreshes or sets its cookie.
   *
   * @param user the account
   * @param request the request
   * @param response the response, receives the cookie
   * @return the reference of the device
   */
  String remember(UserId user, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    Document known = find(user, request);
    if (known != null) {
      mongo.updateFirst(
          Query.query(where("_id").is(known.getString("_id"))),
          new Update()
              .set("lastSuccessAt", Date.from(now))
              .set("expireAt", Date.from(now.plus(VALIDITY))),
          COLLECTION);
      setCookie(response, cookieValue(request));
      return known.getString("_id");
    }
    String token = cookieValue(request);
    if (token == null) {
      token = randomText(TOKEN_BYTES);
    }
    // Upsert on the unique pair: a record that has expired but is not yet removed by the TTL
    // index, or one written by a parallel login with the same cookie, is taken over.
    Document stored =
        mongo.findAndModify(
            Query.query(
                where("tokenHash").is(new Binary(sha256(token))).and("userId").is(user.value())),
            new Update()
                .setOnInsert("_id", randomText(REF_BYTES))
                .set("createdAt", Date.from(now))
                .set("lastSuccessAt", Date.from(now))
                .set("expireAt", Date.from(now.plus(VALIDITY))),
            FindAndModifyOptions.options().upsert(true).returnNew(true),
            Document.class,
            COLLECTION);
    if (stored == null) {
      throw new IllegalStateException("Upsert of a known device returned nothing");
    }
    String ref = stored.getString("_id");
    dropOldest(user);
    setCookie(response, token);
    return ref;
  }

  /**
   * Forgets one known device, for example when its session is ended (FR-062).
   *
   * @param ref the reference of the device
   */
  void forget(String ref) {
    mongo.remove(Query.query(where("_id").is(ref)), COLLECTION);
  }

  /**
   * Forgets every known device of one account, when it is locked or reset (003 FR-006, FR-011).
   *
   * @param user the account
   */
  void forgetAllOf(UserId user) {
    mongo.remove(Query.query(where("userId").is(user.value())), COLLECTION);
  }

  /** Forgets every known device of every account, when the operator ends all sessions. */
  void forgetAll() {
    mongo.remove(new Query(), COLLECTION);
  }

  /**
   * Forgets every known device of an account except the one of the request, after a password change
   * (FR-062).
   *
   * @param user the account
   * @param request the request of the own device
   */
  void forgetOthers(UserId user, HttpServletRequest request) {
    Document own = find(user, request);
    Query others = Query.query(where("userId").is(user.value()));
    if (own != null) {
      others.addCriteria(where("_id").ne(own.getString("_id")));
    }
    mongo.remove(others, COLLECTION);
  }

  /**
   * Finds the device of the request for an account.
   *
   * @param user the account, or null
   * @param request the request
   * @return the stored device, or null
   */
  private @Nullable Document find(@Nullable UserId user, HttpServletRequest request) {
    String token = cookieValue(request);
    if (user == null || token == null) {
      return null;
    }
    Document device =
        mongo.findOne(
            Query.query(
                where("tokenHash").is(new Binary(sha256(token))).and("userId").is(user.value())),
            Document.class,
            COLLECTION);
    if (device == null || !device.getDate("expireAt").toInstant().isAfter(clock.instant())) {
      return null;
    }
    return device;
  }

  /**
   * Keeps at most {@link #MAX_DEVICES} devices per account.
   *
   * @param user the account
   */
  private void dropOldest(UserId user) {
    Query all =
        Query.query(where("userId").is(user.value()))
            .with(Sort.by(Sort.Direction.DESC, "lastSuccessAt"));
    List<Document> devices = mongo.find(all, Document.class, COLLECTION);
    for (Document surplus :
        devices.subList(Math.min(MAX_DEVICES, devices.size()), devices.size())) {
      mongo.remove(Query.query(where("_id").is(surplus.getString("_id"))), COLLECTION);
    }
  }

  /**
   * Reads the device cookie.
   *
   * @param request the request
   * @return its value, or null
   */
  private @Nullable String cookieValue(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (cookieName.equals(cookie.getName()) && !cookie.getValue().isEmpty()) {
        return cookie.getValue();
      }
    }
    return null;
  }

  /**
   * Sets the device cookie for 180 days.
   *
   * @param response the response
   * @param token the cookie value
   */
  private void setCookie(HttpServletResponse response, @Nullable String token) {
    if (token == null) {
      return;
    }
    response.addHeader(
        HttpHeaders.SET_COOKIE,
        ResponseCookie.from(cookieName, token)
            .httpOnly(true)
            .secure(true)
            .sameSite("Strict")
            .path("/")
            .maxAge(VALIDITY)
            .build()
            .toString());
  }

  /**
   * Creates a random URL-safe text.
   *
   * @param bytes number of random bytes
   * @return Base64url without padding
   */
  private String randomText(int bytes) {
    byte[] value = new byte[bytes];
    random.nextBytes(value);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  /**
   * Hashes a cookie value.
   *
   * @param token the cookie value
   * @return SHA-256
   */
  private static byte[] sha256(String token) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by the Java platform", e);
    }
  }
}
