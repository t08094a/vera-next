package de.vera.next.banking;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.banking.internal.BankDirectoryVersions;
import de.vera.next.banking.internal.DirectoryVersion;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import de.vera.next.mandate.MandateIntegrationTest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Stored versions in the database (007 T038, T-B13, research R4). */
class BankDirectoryVersionsIT extends MandateIntegrationTest {

  @Autowired private BankDirectoryVersions versions;

  /** Starts each test without stored versions. */
  @BeforeEach
  void empty() {
    mongo.getCollection(BankDirectoryVersions.COLLECTION).deleteMany(new Document());
  }

  /**
   * A version with one bank.
   *
   * @param validFrom start
   * @param checksumDigit digit for the checksum
   * @return the version
   */
  private static DirectoryVersion version(LocalDate validFrom, char checksumDigit) {
    return new DirectoryVersion(
        validFrom,
        validFrom.plusDays(90),
        String.valueOf(checksumDigit).repeat(64),
        Origin.DOWNLOADED,
        Map.of("37040044", new Bank("37040044", "Commerzbank Köln", "Köln", "COBADEFFXXX")));
  }

  /** Dieselbe Fassung wird nur einmal gespeichert, auch von zwei Instanzen. */
  @Test
  @DisplayName("dieselbe Fassung wird nur einmal gespeichert, auch von zwei Instanzen")
  void storesOnce() {
    DirectoryVersion version = version(LocalDate.of(2027, 3, 8), 'a');

    assertThat(versions.insert(version, "https://www.bundesbank.de/x", Instant.now())).isTrue();
    assertThat(versions.insert(version, "https://www.bundesbank.de/x", Instant.now())).isFalse();

    assertThat(versions.all()).hasSize(1);
    assertThat(versions.all().getFirst().banks().get("37040044").bic()).isEqualTo("COBADEFFXXX");
    assertThat(versions.containsValidFrom(LocalDate.of(2027, 3, 8))).isTrue();
  }

  /** Behält die zwei jüngsten Fassungen; beschädigte Dokumente werden übersprungen. */
  @Test
  @DisplayName("behält die zwei jüngsten Fassungen; beschädigte Dokumente werden übersprungen")
  void keepsTwoAndSkipsDamaged() {
    versions.insert(version(LocalDate.of(2026, 9, 7), 'a'), "u", Instant.now());
    versions.insert(version(LocalDate.of(2026, 12, 7), 'b'), "u", Instant.now());
    versions.insert(version(LocalDate.of(2027, 3, 8), 'c'), "u", Instant.now());

    assertThat(versions.removeOld()).isEqualTo(1);
    assertThat(versions.all())
        .extracting(DirectoryVersion::validFrom)
        .containsExactlyInAnyOrder(LocalDate.of(2026, 12, 7), LocalDate.of(2027, 3, 8));

    mongo
        .getCollection(BankDirectoryVersions.COLLECTION)
        .insertOne(
            new Document("_id", "d".repeat(64))
                .append("validFrom", "2027-06-07")
                .append("validUntil", "2027-09-05")
                .append(
                    "banks",
                    java.util.List.of(
                        new Document("bankCode", "37040044")
                            .append("name", "<script>")
                            .append("place", "Köln")
                            .append("bic", null))));
    assertThat(versions.all()).hasSize(2);
  }
}
