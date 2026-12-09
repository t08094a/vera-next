package de.vera.next.identity.localdev;

import de.vera.next.identity.AccountProvisioning;
import de.vera.next.identity.AccountRole;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Creates the local test accounts {@code vertrauensperson.a} and {@code vertrauensperson.b} and the
 * administrator {@code admin.a} with the start password from {@code .env} (quickstart.md,
 * contracts/modules.md), plus the accounts of {@code VERA_SEED_EXTRA_ACCOUNTS} and the
 * administrators of {@code VERA_SEED_EXTRA_ADMINS}, the trusted persons with the role „Export“ of
 * {@code VERA_SEED_EXTRA_EXPORTERS} (005 tasks.md T038), and the fixed invitation codes of {@code
 * VERA_SEED_INVITATION_CODES} for end-to-end tests (002 tasks.md T069). Existing accounts and codes
 * are left unchanged; {@code VERA_SEED=none} creates nothing, for the first setup. Only in profile
 * {@code local}, never in the production artifact (FR-059).
 */
@Component
@Profile("local")
@Order(1) // before the retention test data, which needs the accounts
class LocalAccountSeeder implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(LocalAccountSeeder.class);

  /** The local test accounts of trusted persons. */
  private static final List<String> ACCOUNTS = List.of("vertrauensperson.a", "vertrauensperson.b");

  /** The local administrator. */
  private static final List<String> ADMINS = List.of("admin.a");

  /** Validity of the start password (FR-005) and of seeded codes (002 FR-005). */
  private static final Duration SETUP = Duration.ofDays(7);

  /** Value of {@code VERA_SEED} that switches the test data off. */
  private static final String NONE = "none";

  private final AccountProvisioning provisioning;
  private final AccountRepository accounts;
  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final Clock clock;
  private final Settings settings;

  /**
   * Settings of the test data.
   *
   * @param mode {@code none} for no test data, anything else for the default
   * @param startPassword start password from {@code VERA_SEED_START_PASSWORD}
   * @param extraAccounts further trusted persons for end-to-end tests
   * @param extraAdmins further administrators for end-to-end tests
   * @param extraExporters further trusted persons with the role „Export“ for end-to-end tests
   * @param invitationCodes fixed invitation codes for end-to-end tests
   */
  record Settings(
      String mode,
      String startPassword,
      List<String> extraAccounts,
      List<String> extraAdmins,
      List<String> extraExporters,
      List<String> invitationCodes) {}

  /**
   * Creates the seeder.
   *
   * @param provisioning account creation
   * @param accounts the accounts
   * @param invitations storage of codes
   * @param codes hash of codes
   * @param clock time source
   * @param mode {@code VERA_SEED}
   * @param startPassword start password from {@code VERA_SEED_START_PASSWORD}
   * @param extraAccounts further accounts for end-to-end tests ({@code VERA_SEED_EXTRA_ACCOUNTS})
   * @param extraAdmins further administrators ({@code VERA_SEED_EXTRA_ADMINS})
   * @param extraExporters further accounts with the role „Export“ ({@code
   *     VERA_SEED_EXTRA_EXPORTERS})
   * @param invitationCodes fixed invitation codes ({@code VERA_SEED_INVITATION_CODES})
   */
  @SuppressWarnings("TooManyParameters") // one value per setting of the test data
  LocalAccountSeeder(
      AccountProvisioning provisioning,
      AccountRepository accounts,
      InvitationRepository invitations,
      InvitationCodes codes,
      Clock clock,
      @Value("${vera.seed.mode:default}") String mode,
      @Value("${vera.seed.start-password}") String startPassword,
      @Value("${vera.seed.extra-accounts:}") List<String> extraAccounts,
      @Value("${vera.seed.extra-admins:}") List<String> extraAdmins,
      @Value("${vera.seed.extra-exporters:}") List<String> extraExporters,
      @Value("${vera.seed.invitation-codes:}") List<String> invitationCodes) {
    this.provisioning = provisioning;
    this.accounts = accounts;
    this.invitations = invitations;
    this.codes = codes;
    this.clock = clock;
    this.settings =
        new Settings(
            mode,
            startPassword,
            nonBlank(extraAccounts),
            nonBlank(extraAdmins),
            nonBlank(extraExporters),
            nonBlank(invitationCodes));
  }

  /**
   * Creates missing test accounts and codes.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    if (NONE.equals(settings.mode())) {
      LOG.info("local_test_data_skipped");
      return;
    }
    for (String username : concat(ACCOUNTS, settings.extraAccounts())) {
      create(username, Set.of(AccountRole.TRUSTED_PERSON));
    }
    for (String username : concat(ADMINS, settings.extraAdmins())) {
      create(username, Set.of(AccountRole.ADMINISTRATOR));
    }
    for (String username : settings.extraExporters()) {
      create(username, Set.of(AccountRole.TRUSTED_PERSON, AccountRole.EXPORT));
    }
    Instant now = clock.instant();
    for (String code : settings.invitationCodes()) {
      String normalized =
          codes
              .normalize(code)
              .orElseThrow(() -> new IllegalArgumentException("Invalid seeded invitation code"));
      try {
        invitations.createIfFewerThan(
            Invitation.open(
                UUID.randomUUID(),
                InvitationKind.INVITATION,
                "Testdaten",
                null,
                now,
                now.plus(SETUP)),
            codes.hash(normalized),
            Integer.MAX_VALUE);
      } catch (DuplicateKeyException exists) {
        // Seeded in an earlier start; codes are never changed by the seeder.
      }
    }
  }

  /**
   * Creates an account unless it exists.
   *
   * @param username the user name
   * @param roles its roles
   */
  private void create(String username, Set<AccountRole> roles) {
    if (accounts.findByUsername(username) == null) {
      provisioning.provision(
          username, settings.startPassword().toCharArray(), clock.instant().plus(SETUP), roles);
      LOG.info("local_test_account_created username={}", username);
    }
  }

  /**
   * Joins two lists.
   *
   * @param first the first list
   * @param second the second list
   * @return both
   */
  private static List<String> concat(List<String> first, List<String> second) {
    return Stream.concat(first.stream(), second.stream()).toList();
  }

  /**
   * Removes blank entries of a list setting.
   *
   * @param values the values
   * @return the values without blanks
   */
  private static List<String> nonBlank(List<String> values) {
    return values.stream().filter(value -> !value.isBlank()).toList();
  }
}
