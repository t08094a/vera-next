package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.ListEntry;
import de.vera.next.mandate.internal.MandateBuildings;
import de.vera.next.mandate.internal.MandateHouseholdOrder;
import de.vera.next.mandate.internal.MandateService;
import de.vera.next.mandate.internal.MandateService.Creation;
import de.vera.next.mandate.internal.MandateTerminations;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.list.ListPage;
import de.vera.next.mandate.internal.list.ListRequest;
import de.vera.next.mandate.internal.list.MandateList;
import de.vera.next.mandate.internal.web.BuildingInput;
import de.vera.next.mandate.internal.web.HouseholdOrderInput;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Module test of {@code mandate} through its service (tasks.md T063; Constitution VII).
 *
 * <p>Change log, security events, encryption and usage limits of the other modules are replaced.
 * Extended per operation in US3 to US7.
 */
@ApplicationModuleTest
@Import({ApplicationConfiguration.class, IdentityTestSupport.class})
class MandateModuleTest {

  @Autowired private MandateService service;
  @Autowired private MandateTerminations terminations;
  @Autowired private MandateList mandateList;
  @Autowired private MandateBuildings buildings;
  @Autowired private MandateHouseholdOrder householdOrder;
  @Autowired private MongoTemplate mongo;

  @MockitoBean private ChangeLog changeLog;
  @MockitoBean private de.vera.next.audit.ChangeLogMaintenance changeLogMaintenance;
  @MockitoBean private de.vera.next.audit.ChangeLogRetention changeLogRetention;
  @MockitoBean private de.vera.next.audit.ChangeLogExport changeLogExport;
  @MockitoBean private SecurityEventLog events;
  @MockitoBean private DataProtector protector;
  @MockitoBean private UsageLimiter limiter;
  @MockitoBean private de.vera.next.organisation.TodayVatRates vatRates;
  @MockitoBean private de.vera.next.organisation.ClearanceCostLimit clearanceLimit;
  @MockitoBean private de.vera.next.organisation.SingleItemRules singleItemRules;
  @MockitoBean private de.vera.next.organisation.VersionRules versionRules;
  @MockitoBean private de.vera.next.organisation.HandoverRules handoverRules;
  @MockitoBean private de.vera.next.organisation.AcquirerTerminationRules acquirerRules;

  // 040: period and threshold of the review, and the prices for grain.
  @MockitoBean private de.vera.next.organisation.SumReviewRules sumReviewRules;
  @MockitoBean private de.vera.next.reference.GrainPrices grainPrices;

  // Started at ApplicationReadyEvent, the bootstrap of the documents reads the letterhead.
  @MockitoBean(answers = org.mockito.Answers.RETURNS_MOCKS)
  private de.vera.next.organisation.Letterhead letterhead;

  @MockitoBean private de.vera.next.organisation.OrganisationDirectory organisationDirectory;
  @MockitoBean private de.vera.next.identity.AccountDirectory accountDirectory;

  // 023: name and phone of the trusted person, complete in these tests.
  @MockitoBean private de.vera.next.trustedperson.TrustedPersonContact trustedPersonContact;

  // 024: the switch of the import from the old system.
  @MockitoBean private de.vera.next.organisation.LegacyImportSetting legacyImportSetting;

  // 024: most positions and first number of new mandates from the check limits.
  @MockitoBean private de.vera.next.organisation.MandateLimits mandateLimits;

  // 036: profiles for printing and PDF, chosen by the trusted person.
  @MockitoBean private de.vera.next.trustedperson.OutputProfiles outputProfiles;

  // 041: the annexes of an output.
  @MockitoBean private de.vera.next.annex.Annexes annexes;

  // 049: offering mandates needs a renewed login.
  @MockitoBean private de.vera.next.identity.RecentReauthentication reauthentication;

  private final UserId owner = UserId.random();
  private final SecureRandom random = new SecureRandom();

