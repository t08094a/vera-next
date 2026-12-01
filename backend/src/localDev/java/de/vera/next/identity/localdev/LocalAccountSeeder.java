package de.vera.next.identity.localdev;

import de.vera.next.identity.AccountProvisioning;
import de.vera.next.identity.internal.AccountRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Creates the local test accounts {@code vertrauensperson.a} and {@code vertrauensperson.b} with
 * the start password from {@code .env} (quickstart.md, contracts/modules.md), plus the accounts of
 * {@code VERA_SEED_EXTRA_ACCOUNTS} for end-to-end tests. Existing accounts are left unchanged. Only
 * in profile {@code local}, never in the production artifact (FR-059).
 */
@Component
@Profile("local")
class LocalAccountSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(LocalAccountSeeder.class);

  /** The local test accounts. */
  private static final List<String> ACCOUNTS = List.of("vertrauensperson.a", "vertrauensperson.b");

  /** Validity of the start password (FR-005). */
  private static final Duration SETUP = Duration.ofDays(7);

  private final AccountProvisioning provisioning;
  private final AccountRepository accounts;
  private final Clock clock;
  private final String startPassword;
  private final List<String> extraAccounts;

  /**
   * Creates the seeder.
   *
   * @param provisioning account creation
   * @param accounts the accounts
   * @param clock time source
   * @param startPassword start password from {@code VERA_SEED_START_PASSWORD}
   * @param extraAccounts further accounts for end-to-end tests ({@code VERA_SEED_EXTRA_ACCOUNTS})
   */
  LocalAccountSeeder(
      AccountProvisioning provisioning,
      AccountRepository accounts,
      Clock clock,
      @Value("${vera.seed.start-password}") String startPassword,
      @Value("${vera.seed.extra-accounts:}") List<String> extraAccounts) {
    this.provisioning = provisioning;
    this.accounts = accounts;
    this.clock = clock;
    this.startPassword = startPassword;
    this.extraAccounts = extraAccounts.stream().filter(name -> !name.isBlank()).toList();
  }

  /**
   * Creates missing test accounts.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    for (String username :
        java.util.stream.Stream.concat(ACCOUNTS.stream(), extraAccounts.stream()).toList()) {
      if (accounts.findByUsername(username) == null) {
        provisioning.provision(username, startPassword.toCharArray(), clock.instant().plus(SETUP));
        LOG.info("local_test_account_created username={}", username);
      }
    }
  }
}
