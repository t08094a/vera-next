package de.vera.next.contribution.internal;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Versions of the SEPA direct debit file that VERA can write (009 FR-010 to FR-012; research R1).
 */
public enum FormatVersion {

  /** pain.008.001.02, accepted by German banks until November 2026 (DFÜ-Abkommen before 3.7). */
  PAIN_008_001_02(
      "pain.008.001.02", new DatedPeriod(LocalDate.of(2014, 2, 1), LocalDate.of(2026, 11, 14))),

  /** pain.008.001.08, since DFÜ-Abkommen Anlage 3 version 3.7 of 17 November 2023. */
  PAIN_008_001_08("pain.008.001.08", new DatedPeriod(LocalDate.of(2023, 11, 17), null));

  /** Most versions offered at once (Jochen, 2026-12-11). */
  static final int MAX_OFFERED = 2;

  private final String code;
  private final DatedPeriod shipped;

  /**
   * Creates a version.
   *
   * @param code the message name
   * @param shipped the validity VERA ships with
   */
  FormatVersion(String code, DatedPeriod shipped) {
    this.code = code;
    this.shipped = shipped;
  }

  /**
   * Returns the message name.
   *
   * @return for example {@code pain.008.001.08}
   */
  public String code() {
    return code;
  }

  /**
   * Returns the variant of the message, the last part of its name.
   *
   * @return for example {@code 8} for {@code pain.008.001.08}
   */
  public int variant() {
    return Integer.parseInt(code.substring(code.lastIndexOf('.') + 1));
  }

  /**
   * Returns the XML namespace.
   *
   * @return {@code urn:iso:std:iso:20022:tech:xsd:} and the message name
   */
  public String namespace() {
    return "urn:iso:std:iso:20022:tech:xsd:" + code;
  }

  /**
   * Returns the validity VERA ships with.
   *
   * @return the period
   */
  public DatedPeriod shipped() {
    return shipped;
  }

  /**
   * Finds a version by its message name.
   *
   * @param code the message name
   * @return the version, or empty
   */
  public static Optional<FormatVersion> byCode(String code) {
    for (FormatVersion version : values()) {
      if (version.code.equals(code)) {
        return Optional.of(version);
      }
    }
    return Optional.empty();
  }

  /**
   * Chooses the versions offered for a fiscal year: valid on at least one day of it and on the day
   * of creation, newest first, at most {@value #MAX_OFFERED}.
   *
   * @param validity the validity of every version
   * @param year the fiscal year
   * @param today the day of creation
   * @return the offered versions, newest first
   */
  public static List<FormatVersion> offered(
      Map<FormatVersion, DatedPeriod> validity, FiscalYear year, LocalDate today) {
    return validity.entrySet().stream()
        .filter(entry -> entry.getValue().overlaps(year.start(), year.end()))
        .filter(entry -> entry.getValue().contains(today))
        .map(Map.Entry::getKey)
        .sorted(Comparator.comparingInt(FormatVersion::ordinal).reversed())
        .limit(MAX_OFFERED)
        .toList();
  }
}
