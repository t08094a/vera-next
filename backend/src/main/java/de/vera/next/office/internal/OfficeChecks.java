package de.vera.next.office.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.CertificateChecks;
import de.vera.next.mandate.CheckedCertificate;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Checks of presented insurance certificates by the office (047 US2, US4). Every check needs a role
 * of the office, counts towards a limit and is recorded before the result is returned; codes that
 * do not match have their own, narrow limit (FR-016, FR-017).
 */
@Service
@ConditionalOnWebApplication
public class OfficeChecks {

  /** Highest total of an old certificate in whole euros; a technical limit. */
  private static final int MAX_TOTAL_SUM = 999_999_999;

  /** Highest number of positions of an old certificate; a technical limit, it costs time. */
  private static final int MAX_POSITIONS = 10_000;

  private static final Pattern LEGACY_CODE = Pattern.compile("[0-9A-Fa-f]{20}");

  private final OfficeMembers members;
  private final CertificateChecks certificates;
  private final LegacyCheckCodes legacyCodes;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param members the logged in member of the office
   * @param certificates checks the codes of VERA
   * @param legacyCodes checks the codes of the old system
   * @param limiter usage limits
   * @param events log of security events
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  OfficeChecks(
      OfficeMembers members,
      CertificateChecks certificates,
      LegacyCheckCodes legacyCodes,
      UsageLimiter limiter,
      SecurityEventLog events,
      Clock clock) {
    this.members = members;
    this.certificates = certificates;
    this.legacyCodes = legacyCodes;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Checks the code of a QR code (FR-009).
   *
   * @param code mandate number, version and signature
   * @return the main data of the version; empty if the code is not genuine, whatever the reason
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ValidationFailedException field {@code code} with {@code INVALID_FORMAT}
   * @throws de.vera.next.shared.StateConflictException {@code CHECK_NOT_POSSIBLE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 checks or 20 codes that do
   *     not match in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the check is not recorded
   */
  public Optional<CheckedCertificate> check(@Nullable String code) {
    UserId member = memberWithinLimits();
    Optional<CheckedCertificate> checked = certificates.check(code == null ? "" : code);
    conclude(
        member, Method.QR_CODE, checked.isPresent(), checked.map(CheckedCertificate::mandateId));
    return checked;
  }

  /**
   * Checks a code of the old system (FR-013). It covers only the total and the number of positions.
   *
   * @param totalSum the total in whole euros
   * @param positionCount the number of positions
   * @param code 20 hexadecimal digits
   * @return whether the old system formed the code for these values
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ValidationFailedException fields {@code totalSum}, {@code positionCount} with {@code
   *     OUT_OF_RANGE}, {@code code} with {@code INVALID_FORMAT}
   * @throws de.vera.next.shared.StateConflictException {@code LEGACY_CHECK_UNAVAILABLE} without the
   *     secret of the old system
   * @throws de.vera.next.shared.UsageLimitExceededException as in {@link #check(String)}
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the check is not recorded
   */
  public boolean checkLegacy(
      @Nullable Long totalSum, @Nullable Long positionCount, @Nullable String code) {
    UserId member = memberWithinLimits();
    legacyCodes.requireAvailable();
    List<FieldError> errors = new ArrayList<>();
    int sum = inRange("totalSum", totalSum, 0, MAX_TOTAL_SUM, errors);
    int positions = inRange("positionCount", positionCount, 1, MAX_POSITIONS, errors);
    String digits = code == null ? "" : code;
    if (!LEGACY_CODE.matcher(digits).matches()) {
      errors.add(new FieldError("code", "INVALID_FORMAT"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    boolean genuine = legacyCodes.matches(sum, positions, digits);
    conclude(member, Method.LEGACY, genuine, Optional.empty());
    return genuine;
  }

  /**
   * Checks the role and counts the check; after too many codes that do not match, no further code
   * is looked at.
   *
   * @return the account
   */
  private UserId memberWithinLimits() {
    UserId member = members.reader().id();
    limiter.requireAvailable(member, UsageKind.CERTIFICATE_CHECK_FAILED);
    limiter.consume(member, UsageKind.CERTIFICATE_CHECK);
    return member;
  }

  /**
   * Records a check before its result is returned, then counts a code that does not match. Without
   * a free attempt this ends the request, so parallel guesses learn nothing either.
   *
   * @param member who checked
   * @param method how
   * @param genuine the result
   * @param mandateId the mandate, only if genuine
   */
  private void conclude(UserId member, Method method, boolean genuine, Optional<String> mandateId) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.OFFICE_CERTIFICATE_CHECKED,
            member,
            sourceAddress(),
            CorrelationIds.current(),
            mandateId.stream().toList(),
            null,
            Map.of(
                SecurityEvent.DETAIL_KIND,
                method.name(),
                SecurityEvent.DETAIL_RESULT,
                genuine ? "GENUINE" : "NOT_GENUINE"),
            null));
    if (!genuine) {
      limiter.consume(member, UsageKind.CERTIFICATE_CHECK_FAILED);
    }
  }

  /**
   * Checks a number.
   *
   * @param field the field
   * @param value the entered number
   * @param min the lowest allowed one
   * @param max the highest allowed one
   * @param errors takes the error of the field
   * @return the number; the lowest one after an error
   */
  private static int inRange(
      String field, @Nullable Long value, int min, int max, List<FieldError> errors) {
    if (value == null || value < min || value > max) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return min;
    }
    return value.intValue();
  }

  /**
   * The source address of the current request.
   *
   * @return the address, or null outside of a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }

  /** Where a code comes from, as recorded. */
  private enum Method {
    /** The QR code of VERA. */
    QR_CODE,
    /** The check code of the old system. */
    LEGACY
  }
}