  /**
   * Connects the module to the test database.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Empties the database, logs in a trusted person and lets the fake encryption work. */
  @BeforeEach
  void setUp() {
    MongoTestSupport.resetDatabase();
    logIn(Authorities.TRUSTED_PERSON_ROLE, Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);
    when(clearanceLimit.clearanceMaxPercent()).thenReturn(new java.math.BigDecimal(15));
    when(mandateLimits.maxPositions()).thenReturn(5000);
    when(mandateLimits.firstMandateNumber()).thenReturn(30000);
    when(trustedPersonContact.complete(org.mockito.ArgumentMatchers.any())).thenReturn(true);
    when(trustedPersonContact.contact(org.mockito.ArgumentMatchers.any()))
        .thenReturn(
            java.util.Optional.of(
                new de.vera.next.trustedperson.TrustedPersonLine("Test", "0911 1", null, null)));
    when(singleItemRules.today())
        .thenReturn(de.vera.next.organisation.SingleItemRuleValues.DEFAULT);
    when(singleItemRules.validOn(org.mockito.ArgumentMatchers.any()))
        .thenReturn(java.util.Optional.of(de.vera.next.organisation.SingleItemRuleValues.DEFAULT));
    when(protector.newDataKey())
        .thenAnswer(call -> {
          byte[] key = new byte[16];
          random.nextBytes(key);
          return WrappedDataKey.of(key);
        });
    doAnswer(call -> ((byte[]) call.getArgument(0)).clone())
        .when(protector)
        .encrypt(any(), any(), any());
    doAnswer(call -> ((byte[]) call.getArgument(0)).clone())
        .when(protector)
        .decrypt(any(), any(), any());
  }

  /** Removes the login. */
  @AfterEach
  void logOut() {
    SecurityContextHolder.clearContext();
  }

