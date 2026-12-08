package de.vera.next.audit;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A security event (FR-037, FR-045, data-model.md: security_events; 002 FR-021, FR-024).
 *
 * <p>Never contains passwords, codes, field contents or entered user names: there is no field for
 * them, and {@link #details()} only takes the keys {@value #DETAIL_ACTOR}, {@value #DETAIL_ROLE},
 * {@value #DETAIL_KIND}, {@value #DETAIL_COUNT}, {@value #DETAIL_SCOPE}, {@value
 * #DETAIL_MANDATE_NUMBER}, {@value #DETAIL_ACTION} and {@value #DETAIL_REASON} with upper-case
 * constants or numbers. The note of a deletion hold has no key and can never be stored (004
 * FR-011). The user is only set if known.
 *
 * @param occurredAt time of the event, stored in UTC
 * @param type kind of event
 * @param userId the account, if known
 * @param sourceAddress client address, if known
 * @param correlationId ID of the request, if known
 * @param subjectIds affected mandate, code or account IDs
 * @param factor the login factor, for login events
 * @param details further plain values, for example the granted role or a count
 * @param expiresAt time after which the database removes the event (TTL), or null to keep it for
 *     the regular retention (data-model.md: security_events.expiresAt)
 */
public record SecurityEvent(
    Instant occurredAt,
    SecurityEventType type,
    @Nullable UserId userId,
    @Nullable String sourceAddress,
    @Nullable String correlationId,
    List<String> subjectIds,
    @Nullable SecurityFactor factor,
    Map<String, String> details,
    @Nullable Instant expiresAt) {

  /** Detail key: who acted without being a user, {@code SYSTEM} or {@code OPERATOR}. */
  public static final String DETAIL_ACTOR = "actor";

  /** Detail key: the role granted or taken. */
  public static final String DETAIL_ROLE = "role";

  /** Detail key: the kind of code, {@code INVITATION} or {@code SETUP}. */
  public static final String DETAIL_KIND = "kind";

  /** Detail key: a number, for example of refused entries. */
  public static final String DETAIL_COUNT = "count";

  /** Detail key: scope of a deletion hold, {@code INSTANCE} or {@code MANDATE} (004). */
  public static final String DETAIL_SCOPE = "scope";

  /** Detail key: the mandate number of a deletion hold (004). */
  public static final String DETAIL_MANDATE_NUMBER = "mandateNumber";

  /** Detail key: the refused action of the retention administration (004). */
  public static final String DETAIL_ACTION = "action";

  /** Detail key: the reason of a refusal or failure as constant (004). */
  public static final String DETAIL_REASON = "reason";

  private static final Set<String> DETAIL_KEYS =
      Set.of(
          DETAIL_ACTOR,
          DETAIL_ROLE,
          DETAIL_KIND,
          DETAIL_COUNT,
          DETAIL_SCOPE,
          DETAIL_MANDATE_NUMBER,
          DETAIL_ACTION,
          DETAIL_REASON);

  /** Plain values only: constants or numbers, never free text. */
  private static final Pattern DETAIL_VALUE = Pattern.compile("[A-Z][A-Z_]{0,39}|[0-9]{1,12}");

  /**
   * Copies the lists and checks the details.
   *
   * @param occurredAt time of the event
   * @param type kind of event
   * @param userId the account
   * @param sourceAddress client address
   * @param correlationId ID of the request
   * @param subjectIds affected IDs
   * @param factor the login factor
   * @param details further plain values
   * @param expiresAt time of removal, or null
   * @throws IllegalArgumentException if a detail has an unknown key or a value that is not a
   *     constant or number
   */
  public SecurityEvent {
    subjectIds = List.copyOf(subjectIds);
    details = Map.copyOf(details);
    for (Map.Entry<String, String> detail : details.entrySet()) {
      if (!DETAIL_KEYS.contains(detail.getKey())
          || !DETAIL_VALUE.matcher(detail.getValue()).matches()) {
        throw new IllegalArgumentException("Detail not allowed in a security event");
      }
    }
  }

  /**
   * Creates an event without details that is kept for the regular retention.
   *
   * @param occurredAt time of the event
   * @param type kind of event
   * @param userId the account
   * @param sourceAddress client address
   * @param correlationId ID of the request
   * @param subjectIds affected IDs
   * @param factor the login factor
   */
  public SecurityEvent(
      Instant occurredAt,
      SecurityEventType type,
      @Nullable UserId userId,
      @Nullable String sourceAddress,
      @Nullable String correlationId,
      List<String> subjectIds,
      @Nullable SecurityFactor factor) {
    this(
        occurredAt, type, userId, sourceAddress, correlationId, subjectIds, factor, Map.of(), null);
  }
}
