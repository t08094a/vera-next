package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.mandate.CertificateChecks;
import de.vera.next.mandate.CheckedCertificate;
import de.vera.next.mandate.internal.CheckCodes.CheckCode;
import de.vera.next.mandate.internal.CheckCodes.SignedValues;
import de.vera.next.shared.StateConflictException;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Implementation of {@link CertificateChecks} (047 research R4): forms the signature again from the
 * stored version and compares it. Name and sums are those of the version, not of today.
 */
@Service
@ConditionalOnWebApplication
class CertificateCheckService implements CertificateChecks {

  private static final Logger LOG = LoggerFactory.getLogger(CertificateCheckService.class);

  private final MandateRepository mandates;
  private final MandateVersionStore versions;
  private final ContentProtection protection;
  private final CheckCodes checkCodes;

  /**
   * Creates the service.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param protection decryption of the content
   * @param checkCodes signs and compares
   */
  CertificateCheckService(
      MandateRepository mandates,
      MandateVersionStore versions,
      ContentProtection protection,
      CheckCodes checkCodes) {
    this.mandates = mandates;
    this.versions = versions;
    this.protection = protection;
    this.checkCodes = checkCodes;
  }

  @Override
  public Optional<CheckedCertificate> check(String code) {
    CheckCode entered = checkCodes.parse(code);
    MandateDocument mandate =
        mandates
            .findByNumber(entered.mandateNumber())
            .flatMap(found -> mandates.available(List.of(found.id())).stream().findFirst())
            .orElse(null);
    if (mandate == null) {
      return Optional.empty();
    }
    return versions
        .find(mandate.id(), entered.versionNumber())
        .flatMap(version -> compare(entered, mandate, version));
  }

  /**
   * Compares a code with a stored version.
   *
   * @param entered the code
   * @param mandate the mandate
   * @param version the version
   * @return the main data, only if the code is genuine
   */
  private Optional<CheckedCertificate> compare(
      CheckCode entered, MandateDocument mandate, MandateVersion version) {
    MandateContent content = content(mandate, version);
    SignedValues values = SignedValues.of(mandate.mandateNumber(), version, content);
    return checkCodes.matches(entered, values)
        ? Optional.of(checked(mandate, values, content))
        : Optional.empty();
  }

  /**
   * Decrypts a version. A failure could quote content, so only its type is logged.
   *
   * @param mandate the mandate
   * @param version the version
   * @return its content
   * @throws StateConflictException {@code CHECK_NOT_POSSIBLE} if it cannot be decrypted; neither
   *     genuine nor not genuine would be true
   */
  private MandateContent content(MandateDocument mandate, MandateVersion version) {
    try {
      return protection.decryptVersion(version, mandate.dataKey()).content();
    } catch (DataAccessException | MongoException databaseFailure) {
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      LOG.warn(
          "checked_version_unreadable mandate={} version={} cause={}",
          mandate.id(),
          version.number(),
          unreadable.getClass().getSimpleName());
      throw new StateConflictException("CHECK_NOT_POSSIBLE");
    }
  }

  /**
   * The main data for the comparison with the printed certificate.
   *
   * @param mandate the mandate
   * @param values the signed values
   * @param content the content of the version
   * @return the main data
   */
  private CheckedCertificate checked(
      MandateDocument mandate, SignedValues values, MandateContent content) {
    LiftedVersion lifted = mandate.lifted(values.versionNumber());
    Termination termination = mandate.termination();
    return new CheckedCertificate(
        mandate.id(),
        values.mandateNumber(),
        values.versionNumber(),
        content.policyholder().displayName(),
        values.totalSum(),
        values.positionCount(),
        values.validFrom(),
        values.closedAt(),
        versions.latest(mandate).map(MandateVersion::number).orElse(null),
        lifted == null ? null : lifted.liftedAt(),
        termination == null ? null : termination.endsOn());
  }
}