  /**
   * Sets the login of the test person.
   *
   * @param authorities the granted authorities
   */
  private void logIn(String... authorities) {
    AuthenticatedUser principal = () -> owner;
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                principal, null, AuthorityUtils.createAuthorityList(authorities)));
  }

  /** The creation counts the use, logs the change and records the read before returning. */
  @Test
  @DisplayName("Anlage: Mengenbegrenzung, Änderungsprotokoll und Lesezugriff vor der Ausgabe")
  void createsThroughPublishedServices() {
    Creation creation = service.create(UUID.randomUUID(), MandateTestData.valid());

    String id = creation.mandate().document().id();
    assertThat(creation.created()).isTrue();
    assertThat(creation.mandate().document().ownerId()).isEqualTo(owner);
    InOrder order = inOrder(limiter, changeLog, events);
    order.verify(limiter).requireAvailable(owner, UsageKind.MANDATE_CREATE);
    order.verify(limiter).consume(owner, UsageKind.MANDATE_CREATE);
    order
        .verify(changeLog)
        .record(
            argThat((ChangeRecord record) ->
                record.action() == ChangeAction.CREATED
                    && record.subjectId().equals(id)
                    && record.actor().userId() != null
                    && record.actor().userId().equals(owner)
                    && record.hasValues()));
    order
        .verify(events)
        .record(
            argThat(event ->
                event.type() == SecurityEventType.MANDATE_READ
                    && event.subjectIds().equals(List.of(id))));
  }

  /** Each mandate has its own data key (research R20). */
  @Test
  @DisplayName("je Mandat ein eigener Datenschlüssel")
  void ownDataKeyPerMandate() {
    List<WrappedDataKey> keys = new ArrayList<>();
    for (int i = 0; i < 2; i++) {
      keys.add(
          service
              .create(UUID.randomUUID(), MandateTestData.valid())
              .mandate()
              .document()
              .dataKey());
    }

    assertThat(keys.get(0)).isNotEqualTo(keys.get(1));
    verify(protector, org.mockito.Mockito.times(2)).newDataKey();
  }

  /** Without a recorded read no data leaves the service (FR-045). */
  @Test
  @DisplayName("ohne Protokolleintrag des Lesezugriffs keine Ausgabe")
  void noOutputWithoutReadEvent() {
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_READ, new IllegalStateException("down")))
        .when(events)
        .record(any());

    assertThatThrownBy(() -> service.create(UUID.randomUUID(), MandateTestData.valid()))
        .isInstanceOf(SecurityEventNotRecordedException.class);
  }

  /** Without change log entry no mandate is stored (FR-034). */
  @Test
  @DisplayName("ohne Eintrag im Änderungsprotokoll keine Anlage")
  void noMandateWithoutChangeLog() {
    doThrow(new IllegalStateException("change log down")).when(changeLog).record(any());

    assertThatThrownBy(() -> service.create(UUID.randomUUID(), MandateTestData.valid()))
        .isInstanceOf(IllegalStateException.class);

    assertThat(mongo.getCollection("mandates").countDocuments(new Document())).isZero();
    verify(events, never()).record(any());
  }

  /** List and view count the read and record it before returning (FR-045, FR-056). */
  @Test
  @DisplayName("Liste und Ansicht: Mengenbegrenzung und Lesezugriff vor der Ausgabe")
  void readsThroughPublishedServices() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();

    mandateList.count(owner);
    ListPage listing =
        mandateList.list(owner, new ListRequest.Input(null, null, null, null, null, null));
    MandateView view = service.get(id);

    assertThat(listing.items()).extracting(ListEntry::id).containsExactly(id);
    assertThat(view.stored().content().policyholder().displayName())
        .isEqualTo(MandateTestData.NAME);
    verify(limiter).consume(owner, UsageKind.MANDATE_LIST);
    verify(limiter).consume(owner, UsageKind.MANDATE_READ);
    verify(events)
        .record(
            argThat(event ->
                event.type() == SecurityEventType.MANDATE_LIST_READ
                    && event.subjectIds().equals(List.of(id))));
  }

  /** A foreign mandate is not found and the attempt is recorded (FR-013). */
  @Test
  @DisplayName("fremdes Mandat: nicht zugänglich und protokolliert")
  void foreignMandateNotAccessible() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();
    AuthenticatedUser other = UserId::random;
    SecurityContextHolder.getContext()
        .setAuthentication(
            UsernamePasswordAuthenticationToken.authenticated(
                other,
                null,
                AuthorityUtils.createAuthorityList(
                    Authorities.TRUSTED_PERSON_ROLE,
                    Authorities.PASSWORD_FACTOR,
                    Authorities.PASSKEY_FACTOR)));

    assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotAccessibleException.class);
    verify(events)
        .record(argThat(event -> event.type() == SecurityEventType.MANDATE_NOT_ACCESSIBLE));
  }

  /** A change counts the use and is logged; without log entry nothing changes (FR-034). */
  @Test
  @DisplayName("Änderung: Mengenbegrenzung und Protokoll; ohne Eintrag keine Änderung")
  void updatesThroughPublishedServices() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();
    de.vera.next.mandate.internal.web.MandateInput v = MandateTestData.valid();
    de.vera.next.mandate.internal.web.MandateInput changed =
        new de.vera.next.mandate.internal.web.MandateInput(
            new de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput(
                null, null, "Neuer Name", v.policyholder().contact()),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            v.validFrom(),
            v.memberSince(),
            v.publicNote(),
            v.internalNote(),
            v.vatDeductible(),
            v.insuredSums());
    doThrow(new IllegalStateException("change log down"))
        .when(changeLog)
        .record(argThat((ChangeRecord record) -> record.action() == ChangeAction.UPDATED));

    assertThatThrownBy(() -> service.update(id, 0, changed))
        .isInstanceOf(IllegalStateException.class);
    assertThat(service.get(id).document().version()).isZero();

    org.mockito.Mockito.reset(changeLog);
    MandateView view = service.update(id, 0, changed);

    assertThat(view.document().version()).isEqualTo(1);
    verify(limiter, org.mockito.Mockito.atLeastOnce()).consume(owner, UsageKind.MANDATE_CHANGE);
    verify(changeLog)
        .record(
            argThat((ChangeRecord record) ->
                record.action() == ChangeAction.UPDATED
                    && record.fieldNames().equals(List.of("policyholder.lastName"))));
  }

  /**
   * Buildings and the order of the household contents go through the published services of the
   * module: use counted, change logged with the building values, content encrypted (016 FR-012;
   * tasks.md T048).
   */
  @Test
  @DisplayName("Gebäude und Reihenfolge im Hausrat: Mengenbegrenzung, Protokoll, Verschlüsselung")
  void buildingsThroughPublishedServices() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();
    org.mockito.Mockito.reset(changeLog);

    MandateView added = buildings.add(id, 0, new BuildingInput("Altenteil"));
    String second = added.stored().content().buildings().get(1).id();
    String first = added.stored().content().buildings().get(0).id();
    MandateView reordered =
        householdOrder.reorder(
            id,
            1,
            new HouseholdOrderInput(
                List.of(
                    new HouseholdOrderInput.BuildingRooms(second, List.of()),
                    new HouseholdOrderInput.BuildingRooms(first, List.of()))));
    MandateView removed = buildings.remove(id, first, 2, false);

    assertThat(reordered.stored().content().buildings().get(0).id()).isEqualTo(second);
    assertThat(removed.stored().content().buildings()).hasSize(1);
    assertThat(removed.document().version()).isEqualTo(3);
    verify(limiter, org.mockito.Mockito.times(3)).consume(owner, UsageKind.POSITION_CHANGE);
    verify(changeLog)
        .record(
            argThat((ChangeRecord record) ->
                record.action() == ChangeAction.UPDATED
                    && record.fieldNames().contains("buildings." + second + ".name")));
    verify(protector, org.mockito.Mockito.atLeast(3)).encrypt(any(), any(), any());
  }

  /** Termination and revocation count the use and are logged (FR-033, FR-034). */
  @Test
  @DisplayName("Kündigung und Rücknahme: Mengenbegrenzung und Protokoll")
  void terminatesThroughPublishedServices() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();

    MandateView terminated =
        terminations.terminate(
            id,
            0,
            new MandateTerminations.Confirmed(
                de.vera.next.mandate.internal.Termination.Kind.ORDINARY,
                "2026-03-01",
                null,
                false));
    MandateView revoked = terminations.revoke(id, 1, "2026-03-02");

    assertThat(terminated.document().termination()).isNotNull();
    assertThat(revoked.document().termination()).isNull();
    verify(limiter, org.mockito.Mockito.times(2)).consume(owner, UsageKind.MANDATE_CHANGE);
    verify(changeLog)
        .record(argThat((ChangeRecord record) -> record.action() == ChangeAction.TERMINATED));
    verify(changeLog)
        .record(
            argThat((ChangeRecord record) -> record.action() == ChangeAction.TERMINATION_REVOKED));
  }

  /** A deletion counts the use and is logged without values (FR-067). */
  @Test
  @DisplayName("Löschung als Fehlanlage: Mengenbegrenzung, Protokoll ohne Werte")
  void deletesThroughPublishedServices() {
    String id =
        service.create(UUID.randomUUID(), MandateTestData.valid()).mandate().document().id();

    service.deleteErroneous(id, 0);

    verify(limiter).consume(owner, UsageKind.MANDATE_CHANGE);
    verify(changeLog)
        .record(
            argThat((ChangeRecord record) ->
                record.action() == ChangeAction.DELETED
                    && !record.hasValues()
                    && record.valueKey() == null
                    && record.fieldNames().contains("policyholder.lastName")));
    assertThatThrownBy(() -> service.get(id)).isInstanceOf(ResourceNotAccessibleException.class);
  }

  /** The service checks role and factors itself (contracts/modules.md). */
  @Test
  @DisplayName("ohne Rolle oder zweiten Faktor verweigert der Service")
  void serviceChecksCaller() {
    logIn(Authorities.TRUSTED_PERSON_ROLE, Authorities.PASSWORD_FACTOR);

    assertThatThrownBy(() -> service.create(UUID.randomUUID(), MandateTestData.valid()))
        .isInstanceOf(AccessDeniedException.class);

    logIn(Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR);
    assertThatThrownBy(() -> service.create(UUID.randomUUID(), MandateTestData.valid()))
        .isInstanceOf(AccessDeniedException.class);

    SecurityContextHolder.clearContext();
    assertThatThrownBy(() -> service.create(UUID.randomUUID(), MandateTestData.valid()))
        .isInstanceOf(AccessDeniedException.class);

    verify(limiter, never()).requireAvailable(any(), any());
    assertThat(mongo.getCollection("sequences").countDocuments(new Document())).isZero();
  }
}
