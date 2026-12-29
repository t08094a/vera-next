package de.vera.next.office.internal.web;

import de.vera.next.mandate.CheckedCertificate;
import de.vera.next.office.internal.OfficeChecks;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for checking presented certificates (047 contracts/api.md), only for the roles of the
 * office. Both are {@code POST}, so that a code never stands in an address.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(
    path = "/api/office",
    consumes = MediaType.APPLICATION_JSON_VALUE,
    produces = MediaType.APPLICATION_JSON_VALUE)
class OfficeCheckController {

  /** Longest code accepted at all; a technical limit. */
  private static final int MAX_CODE = 64;

  private final OfficeChecks checks;

  /**
   * Creates the controller.
   *
   * @param checks the checks
   */
  OfficeCheckController(OfficeChecks checks) {
    this.checks = checks;
  }

  /**
   * Operation {@code checkCertificate}.
   *
   * @param body the code of the QR code
   * @return the result, with the main data only if genuine
   */
  @PostMapping("/checks")
  CertificateCheck checkCertificate(@Valid @RequestBody CheckRequest body) {
    return checks
        .check(body.code())
        .map(certificate -> new CertificateCheck(Outcome.GENUINE, MainData.of(certificate)))
        .orElseGet(() -> new CertificateCheck(Outcome.NOT_GENUINE, null));
  }

  /**
   * Operation {@code checkLegacyCertificate}.
   *
   * @param body total, number of positions and code
   * @return the result
   */
  @PostMapping("/legacy-checks")
  LegacyCheck checkLegacyCertificate(@Valid @RequestBody LegacyRequest body) {
    boolean genuine = checks.checkLegacy(body.totalSum(), body.positionCount(), body.code());
    return new LegacyCheck(genuine ? Outcome.GENUINE : Outcome.NOT_GENUINE);
  }

  /** Result of a check (contracts/openapi.yaml: CertificateCheckOutcome). */
  enum Outcome {
    /** The code belongs to the values. */
    GENUINE,
    /** It does not; the reason is never named. */
    NOT_GENUINE
  }

  /**
   * Body of {@code checkCertificate}; the service answers a missing code at its field.
   *
   * @param code the code
   */
  record CheckRequest(@Nullable @Size(max = MAX_CODE) String code) {

    @Override
    public String toString() {
      return "CheckRequest[redacted]";
    }
  }

  /**
   * Body of {@code checkLegacyCertificate}; the service answers missing values at their fields.
   *
   * @param totalSum the total in whole euros
   * @param positionCount the number of positions
   * @param code the code
   */
  record LegacyRequest(
      @Nullable Long totalSum,
      @Nullable Long positionCount,
      @Nullable @Size(max = MAX_CODE) String code) {

    @Override
    public String toString() {
      return "LegacyRequest[redacted]";
    }
  }

  /**
   * Answer of {@code checkCertificate}.
   *
   * @param result the result
   * @param certificate the main data, only if genuine
   */
  record CertificateCheck(Outcome result, @Nullable MainData certificate) {}

  /**
   * Answer of {@code checkLegacyCertificate}.
   *
   * @param result the result
   */
  record LegacyCheck(Outcome result) {}

  /**
   * Main data of a genuine certificate (contracts/openapi.yaml: CheckedCertificate), without the
   * internal ID of the mandate.
   *
   * @param mandateNumber the mandate number
   * @param versionNumber the number of the version
   * @param policyholderName the name in this version
   * @param totalSum the total insured sum with two decimals
   * @param positionCount the number of positions
   * @param validFrom from when the version applies
   * @param closedAt when it was closed
   * @param currentVersion the newest version that counts
   * @param liftedAt when this version was lifted
   * @param contractEndsOn the end of the contract
   */
  record MainData(
      int mandateNumber,
      int versionNumber,
      String policyholderName,
      String totalSum,
      int positionCount,
      LocalDate validFrom,
      Instant closedAt,
      @Nullable Integer currentVersion,
      @Nullable Instant liftedAt,
      @Nullable LocalDate contractEndsOn) {

    /**
     * Takes over the main data.
     *
     * @param certificate the checked certificate
     * @return the main data
     */
    static MainData of(CheckedCertificate certificate) {
      return new MainData(
          certificate.mandateNumber(),
          certificate.versionNumber(),
          certificate.policyholderName(),
          certificate.totalSum().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
          certificate.positionCount(),
          certificate.validFrom(),
          certificate.closedAt(),
          certificate.currentVersion(),
          certificate.liftedAt(),
          certificate.contractEndsOn());
    }

    @Override
    public String toString() {
      return "MainData[redacted]";
    }
  }
}
