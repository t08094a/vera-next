package de.vera.next.banking.internal;

import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The version of the bank sort code directory in use (007 research R4): the latest version that is
 * already valid among the shipped one and the downloaded ones, on equal start the downloaded one.
 * Every instance decides on its own at start, every hour and after its own download, so a version
 * published in advance is used from its first day (SC-005).
 */
@Component
@ConditionalOnWebApplication
public final class ActiveBankDirectory implements BankDirectory {

  /** Time zone of the validity dates. */
  static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private static final Logger LOG = LoggerFactory.getLogger(ActiveBankDirectory.class);

  private final DirectoryVersion bundled;
  private final BankDirectoryVersions downloaded;
  private final Clock clock;
  private final AtomicReference<DirectoryVersion> current;

  /**
   * Loads the shipped version and chooses the version in use.
   *
   * @param properties the settings
   * @param downloaded the downloaded versions
   * @param clock the clock
   * @throws IllegalStateException if the shipped version is missing or broken (stops the start)
   */
  public ActiveBankDirectory(
      BankingProperties properties, BankDirectoryVersions downloaded, Clock clock) {
    this.bundled = BundledBankDirectory.load(properties.bundled());
    this.downloaded = downloaded;
    this.clock = clock;
    this.current = new AtomicReference<>(bundled);
    refresh();
  }

  /**
   * Chooses the version in use again. Database errors keep the version used so far.
   *
   * @return the version in use afterwards
   */
  @Scheduled(cron = "0 0 * * * *", zone = "Europe/Berlin")
  public DirectoryVersion refresh() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    DirectoryVersion chosen = bundled;
    try {
      List<DirectoryVersion> versions = downloaded.all();
      for (DirectoryVersion version : versions) {
        if (version.preferredOver(chosen, today)) {
          chosen = version;
        }
      }
    } catch (RuntimeException e) {
      LOG.warn("Bank directory versions not readable, keeping the version in use");
      return current.get();
    }
    DirectoryVersion previous = current.getAndSet(chosen);
    if (!previous.checksum().equals(chosen.checksum())) {
      LOG.info(
          "Bank directory in use: valid from {} until {}, {} banks, origin {}",
          chosen.validFrom(),
          chosen.validUntil(),
          chosen.banks().size(),
          chosen.origin());
    }
    return chosen;
  }

  /**
   * Returns the version with the latest start of validity among the shipped and the downloaded
   * ones, even if it is not valid yet; a download must be newer than it (research R12).
   *
   * @return the newest known version
   * @throws RuntimeException if the downloaded versions are not readable
   */
  public DirectoryVersion newestKnown() {
    DirectoryVersion newest = bundled;
    for (DirectoryVersion version : downloaded.all()) {
      if (version.validFrom().isAfter(newest.validFrom())) {
        newest = version;
      }
    }
    return newest;
  }

  /**
   * Returns the version in use.
   *
   * @return the version
   */
  public DirectoryVersion current() {
    return current.get();
  }

  /**
   * Finds a bank in the version in use.
   *
   * @param bankCode the bank code
   * @return the bank, or empty
   */
  @Override
  public Optional<Bank> findByBankCode(String bankCode) {
    return Optional.ofNullable(current.get().banks().get(bankCode));
  }
}
