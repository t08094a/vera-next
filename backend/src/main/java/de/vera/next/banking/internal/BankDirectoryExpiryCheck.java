package de.vera.next.banking.internal;

import java.time.Clock;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Warns the operation when the version in use has expired (007 FR-009, research R9): at start and
 * every day. VERA keeps working with it; the warning names only the validity, never content.
 */
@Component
@ConditionalOnWebApplication
class BankDirectoryExpiryCheck {

  /** Marker of the warning in the log. */
  static final String EXPIRED = "BANK_DIRECTORY_EXPIRED";

  private static final Logger LOG = LoggerFactory.getLogger(BankDirectoryExpiryCheck.class);

  private final ActiveBankDirectory directory;
  private final Clock clock;

  /**
   * Creates the check.
   *
   * @param directory the version in use
   * @param clock the clock
   */
  BankDirectoryExpiryCheck(ActiveBankDirectory directory, Clock clock) {
    this.directory = directory;
    this.clock = clock;
  }

  /** Checks after the start. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    check();
  }

  /**
   * Checks every morning.
   *
   * @return true if the version in use has expired
   */
  @Scheduled(cron = "0 45 6 * * *", zone = "Europe/Berlin")
  boolean check() {
    LocalDate today = LocalDate.now(clock.withZone(ActiveBankDirectory.BERLIN));
    DirectoryVersion version = directory.current();
    if (!version.validUntil().isBefore(today)) {
      return false;
    }
    LOG.warn(
        "{}: bank directory in use was valid until {}; no newer version available",
        EXPIRED,
        version.validUntil());
    return true;
  }
}
