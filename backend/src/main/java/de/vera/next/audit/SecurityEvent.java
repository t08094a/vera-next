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
 * #DETAIL_MANDATE_NUMBER}, {@value #DETAIL_ACTION}, {@value #DETAIL_REASON}, {@value
 * #DETAIL_HISTORY_COUNT}, {@value #DETAIL_FROM}, {@value #DETAIL_TO} and the counts of an import of
 * the old system ({@value #DETAIL_FILES}, {@value #DETAIL_IMPORTED}, {@value #DETAIL_REPLACED},
 * {@value #DETAIL_SKIPPED}, {@value #DETAIL_REJECTED}) with upper-case constants or numbers, and
 * {@value #DETAIL_CHECKSUM} with a SHA-256 value in hexadecimal (005). The days {@value
 * #DETAIL_REFERENCE_DATE} and {@value #DETAIL_CUTOFF_DATE} and the counts {@value
 * #DETAIL_RAISED_COUNT} and {@value #DETAIL_ARCHIVED_COUNT} of a contribution collection only take
 * digits (027). {@value #DETAIL_RESULT} is the result of a check of a certificate (047). The note
 * of a deletion hold has no key and can never be stored (004 FR-011). The user is only set if
 * known.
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

  /** Detail key: number of history entries of an export (005). */
  public static final String DETAIL_HISTORY_COUNT = "historyCount";

  /** Detail key: first day of the period of an export as {@code YYYYMMDD} (005). */
  public static final String DETAIL_FROM = "from";

  /** Detail key: last day of the period of an export as {@code YYYYMMDD} (005). */
  public static final String DETAIL_TO = "to";

  /** Detail key: SHA-256 of an export file, 64 lower-case hexadecimal digits (005 FR-011). */
  public static final String DETAIL_CHECKSUM = "sha256";

  /** Detail key: the variant of a SEPA message version, {@code 8} for pain.008.001.08 (009). */
  public static final String DETAIL_VERSION = "version";

  /** Detail key: number of files of an import of the old system (024 FR-013). */
  public static final String DETAIL_FILES = "files";

  /** Detail key: number of imported files (024 FR-013). */
  public static final String DETAIL_IMPORTED = "imported";

  /** Detail key: number of replaced mandates (024 FR-013). */
  public static final String DETAIL_REPLACED = "replaced";

  /** Detail key: number of skipped files (024 FR-013). */
  public static final String DETAIL_SKIPPED = "skipped";

  /** Detail key: number of rejected files (024 FR-013). */
  public static final String DETAIL_REJECTED = "rejected";

  /** Detail key: the day whose state counts for a collection, as {@code YYYYMMDD} (027 FR-012). */
  public static final String DETAIL_REFERENCE_DATE = "referenceDate";

  /** Detail key: the cutoff for reductions of the fiscal year as {@code YYYYMMDD} (027 FR-012). */
  public static final String DETAIL_CUTOFF_DATE = "cutoffDate";

  /** Detail key: number of mandates with a higher contribution basis (027 FR-012). */
  public static final String DETAIL_RAISED_COUNT = "raisedCount";

  /** Detail key: number of archived mandates in a collection (027 FR-012). */
  public static final String DETAIL_ARCHIVED_COUNT = "archivedCount";

  /** Detail key: the result of a check of a certificate, {@code GENUINE} or not (047 FR-016). */
  public static final String DETAIL_RESULT = "result";

  private static final Set<String> DETAIL_KEYS =
      Set.of(
          DETAIL_ACTOR,
          DETAIL_ROLE,
          DETAIL_KIND,
          DETAIL_COUNT,
          DETAIL_SCOPE,
          DETAIL_MANDATE_NUMBER,
          DETAIL_ACTION,
          DETAIL_REASON,
          DETAIL_HISTORY_COUNT,
          DETAIL_FROM,
          DETAIL_TO,
          DETAIL_CHECKSUM,
          DETAIL_VERSION,
          DETAIL_FILES,
          DETAIL_IMPORTED,
          DETAIL_REPLACED,
          DETAIL_SKIPPED,
          DETAIL_REJECTED,
          DETAIL_REFERENCE_DATE,
          DETAIL_CUTOFF_DATE,
          DETAIL_RAISED_COUNT,
          DETAIL_ARCHIVED_COUNT,
          DETAIL_RESULT);

  /** Plain values only: constants or numbers, never free text. */
  private static final Pattern DETAIL_VALUE = Pattern.compile("[A-Z][A-Z_]{0,39}|[0-9]{1,12}");

  /** A checksum only: SHA-256 in hexadecimal. */
  private static final Pattern CHECKSUM_VALUE = Pattern.compile("[0-9a-f]{64}");

  /** A day only: {@code YYYYMMDD}. */
  private static final Pattern DAY_VALUE = Pattern.compile("[0-9]{8}");

  /** A count only. */
  private static final Pattern COUNT_VALUE = Pattern.compile("[0-9]{1,12}");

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
          || !allowed(detail.getKey()).matcher(detail.getValue()).matches()) {
        throw new IllegalArgumentException("Detail not allowed in a security event");
      }
    }
  }

  /**
   * Returns the form a detail must have.
   *
   * @param key the detail key
   * @return the pattern of the whole value
   */
  private static Pattern allowed(String key) {
    return switch (key) {
      case DETAIL_CHECKSUM -> CHECKSUM_VALUE;
      case DETAIL_REFERENCE_DATE, DETAIL_CUTOFF_DATE -> DAY_VALUE;
      case DETAIL_RAISED_COUNT, DETAIL_ARCHIVED_COUNT -> COUNT_VALUE;
      default -> DETAIL_VALUE;
    };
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
