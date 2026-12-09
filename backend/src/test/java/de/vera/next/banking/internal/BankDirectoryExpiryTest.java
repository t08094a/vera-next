package de.vera.next.banking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.vera.next.support.TestClock;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Warning about an expired version (007 T022, FR-009). */
class BankDirectoryExpiryTest {

  /** Warnung erst nach dem letzten Gültigkeitstag; Fassung bleibt in Gebrauch. */
  @Test
  @DisplayName("Warnung erst nach dem letzten Gültigkeitstag; Fassung bleibt in Gebrauch")
  void warnsAfterValidity() {
    BankDirectoryVersions versions = mock(BankDirectoryVersions.class);
    when(versions.all()).thenReturn(List.of());
    TestClock clock = TestClock.atBerlinTime(LocalDateTime.of(2027, 3, 7, 23, 59));
    ActiveBankDirectory directory =
        new ActiveBankDirectory(
            new BankingProperties(
                false, URI.create("https://www.bundesbank.de/x"), "banking/test-blz"),
            versions,
            clock);
    BankDirectoryExpiryCheck check = new BankDirectoryExpiryCheck(directory, clock);

    assertThat(check.check()).isFalse();

    clock.setBerlinTime(LocalDateTime.of(2027, 3, 8, 0, 1));
    assertThat(check.check()).isTrue();
    assertThat(directory.findByBankCode("37040044")).isPresent();
  }
}
