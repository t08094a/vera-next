package de.vera.next.banking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.vera.next.banking.Bank;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import de.vera.next.support.TestClock;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Choice of the version in use (007 T021, research R4, SC-005). */
class BankDirectoryActivationTest {

  private static final BankingProperties TEST =
      new BankingProperties(false, URI.create("https://www.bundesbank.de/x"), "banking/test-blz");

  private final BankDirectoryVersions versions = mock(BankDirectoryVersions.class);
  private TestClock clock;

  /** Prepares each test. */
  @BeforeEach
  void setUp() {
    clock = TestClock.atBerlinTime(LocalDateTime.of(2026, 12, 9, 12, 0));
    when(versions.all()).thenReturn(List.of());
  }

  /**
   * A downloaded version with one bank.
   *
   * @param validFrom start of validity
   * @param name name of the bank 37040044
   * @return the version
   */
  private static DirectoryVersion downloaded(LocalDate validFrom, String name) {
    return new DirectoryVersion(
        validFrom,
        validFrom.plusDays(90),
        name.length() + "a".repeat(63),
        Origin.DOWNLOADED,
        Map.of("37040044", new Bank("37040044", name, "Köln", "COBADEFFXXX")));
  }

  /** Ohne gespeicherte Fassung gilt die ausgelieferte. */
  @Test
  @DisplayName("ohne gespeicherte Fassung gilt die ausgelieferte")
  void usesBundledWithoutDownloads() {
    ActiveBankDirectory directory = new ActiveBankDirectory(TEST, versions, clock);

    assertThat(directory.current().origin()).isEqualTo(Origin.BUNDLED);
    assertThat(directory.current().validFrom()).isEqualTo(LocalDate.of(2026, 12, 7));
    assertThat(directory.findForIban("DE89370400440532013000"))
        .map(Bank::name)
        .contains("Commerzbank Köln");
  }

  /** FindForIban nur für deutsche IBAN, unbekannte Bankleitzahl leer. */
  @Test
  @DisplayName("findForIban nur für deutsche IBAN, unbekannte Bankleitzahl leer")
  void looksUpOnlyGermanIbans() {
    ActiveBankDirectory directory = new ActiveBankDirectory(TEST, versions, clock);

    assertThat(directory.findForIban("AT611904300234573201")).isEmpty();
    assertThat(directory.findForIban("DE97990000000123456789")).isEmpty();
    assertThat(directory.findForIban("DE02120300000000202051"))
        .map(Bank::bic)
        .contains("BYLADEM1001");
  }

  /** Im Voraus veröffentlichte Fassung erst ab ihrem ersten Tag, ohne Neustart. */
  @Test
  @DisplayName("im Voraus veröffentlichte Fassung erst ab ihrem ersten Tag, ohne Neustart")
  void switchesOnFirstDay() {
    when(versions.all()).thenReturn(List.of(downloaded(LocalDate.of(2027, 3, 8), "Neu Köln")));
    ActiveBankDirectory directory = new ActiveBankDirectory(TEST, versions, clock);
    assertThat(directory.current().origin()).isEqualTo(Origin.BUNDLED);
    assertThat(directory.newestKnown().validFrom()).isEqualTo(LocalDate.of(2027, 3, 8));

    clock.setBerlinTime(LocalDateTime.of(2027, 3, 8, 0, 0));
    directory.refresh();

    assertThat(directory.current().origin()).isEqualTo(Origin.DOWNLOADED);
    assertThat(directory.findByBankCode("37040044")).map(Bank::name).contains("Neu Köln");
  }

  /** Bei gleichem Beginn gewinnt die heruntergeladene Fassung. */
  @Test
  @DisplayName("bei gleichem Beginn gewinnt die heruntergeladene Fassung")
  void downloadedWinsOnTie() {
    when(versions.all()).thenReturn(List.of(downloaded(LocalDate.of(2026, 12, 7), "Geladen")));

    ActiveBankDirectory directory = new ActiveBankDirectory(TEST, versions, clock);

    assertThat(directory.current().origin()).isEqualTo(Origin.DOWNLOADED);
  }

  /** Datenbankfehler behält die Fassung in Gebrauch. */
  @Test
  @DisplayName("Datenbankfehler behält die Fassung in Gebrauch")
  void keepsVersionOnDatabaseError() {
    ActiveBankDirectory directory = new ActiveBankDirectory(TEST, versions, clock);
    when(versions.all()).thenThrow(new IllegalStateException("down"));

    assertThat(directory.refresh().origin()).isEqualTo(Origin.BUNDLED);
  }

  /** Fehlende oder fehlerhafte ausgelieferte Fassung verhindert den Start. */
  @Test
  @DisplayName("fehlende oder fehlerhafte ausgelieferte Fassung verhindert den Start")
  void failsWithoutBundled() {
    BankingProperties missing =
        new BankingProperties(false, URI.create("https://www.bundesbank.de/x"), "banking/none");
    BankingProperties broken =
        new BankingProperties(
            false, URI.create("https://www.bundesbank.de/x"), "banking/broken-blz");

    assertThatThrownBy(() -> new ActiveBankDirectory(missing, versions, clock))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new ActiveBankDirectory(broken, versions, clock))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invalid");
  }
}
