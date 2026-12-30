package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.mandate.MandateIntegrationSupport.TrustedPerson;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.ResetSessionSupport;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Login step and role × operation for all operations of contracts/openapi.yaml, CSRF protection and
 * hostile input (001 tasks.md T106, 002 tasks.md T014; FR-001, FR-010, FR-022, FR-042; 002 FR-001,
 * FR-014, FR-020, FR-023, research R7; threats T5, T8, T14 of 001 plan.md, T-A3 to T-A5 of 002
 * plan.md; 003 tasks.md T012, FR-001, FR-006, FR-008, FR-011, research R6, R8, threat T-K11;
 * Constitution VII).
 *
 * <p>Each operation is allowed in a fixed set of contexts (login step, and for complete logins the
 * roles); in every other context it is answered with 401 or 403 without change. Partial login steps
 * and pending accounts have no role, so these rows also cover requests without a role. Sessions of
 * locked accounts and of accounts waiting for a reset end with their next request, so after a
 * complete login they are anonymous (003 FR-006, FR-011).
 */
class AuthorizationMatrixIT extends MandateIntegrationTest {

  @Autowired private InvitationRepository invitations;

  @Autowired private InvitationCodes codes;

  @Autowired private MongoIndexedSessionRepository sessions;

  @Autowired private AccountRepository accounts;

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Codes of a denial by login step, role or missing renewed login. */
  private static final Set<String> DENIALS =
      Set.of("UNAUTHORIZED", "FORBIDDEN", "WRONG_LOGIN_STEP", "REAUTHENTICATION_REQUIRED");

  /** Codes that show the request did not pass the login step check. */
  private static final Set<String> STEP_DENIALS =
      Set.of("UNAUTHORIZED", "FORBIDDEN", "WRONG_LOGIN_STEP");

  /** An offer whose recipient does not exist, so an allowed request changes nothing (049). */
  private static final String OFFER_BODY =
      "{\"to\":\"" + UUID.randomUUID() + "\",\"reason\":\"OTHER\",\"mandateIds\":[]}";

  /** An invented mandate ID. */
  private static final String MANDATE = "AAAAAAAAAAAAAAAAAAAAAA";

  /**
   * Contexts of a request: login steps of contracts/openapi.yaml: AuthState, a complete login split
   * by roles.
   */
  private enum Step {
    ANONYMOUS("ANONYMOUS"),
    PASSWORD_CHANGE("PASSWORD_CHANGE"),
    PASSKEY_ENROLLMENT("PASSKEY_ENROLLMENT"),
    SECOND_FACTOR("SECOND_FACTOR"),
    REGISTRATION_PASSWORD("REGISTRATION_PASSWORD"),
    REGISTRATION_PASSKEY("REGISTRATION_PASSKEY"),
    AWAITING_APPROVAL("AWAITING_APPROVAL"),
    AUTHENTICATED("AUTHENTICATED"),
    ADMINISTRATOR("AUTHENTICATED"),
    BOTH_ROLES("AUTHENTICATED"),
    EXPORTER("AUTHENTICATED"),
    DIRECT_DEBITOR("AUTHENTICATED"),
    OFFICE_MANAGER("AUTHENTICATED"),
    OFFICE_CLERK("AUTHENTICATED"),
    RESET_PASSWORD("RESET_PASSWORD"),
    RESET_PASSKEY("RESET_PASSKEY"),
    LOCKED_SECOND_FACTOR("SECOND_FACTOR"),
    LOCKED_TRUSTED("ANONYMOUS"),
    LOCKED_ADMINISTRATOR("ANONYMOUS"),
    LOCKED_BOTH_ROLES("ANONYMOUS"),
    RESET_PENDING("ANONYMOUS");

    private final String loginStep;

    /**
     * Binds the context to the login step the server reports.
     *
     * @param loginStep the step of AuthState
     */
    Step(String loginStep) {
      this.loginStep = loginStep;
    }
  }

  /**
   * Requests without a login: anonymous, and complete logins of locked accounts or accounts waiting
   * for a reset, whose sessions end with the request (003 FR-006, FR-011).
   */
  private static final Set<Step> ANONYMOUS =
      EnumSet.of(
          Step.ANONYMOUS,
          Step.LOCKED_TRUSTED,
          Step.LOCKED_ADMINISTRATOR,
          Step.LOCKED_BOTH_ROLES,
          Step.RESET_PENDING);

  /** Password accepted, second factor missing; also for locked accounts (003 research R8). */
  private static final Set<Step> SECOND_FACTOR =
      EnumSet.of(Step.SECOND_FACTOR, Step.LOCKED_SECOND_FACTOR);

  /** Complete logins of any role, without pending accounts (003 contracts/openapi.yaml). */
  private static final Set<Step> COMPLETE =
      EnumSet.of(
          Step.AUTHENTICATED,
          Step.ADMINISTRATOR,
          Step.BOTH_ROLES,
          Step.EXPORTER,
          Step.DIRECT_DEBITOR,
          Step.OFFICE_MANAGER,
          Step.OFFICE_CLERK);

  /** Both steps of a reset of the own access (003 research R6). */
  private static final Set<Step> RESET = EnumSet.of(Step.RESET_PASSWORD, Step.RESET_PASSKEY);

  /** Complete logins of trusted persons, with or without the role of an administrator. */
  private static final Set<Step> TRUSTED = EnumSet.of(Step.AUTHENTICATED, Step.BOTH_ROLES);

  /** Complete logins of administrators. */
  private static final Set<Step> ADMINS = EnumSet.of(Step.ADMINISTRATOR, Step.BOTH_ROLES);

  /** Complete logins with the role „Export“ (005 FR-001); administrators alone are not enough. */
  private static final Set<Step> EXPORTERS = EnumSet.of(Step.EXPORTER);

  /**
   * Complete logins with the role „Lastschrift“ (009 FR-002); administrators alone are not enough.
   */
  private static final Set<Step> DIRECT_DEBITORS = EnumSet.of(Step.DIRECT_DEBITOR);

  /** Complete logins with a role of the office (046 FR-002); administrators are not enough. */
  private static final Set<Step> OFFICE = EnumSet.of(Step.OFFICE_MANAGER, Step.OFFICE_CLERK);

  /** Complete logins that may process notices (046 FR-001); the clerk only reads. */
  private static final Set<Step> OFFICE_MANAGERS = EnumSet.of(Step.OFFICE_MANAGER);

  /** Complete logins that decide on proposals for templates (048 FR-005); never the clerk. */
  private static final Set<Step> DECIDERS =
      EnumSet.of(Step.OFFICE_MANAGER, Step.ADMINISTRATOR, Step.BOTH_ROLES);

  /** Who hands over the mandates of a locked account (049 FR-013, FR-014). */
  private static final Set<Step> ABSENCE_STAFF =
      EnumSet.of(Step.OFFICE_MANAGER, Step.ADMINISTRATOR, Step.BOTH_ROLES);

  /** Complete logins of any role and pending accounts: management of the own access. */
  private static final Set<Step> OWN_ACCESS =
      EnumSet.of(
          Step.AUTHENTICATED,
          Step.ADMINISTRATOR,
          Step.BOTH_ROLES,
          Step.EXPORTER,
          Step.DIRECT_DEBITOR,
          Step.OFFICE_MANAGER,
          Step.OFFICE_CLERK,
          Step.AWAITING_APPROVAL);

  /** Passkey and recovery codes of the initial setup, the account creation and a reset. */
  private static final Set<Step> ENROLLMENT =
      EnumSet.of(Step.PASSKEY_ENROLLMENT, Step.REGISTRATION_PASSKEY, Step.RESET_PASSKEY);

  /** A choice of a contribution file (009). */
  private static final String CONTRIBUTION_CHOICE =
      "{\"referenceDate\":\"2026-11-29\",\"formatVersion\":\"pain.008.001.08\","
          + "\"dueDate\":\"2026-12-01\",\"confirmRepeat\":false,"
          + "\"expected\":{\"debitCount\":0,\"debitSum\":\"0.00\",\"listCount\":0,"
          + "\"listSum\":\"0.00\"}}";

  /** An invented ID of an account or code. */
  private static final String SOME_ID = "6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11";

  /** More characters than any text field takes; the text of an annex takes 20,000 (041). */
  private static final int OVERLONG = 20_001;

  /** The operations with a valid body and their contexts; null means every context. */
  private static final List<Operation> OPERATIONS =
      List.of(
          new Operation("getSession", HttpMethod.GET, "/api/auth/session", null, null),
          new Operation(
              "login",
              HttpMethod.POST,
              "/api/auth/login",
              "{\"username\":\"unbekannt\",\"password\":\"falsch\"}",
              null),
          new Operation(
              "setInitialPassword",
              HttpMethod.POST,
              "/api/auth/initial-password",
              "{\"newPassword\":\"zu kurz\"}",
              EnumSet.of(Step.PASSWORD_CHANGE)),
          new Operation(
              "createInitialRecoveryCodes",
              HttpMethod.POST,
              "/api/auth/recovery-codes",
              null,
              ENROLLMENT),
          new Operation(
              "acknowledgeRecoveryCodes",
              HttpMethod.POST,
              "/api/auth/recovery-codes/acknowledge",
              null,
              ENROLLMENT),
          new Operation(
              "useRecoveryCode",
              HttpMethod.POST,
              "/api/auth/recovery-code",
              "{\"recoveryCode\":\"AAAAAAAAAAAAAAAAAAAAAAAAAA\"}",
              SECOND_FACTOR),
          new Operation("logout", HttpMethod.POST, "/api/auth/logout", null, null),
          new Operation(
              "reauthenticate",
              HttpMethod.POST,
              "/api/account/reauthentication",
              "{\"password\":\"falsch\"}",
              OWN_ACCESS),
          new Operation(
              "changePassword",
              HttpMethod.PUT,
              "/api/account/password",
              "{\"currentPassword\":\"a\",\"newPassword\":\"ein neues langes Passwort\"}",
              OWN_ACCESS),
          new Operation("listPasskeys", HttpMethod.GET, "/api/account/passkeys", null, OWN_ACCESS),
          new Operation(
              "regenerateRecoveryCodes",
              HttpMethod.POST,
              "/api/account/recovery-codes",
              null,
              OWN_ACCESS),
          new Operation("listSessions", HttpMethod.GET, "/api/account/sessions", null, OWN_ACCESS),
          new Operation(
              "terminateSession",
              HttpMethod.DELETE,
              "/api/account/sessions/" + MANDATE,
              null,
              OWN_ACCESS),
          new Operation(
              "terminateOtherSessions",
              HttpMethod.POST,
              "/api/account/sessions/terminate-others",
              null,
              OWN_ACCESS),
          new Operation(
              "passkeyAssertionOptions",
              HttpMethod.POST,
              "/webauthn/authenticate/options",
              null,
              SECOND_FACTOR),
          new Operation("passkeyLogin", HttpMethod.POST, "/login/webauthn", "{}", SECOND_FACTOR),
          new Operation(
              "passkeyCreationOptions",
              HttpMethod.POST,
              "/webauthn/register/options",
              null,
              ENROLLMENT),
          new Operation("registerPasskey", HttpMethod.POST, "/webauthn/register", "{}", ENROLLMENT),
          new Operation(
              "removePasskey", HttpMethod.DELETE, "/webauthn/register/AAAA", null, OWN_ACCESS),
          new Operation(
              "listMandates",
              HttpMethod.POST,
              "/api/mandates/list",
              "{\"query\":\"huber\"}",
              TRUSTED),
          new Operation("createMandate", HttpMethod.POST, "/api/mandates", creation(), TRUSTED),
          new Operation("getMandate", HttpMethod.GET, "/api/mandates/" + MANDATE, null, TRUSTED),
          new Operation(
              "updateMandate", HttpMethod.PUT, "/api/mandates/" + MANDATE, update(), TRUSTED),
          new Operation(
              "previewTermination",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/preview",
              "{\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}",
              TRUSTED),
          new Operation(
              "terminateMandate",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination",
              "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}",
              TRUSTED),
          new Operation(
              "revokeTermination",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/revocation",
              "{\"version\":0,\"receivedOn\":\"2026-04-02\"}",
              TRUSTED),
          new Operation(
              "removeErroneousTermination",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/error",
              "{\"version\":0,\"confirmed\":true}",
              TRUSTED),
          new Operation(
              "undoErroneousRevocation",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/revocation/error",
              "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false}",
              TRUSTED),
          new Operation(
              "getLetter",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/terminations/1/letters/termination",
              null,
              TRUSTED),
          new Operation(
              "storeLetter",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/terminations/1/letters/termination?version=0",
              null,
              TRUSTED),
          new Operation(
              "deleteLetter",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/terminations/1/letters/termination?version=0",
              null,
              TRUSTED),
          new Operation(
              "listSignedDocuments",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/documents",
              null,
              TRUSTED),
          new Operation(
              "storeSignedDocument",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/documents",
              null,
              TRUSTED),
          new Operation(
              "getSignedDocument",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/documents/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              TRUSTED),
          new Operation(
              "deleteSignedDocument",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/documents/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              TRUSTED),
          new Operation(
              "revokeDirectDebit",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/direct-debit/revocation",
              "{\"version\":0,\"confirmed\":true}",
              TRUSTED),
          new Operation(
              "changePolicyholder",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/policyholder-change",
              "{\"version\":0}",
              TRUSTED),
          new Operation(
              "withdrawPolicyholderChange",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/policyholder-change/withdrawal",
              "{\"version\":0,\"confirmed\":true}",
              TRUSTED),
          new Operation(
              "getZeroVersionOptions",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/zero-version",
              null,
              TRUSTED),
          new Operation(
              "setMandateToZero",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/zero-version",
              "{\"version\":0,\"confirmed\":true,\"validFrom\":\"2026-12-01\"}",
              TRUSTED),
          new Operation(
              "getHandoverCorrection",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/handover/correction",
              null,
              TRUSTED),
          new Operation(
              "correctHandover",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/handover/correction",
              "{\"version\":0,\"confirmed\":true,\"documentsHandedOverOn\":\"2026-11-29\","
                  + "\"reason\":\"Tippfehler\"}",
              TRUSTED),
          new Operation("listDueReviews", HttpMethod.GET, "/api/mandates/reviews", null, TRUSTED),
          new Operation(
              "countDueReviews", HttpMethod.GET, "/api/mandates/reviews/count", null, TRUSTED),
          new Operation(
              "getSumReview",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/review",
              null,
              TRUSTED),
          new Operation(
              "confirmSumReview",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/review",
              "{\"version\":0,\"confirmed\":true,\"note\":\"besprochen\"}",
              TRUSTED),
          new Operation(
              "listVersions",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions",
              null,
              TRUSTED),
          new Operation(
              "openVersion",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/versions",
              "{\"version\":0}",
              TRUSTED),
          new Operation(
              "closeVersion",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/versions/open/close",
              "{\"version\":0,\"documentsHandedOverOn\":\"2026-11-29\"}",
              TRUSTED),
          new Operation(
              "discardVersion",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/versions/open/discard",
              "{\"version\":0}",
              TRUSTED),
          new Operation(
              "resetVersionItem",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/versions/open/reset",
              "{\"version\":0,\"kind\":\"POSITION\",\"itemId\":\"" + MANDATE + "\"}",
              TRUSTED),
          new Operation(
              "getVersion",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions/1",
              null,
              TRUSTED),
          new Operation(
              "getVersionDocument",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions/1/document",
              null,
              TRUSTED),
          new Operation(
              "getVersionOutput",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions/1/output?kind=PRINT&profile=single",
              null,
              TRUSTED),
          new Operation(
              "getVersionOutputDocument",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions/1/output/PRIVACY_NOTICE",
              null,
              TRUSTED),
          new Operation(
              "getContributionFloors",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/versions/open/contribution-floors",
              null,
              TRUSTED),
          new Operation(
              "getVersionHistory",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/history",
              null,
              TRUSTED),
          new Operation(
              "deleteErroneousMandate",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/deletion",
              "{\"version\":0,\"confirmed\":true}",
              TRUSTED),
          new Operation(
              "recordObjection",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/objection",
              "{\"version\":0,\"confirmed\":true,\"receivedOn\":\"2026-11-25\"}",
              TRUSTED),
          new Operation(
              "createPosition",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/positions",
              "{\"version\":0,\"position\":{\"title\":\"Mähwerk\",\"kind\":\"GENERAL\","
                  + "\"insuredSum\":\"deadStock\",\"amount\":\"1\"}}",
              TRUSTED),
          new Operation(
              "updatePosition",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/positions/" + MANDATE,
              "{\"version\":0,\"position\":{\"title\":\"Mähwerk\",\"kind\":\"GENERAL\","
                  + "\"insuredSum\":\"deadStock\",\"amount\":\"1\"}}",
              TRUSTED),
          new Operation(
              "deletePosition",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/positions/" + MANDATE + "?version=0",
              null,
              TRUSTED),
          new Operation(
              "createPositionGroup",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/position-groups",
              "{\"version\":0,\"group\":{\"insuredSum\":\"householdContents\","
                  + "\"kind\":\"KITCHEN\",\"name\":\"Küche\"}}",
              TRUSTED),
          new Operation(
              "updatePositionGroup",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/position-groups/" + MANDATE,
              "{\"version\":0,\"group\":{\"insuredSum\":\"householdContents\","
                  + "\"kind\":\"KITCHEN\",\"name\":\"Küche\"}}",
              TRUSTED),
          new Operation(
              "deletePositionGroup",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/position-groups/" + MANDATE + "?version=0",
              null,
              TRUSTED),
          new Operation(
              "createBuilding",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/buildings",
              "{\"version\":0,\"building\":{\"name\":\"Altenteil\"}}",
              TRUSTED),
          new Operation(
              "updateBuilding",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/buildings/" + MANDATE,
              "{\"version\":0,\"building\":{\"name\":\"Altenteil\"}}",
              TRUSTED),
          new Operation(
              "deleteBuilding",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/buildings/" + MANDATE + "?version=0",
              null,
              TRUSTED),
          new Operation(
              "reorderHousehold",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/household-order",
              "{\"version\":0,\"order\":{\"buildings\":[{\"buildingId\":\""
                  + MANDATE
                  + "\",\"roomIds\":[]}]}}",
              TRUSTED),
          new Operation(
              "getPositionPhoto",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/positions/" + MANDATE + "/photo",
              null,
              TRUSTED),
          new Operation(
              "uploadPositionPhoto",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE + "/positions/" + MANDATE + "/photo?version=0",
              null,
              TRUSTED),
          new Operation(
              "deletePositionPhoto",
              HttpMethod.DELETE,
              "/api/mandates/" + MANDATE + "/positions/" + MANDATE + "/photo?version=0",
              null,
              TRUSTED),
          new Operation(
              "redeemInvitation",
              HttpMethod.POST,
              "/api/registration/invitation",
              "{\"code\":\"AAAA-AAAA-AAAA\"}",
              ANONYMOUS),
          new Operation(
              "setRegistrationPassword",
              HttpMethod.POST,
              "/api/registration/password",
              "{\"newPassword\":\"zu kurz\"}",
              EnumSet.of(Step.REGISTRATION_PASSWORD)),
          new Operation(
              "abortRegistration",
              HttpMethod.DELETE,
              "/api/registration",
              null,
              EnumSet.of(Step.REGISTRATION_PASSWORD, Step.REGISTRATION_PASSKEY)),
          new Operation(
              "listOpenInvitations", HttpMethod.GET, "/api/admin/invitations", null, ADMINS),
          new Operation(
              "createInvitation",
              HttpMethod.POST,
              "/api/admin/invitations",
              "{\"note\":\"Bezirk Nord\"}",
              ADMINS),
          new Operation(
              "revokeInvitation",
              HttpMethod.POST,
              "/api/admin/invitations/" + SOME_ID + "/revocation",
              null,
              ADMINS),
          new Operation(
              "listPendingAccounts", HttpMethod.GET, "/api/admin/pending-accounts", null, ADMINS),
          new Operation(
              "approveAccount",
              HttpMethod.POST,
              "/api/admin/pending-accounts/" + SOME_ID + "/approval",
              null,
              ADMINS),
          new Operation(
              "rejectAccount",
              HttpMethod.POST,
              "/api/admin/pending-accounts/" + SOME_ID + "/rejection",
              null,
              ADMINS),
          new Operation("listAccounts", HttpMethod.GET, "/api/admin/accounts", null, ADMINS),
          new Operation(
              "changeRoles",
              HttpMethod.PUT,
              "/api/admin/accounts/" + SOME_ID + "/roles",
              "{\"roles\":[\"TRUSTED_PERSON\"]}",
              ADMINS),
          new Operation(
              "redeemResetCode",
              HttpMethod.POST,
              "/api/reset/code",
              "{\"username\":\"unbekannt\",\"code\":\"AAAA-AAAA-AAAA\"}",
              ANONYMOUS),
          new Operation(
              "setResetPassword",
              HttpMethod.POST,
              "/api/reset/password",
              "{\"newPassword\":\"zu kurz\"}",
              EnumSet.of(Step.RESET_PASSWORD)),
          new Operation("abortReset", HttpMethod.DELETE, "/api/reset", null, RESET),
          new Operation(
              "acknowledgeNotice",
              HttpMethod.POST,
              "/api/account/notice/acknowledgement",
              null,
              COMPLETE),
          new Operation(
              "getAccessHistory", HttpMethod.GET, "/api/account/access-history", null, OWN_ACCESS),
          new Operation(
              "lockAccount",
              HttpMethod.POST,
              "/api/admin/accounts/" + SOME_ID + "/lock",
              "{\"note\":\"Verdacht\"}",
              ADMINS),
          new Operation(
              "unlockAccount",
              HttpMethod.POST,
              "/api/admin/accounts/" + SOME_ID + "/unlock",
              null,
              ADMINS),
          new Operation(
              "createResetCode",
              HttpMethod.POST,
              "/api/admin/accounts/" + SOME_ID + "/reset-code",
              null,
              ADMINS),
          new Operation(
              "revokeResetCode",
              HttpMethod.POST,
              "/api/admin/accounts/" + SOME_ID + "/reset-code/revocation",
              null,
              ADMINS),
          new Operation(
              "getRetentionOverview", HttpMethod.GET, "/api/admin/retention", null, ADMINS),
          new Operation(
              "setDeletionHold",
              HttpMethod.POST,
              "/api/admin/retention/holds",
              "{\"scope\":\"MANDATE\",\"mandateNumber\":12345,"
                  + "\"reasonKind\":\"TAX_AUDIT\",\"note\":\"Matrix\"}",
              ADMINS),
          new Operation(
              "requestHoldLift",
              HttpMethod.POST,
              "/api/admin/retention/holds/M-12345/lift",
              null,
              ADMINS),
          new Operation(
              "revokeHoldLift",
              HttpMethod.DELETE,
              "/api/admin/retention/holds/M-12345/lift",
              null,
              ADMINS),
          new Operation(
              "approveRetentionRun",
              HttpMethod.POST,
              "/api/admin/retention/approvals/" + SOME_ID,
              null,
              ADMINS),
          new Operation(
              "confirmRestoreHolds",
              HttpMethod.POST,
              "/api/admin/retention/restore/confirmation",
              null,
              ADMINS),
          new Operation("getOrganisation", HttpMethod.GET, "/api/organisation", null, null),
          new Operation("getBankDirectory", HttpMethod.GET, "/api/bank-directory", null, TRUSTED),
          new Operation(
              "getBankDirectoryNotices",
              HttpMethod.GET,
              "/api/admin/bank-directory/notices",
              null,
              ADMINS),
          new Operation(
              "reviewBankDirectoryNotices",
              HttpMethod.POST,
              "/api/admin/bank-directory/notices/review",
              "{\"upTo\":\"0123456789abcdef01234567\"}",
              ADMINS),
          new Operation(
              "getVatRates", HttpMethod.GET, "/api/organisation/vat-rates", null, TRUSTED),
          new Operation(
              "getAdminVatRates",
              HttpMethod.GET,
              "/api/admin/organisation/vat-rates",
              null,
              ADMINS),
          new Operation(
              "changeVatRates",
              HttpMethod.PUT,
              "/api/admin/organisation/vat-rates",
              "{\"version\":0,\"kinds\":[{\"label\":\"Satz\",\"preselected\":true,"
                  + "\"periods\":[{\"rate\":\"19\",\"validFrom\":\"2021-01-01\"}]}]}",
              ADMINS),
          new Operation(
              "getAdminHandoverRules",
              HttpMethod.GET,
              "/api/admin/organisation/handover-rules",
              null,
              ADMINS),
          new Operation(
              "changeHandoverRules",
              HttpMethod.PUT,
              "/api/admin/organisation/handover-rules",
              "{\"version\":0,\"periods\":[{\"validFrom\":\"1900-01-01\",\"days\":30}]}",
              ADMINS),
          new Operation(
              "getAdminSumReviewRules",
              HttpMethod.GET,
              "/api/admin/organisation/review-rules",
              null,
              ADMINS),
          new Operation(
              "changeSumReviewRules",
              HttpMethod.PUT,
              "/api/admin/organisation/review-rules",
              "{\"version\":0,\"periods\":[{\"validFrom\":\"1900-01-01\",\"years\":5,\"yearsAfterReview\":1,"
                  + "\"harvestDeviationPercent\":20}]}",
              ADMINS),
          new Operation(
              "getAdminAcquirerTerminationRules",
              HttpMethod.GET,
              "/api/admin/organisation/acquirer-termination-rules",
              null,
              ADMINS),
          new Operation(
              "changeAcquirerTerminationRules",
              HttpMethod.PUT,
              "/api/admin/organisation/acquirer-termination-rules",
              "{\"version\":0,\"periods\":[{\"validFrom\":\"1900-01-01\",\"months\":2}]}",
              ADMINS),
          new Operation("getFaq", HttpMethod.GET, "/api/organisation/faq", null, TRUSTED),
          new Operation(
              "getLicenceNumber", HttpMethod.GET, "/api/admin/organisation/licence", null, ADMINS),
          new Operation(
              "changeLicenceNumber",
              HttpMethod.PUT,
              "/api/admin/organisation/licence",
              "{}",
              ADMINS),
          new Operation("getAdminFaq", HttpMethod.GET, "/api/admin/organisation/faq", null, ADMINS),
          new Operation(
              "changeFaq",
              HttpMethod.PUT,
              "/api/admin/organisation/faq",
              "{\"version\":0,\"entries\":[]}",
              ADMINS),
          new Operation("getAnnexTexts", HttpMethod.GET, "/api/admin/annexes", null, ADMINS),
          new Operation(
              "getAnnexTextVersion",
              HttpMethod.GET,
              "/api/admin/annexes/PRIVACY_NOTICE/versions/1",
              null,
              ADMINS),
          new Operation(
              "publishAnnexText",
              HttpMethod.POST,
              "/api/admin/annexes/PRIVACY_NOTICE/versions",
              "{\"version\":0,\"text\":\"x\"}",
              ADMINS),
          new Operation(
              "createAnnexSample",
              HttpMethod.POST,
              "/api/admin/annexes/PRIVACY_NOTICE/sample",
              "{\"text\":\"x\"}",
              ADMINS),
          new Operation(
              "getSumLimits", HttpMethod.GET, "/api/organisation/sum-limits", null, TRUSTED),
          new Operation(
              "getReferenceValues", HttpMethod.GET, "/api/reference-values", null, TRUSTED),
          new Operation(
              "getAdminReferenceValues",
              HttpMethod.GET,
              "/api/admin/reference-values",
              null,
              ADMINS),
          new Operation(
              "getAdminSumLimits",
              HttpMethod.GET,
              "/api/admin/organisation/sum-limits",
              null,
              ADMINS),
          new Operation(
              "changeSumLimits",
              HttpMethod.PUT,
              "/api/admin/organisation/sum-limits",
              "{\"version\":0,\"clearanceMaxPercent\":\"12\"}",
              ADMINS),
          new Operation(
              "getAdminLetterhead",
              HttpMethod.GET,
              "/api/admin/organisation/letterhead",
              null,
              ADMINS),
          new Operation(
              "sampleLetterheadDocument",
              HttpMethod.POST,
              "/api/admin/organisation/letterhead/sample",
              "{\"version\":0,\"mutualityText\":\"a\",\"taxNoticeText\":\"b\","
                  + "\"receiptText\":\"c\"}",
              ADMINS),
          new Operation(
              "changeLetterhead",
              HttpMethod.PUT,
              "/api/admin/organisation/letterhead",
              "{\"version\":0,\"mutualityText\":\"a\",\"taxNoticeText\":\"b\","
                  + "\"receiptText\":\"c\"}",
              ADMINS),
          // 023: the own details of a trusted person; never another account (FR-005).
          new Operation(
              "getTrustedPersonDetails",
              HttpMethod.GET,
              "/api/trusted-person/details",
              null,
              TRUSTED),
          new Operation(
              "changeTrustedPersonDetails",
              HttpMethod.PUT,
              "/api/trusted-person/details",
              "{\"name\":\"Matrix\",\"phone\":\"0911 1\",\"version\":0}",
              TRUSTED),
          new Operation(
              "getTrustedPersonDetailsHistory",
              HttpMethod.GET,
              "/api/trusted-person/details/history",
              null,
              TRUSTED),
          // 036: the own profiles for printing and PDF; never those of another account (FR-030).
          new Operation(
              "getOutputProfiles",
              HttpMethod.GET,
              "/api/trusted-person/output-profiles",
              null,
              TRUSTED),
          new Operation(
              "changeOutputProfiles",
              HttpMethod.PUT,
              "/api/trusted-person/output-profiles",
              "{\"version\":0}",
              TRUSTED),
          // 024: import from the old system; only trusted persons, the switch only administrators.
          new Operation(
              "getLegacyImportStatus", HttpMethod.GET, "/api/legacy-import/status", null, TRUSTED),
          new Operation(
              "previewLegacyImport", HttpMethod.POST, "/api/legacy-import/preview", "{}", TRUSTED),
          new Operation("importLegacyFiles", HttpMethod.POST, "/api/legacy-import", "{}", TRUSTED),
          new Operation(
              "getLegacyImportSetting",
              HttpMethod.GET,
              "/api/admin/organisation/legacy-import",
              null,
              ADMINS),
          new Operation(
              "changeLegacyImportSetting",
              HttpMethod.PUT,
              "/api/admin/organisation/legacy-import",
              "{\"enabled\":false,\"version\":0}",
              ADMINS),
          // 025: drafts of the mandate forms; only trusted persons, only their own drafts.
          new Operation(
              "saveDraft",
              HttpMethod.PUT,
              "/api/drafts",
              "{\"form\":\"MANDATE_CREATE\",\"values\":{}}",
              TRUSTED),
          new Operation("listDrafts", HttpMethod.GET, "/api/drafts", null, TRUSTED),
          new Operation("countDrafts", HttpMethod.GET, "/api/drafts/count", null, TRUSTED),
          new Operation(
              "getDraft", HttpMethod.GET, "/api/drafts/AAAAAAAAAAAAAAAAAAAAAA", null, TRUSTED),
          new Operation(
              "deleteDraft",
              HttpMethod.DELETE,
              "/api/drafts/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              TRUSTED),
          new Operation(
              "markDraftSaved",
              HttpMethod.POST,
              "/api/drafts/AAAAAAAAAAAAAAAAAAAAAA/saved",
              "{}",
              TRUSTED),
          // 026: search for positions; only trusted persons, only in their own mandates.
          new Operation(
              "searchPositions",
              HttpMethod.POST,
              "/api/mandates/position-search",
              "{\"query\":\"pflug\"}",
              TRUSTED),
          // 022: logos of the organisation; the program logo is public (FR-007).
          new Operation("getProgramLogo", HttpMethod.GET, "/api/organisation/logo", null, null),
          new Operation(
              "getAdminLogos", HttpMethod.GET, "/api/admin/organisation/logos", null, ADMINS),
          new Operation(
              "getAdminLogoImage",
              HttpMethod.GET,
              "/api/admin/organisation/logos/certificate",
              null,
              ADMINS),
          new Operation(
              "checkLogo",
              HttpMethod.POST,
              "/api/admin/organisation/logos/program/check",
              null,
              ADMINS),
          new Operation(
              "saveLogo",
              HttpMethod.PUT,
              "/api/admin/organisation/logos/program?version=0",
              null,
              ADMINS),
          new Operation(
              "removeLogo",
              HttpMethod.DELETE,
              "/api/admin/organisation/logos/program?version=0",
              null,
              ADMINS),
          new Operation(
              "changeLogoSettings",
              HttpMethod.PUT,
              "/api/admin/organisation/logo-settings",
              "{\"maxBytes\":500000,\"version\":0}",
              ADMINS),
          new Operation(
              "getAdminOrganisation", HttpMethod.GET, "/api/admin/organisation", null, ADMINS),
          new Operation(
              "createOrganisation",
              HttpMethod.POST,
              "/api/admin/organisation",
              "{\"name\":\"Matrixverein\",\"shortName\":\"Matrix\","
                  + "\"accessContact\":{\"label\":\"Büro\",\"email\":\"a@example.org\"}}",
              ADMINS),
          new Operation(
              "changeOrganisation",
              HttpMethod.PUT,
              "/api/admin/organisation",
              "{\"name\":\"Matrixverein\",\"shortName\":\"Matrix\",\"version\":0,"
                  + "\"accessContact\":{\"label\":\"Büro\",\"email\":\"a@example.org\"}}",
              ADMINS),
          new Operation(
              "getOrganisationHistory",
              HttpMethod.GET,
              "/api/admin/organisation/history",
              null,
              ADMINS),
          new Operation(
              "reviewOrganisation",
              HttpMethod.POST,
              "/api/admin/organisation/review",
              "{\"version\":0}",
              ADMINS),
          new Operation("listExports", HttpMethod.GET, "/api/exports", null, EXPORTERS),
          new Operation(
              "requestExport",
              HttpMethod.POST,
              "/api/exports",
              "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\"}}",
              EXPORTERS),
          new Operation(
              "getExportOptions", HttpMethod.GET, "/api/exports/options", null, EXPORTERS),
          new Operation(
              "listExportTrustedPersons",
              HttpMethod.GET,
              "/api/exports/trusted-persons",
              null,
              EXPORTERS),
          new Operation("getExport", HttpMethod.GET, "/api/exports/" + SOME_ID, null, EXPORTERS),
          new Operation(
              "downloadExport",
              HttpMethod.GET,
              "/api/exports/" + SOME_ID + "/file",
              null,
              EXPORTERS),
          new Operation(
              "getContribution", HttpMethod.GET, "/api/contribution", null, DIRECT_DEBITORS),
          new Operation(
              "previewContribution",
              HttpMethod.POST,
              "/api/contribution/preview",
              CONTRIBUTION_CHOICE,
              DIRECT_DEBITORS),
          new Operation(
              "createContributionFile",
              HttpMethod.POST,
              "/api/contribution/file",
              CONTRIBUTION_CHOICE,
              DIRECT_DEBITORS),
          new Operation(
              "reviewCreditor",
              HttpMethod.POST,
              "/api/contribution/creditor-review",
              "{\"creditorVersion\":1}",
              DIRECT_DEBITORS),
          new Operation(
              "getContributionSettings",
              HttpMethod.GET,
              "/api/admin/contribution/settings",
              null,
              ADMINS),
          new Operation(
              "changeContributionSettings",
              HttpMethod.PUT,
              "/api/admin/contribution/settings",
              "{\"version\":0,\"fiscalYearStart\":\"01-01\"}",
              ADMINS),
          new Operation(
              "getContributionHistory",
              HttpMethod.GET,
              "/api/admin/contribution/history",
              null,
              ADMINS),
          new Operation(
              "reviewCreditorAsAdministrator",
              HttpMethod.POST,
              "/api/admin/contribution/creditor-review",
              "{\"creditorVersion\":1}",
              ADMINS),
          // 037: templates of positions; read by trusted persons, maintained by administrators.
          new Operation(
              "getPositionTemplates", HttpMethod.GET, "/api/position-templates", null, TRUSTED),
          new Operation("listOpenQueries", HttpMethod.GET, "/api/mandates/queries", null, TRUSTED),
          new Operation(
              "listMandateQueries",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/queries",
              null,
              TRUSTED),
          new Operation(
              "answerMandateQuery",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/queries/" + MANDATE + "/answer",
              "{\"text\":\"Bitte prüfen\"}",
              TRUSTED),
          new Operation("listTransfers", HttpMethod.GET, "/api/mandates/transfers", null, TRUSTED),
          new Operation(
              "countTransfers", HttpMethod.GET, "/api/mandates/transfers/count", null, TRUSTED),
          new Operation(
              "listTransferCandidates",
              HttpMethod.GET,
              "/api/mandates/transfers/candidates",
              null,
              TRUSTED),
          new Operation(
              "offerTransfer", HttpMethod.POST, "/api/mandates/transfers", OFFER_BODY, TRUSTED),
          new Operation(
              "acceptTransfer",
              HttpMethod.POST,
              "/api/mandates/transfers/" + MANDATE + "/acceptance",
              null,
              TRUSTED),
          new Operation(
              "refuseTransfer",
              HttpMethod.POST,
              "/api/mandates/transfers/" + MANDATE + "/refusal",
              null,
              TRUSTED),
          new Operation(
              "withdrawTransfer",
              HttpMethod.POST,
              "/api/mandates/transfers/" + MANDATE + "/withdrawal",
              null,
              TRUSTED),
          new Operation(
              "listAbsenceTransfers",
              HttpMethod.GET,
              "/api/absence-transfers",
              null,
              ABSENCE_STAFF),
          new Operation(
              "listAbsenceTransferCandidates",
              HttpMethod.GET,
              "/api/absence-transfers/candidates?from=" + UUID.randomUUID(),
              null,
              ABSENCE_STAFF),
          new Operation(
              "offerAbsenceTransfer",
              HttpMethod.POST,
              "/api/absence-transfers",
              OFFER_BODY,
              ABSENCE_STAFF),
          new Operation(
              "withdrawAbsenceTransfer",
              HttpMethod.POST,
              "/api/absence-transfers/" + MANDATE + "/withdrawal",
              null,
              ABSENCE_STAFF),
          new Operation("listQuestions", HttpMethod.GET, "/api/questions", null, TRUSTED),
          new Operation(
              "askQuestion",
              HttpMethod.POST,
              "/api/questions",
              "{\"subject\":\"Rabatt\",\"text\":\"Gilt er auch hier?\"}",
              TRUSTED),
          new Operation(
              "countUnreadQuestions", HttpMethod.GET, "/api/questions/count", null, TRUSTED),
          new Operation("getQuestion", HttpMethod.GET, "/api/questions/" + MANDATE, null, TRUSTED),
          new Operation(
              "replyToQuestion",
              HttpMethod.POST,
              "/api/questions/" + MANDATE + "/entries",
              "{\"text\":\"Bitte prüfen\",\"seenEntries\":1}",
              TRUSTED),
          new Operation(
              "closeQuestion",
              HttpMethod.POST,
              "/api/questions/" + MANDATE + "/completion",
              "{\"seenEntries\":1}",
              TRUSTED),
          new Operation(
              "listOfficeQuestions", HttpMethod.GET, "/api/office/questions", null, OFFICE),
          new Operation(
              "countWaitingQuestions", HttpMethod.GET, "/api/office/questions/count", null, OFFICE),
          new Operation(
              "getOfficeQuestion",
              HttpMethod.GET,
              "/api/office/questions/" + MANDATE,
              null,
              OFFICE),
          new Operation(
              "answerQuestion",
              HttpMethod.POST,
              "/api/office/questions/" + MANDATE + "/entries",
              "{\"text\":\"Bitte prüfen\",\"seenEntries\":1}",
              OFFICE),
          new Operation(
              "closeOfficeQuestion",
              HttpMethod.POST,
              "/api/office/questions/" + MANDATE + "/completion",
              "{\"seenEntries\":1}",
              OFFICE),
          new Operation("listOfficeNotices", HttpMethod.GET, "/api/office/notices", null, OFFICE),
          new Operation(
              "countOfficeNotices", HttpMethod.GET, "/api/office/notices/count", null, OFFICE),
          new Operation(
              "getOfficeNotice",
              HttpMethod.GET,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              OFFICE),
          new Operation(
              "completeOfficeNotice",
              HttpMethod.POST,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA/completion",
              null,
              OFFICE_MANAGERS),
          new Operation(
              "reopenOfficeNotice",
              HttpMethod.DELETE,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA/completion",
              null,
              OFFICE_MANAGERS),
          new Operation(
              "askOfficeQuery",
              HttpMethod.POST,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA/queries",
              "{\"text\":\"Bitte prüfen\"}",
              OFFICE_MANAGERS),
          new Operation(
              "getOfficeCertificate",
              HttpMethod.GET,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA/certificate",
              null,
              OFFICE),
          new Operation(
              "getOfficeSignedCertificate",
              HttpMethod.GET,
              "/api/office/notices/AAAAAAAAAAAAAAAAAAAAAA/signed-certificates/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              OFFICE),
          // 048: own proposals of a trusted person; managers and administrators decide.
          new Operation(
              "getPositionTemplateState",
              HttpMethod.GET,
              "/api/mandates/" + MANDATE + "/positions/AAAAAAAAAAAAAAAAAAAAAA/template",
              null,
              TRUSTED),
          new Operation(
              "listOwnProposals", HttpMethod.GET, "/api/position-proposals", null, TRUSTED),
          new Operation(
              "countUnseenProposals",
              HttpMethod.GET,
              "/api/position-proposals/unseen-count",
              null,
              TRUSTED),
          new Operation(
              "markProposalsSeen", HttpMethod.POST, "/api/position-proposals/seen", null, TRUSTED),
          new Operation(
              "withdrawProposal",
              HttpMethod.DELETE,
              "/api/position-proposals/AAAAAAAAAAAAAAAAAAAAAA",
              null,
              TRUSTED),
          new Operation(
              "listProposals",
              HttpMethod.GET,
              "/api/office/position-proposals?status=OPEN",
              null,
              DECIDERS),
          new Operation(
              "countOpenProposals",
              HttpMethod.GET,
              "/api/office/position-proposals/count",
              null,
              DECIDERS),
          new Operation(
              "listAssignableTemplates",
              HttpMethod.GET,
              "/api/office/position-proposals/templates",
              null,
              DECIDERS),
          new Operation(
              "acceptProposal",
              HttpMethod.POST,
              "/api/office/position-proposals/AAAAAAAAAAAAAAAAAAAAAA/acceptance",
              "{}",
              DECIDERS),
          new Operation(
              "mergeProposal",
              HttpMethod.POST,
              "/api/office/position-proposals/AAAAAAAAAAAAAAAAAAAAAA/merge",
              "{\"templateId\":\"AAAAAAAAAAAAAAAAAAAAAA\"}",
              DECIDERS),
          new Operation(
              "rejectProposal",
              HttpMethod.POST,
              "/api/office/position-proposals/AAAAAAAAAAAAAAAAAAAAAA/rejection",
              "{\"reason\":\"x\"}",
              DECIDERS),
          new Operation(
              "evaluateOtherPositions",
              HttpMethod.GET,
              "/api/office/other-positions",
              null,
              DECIDERS),
          new Operation(
              "assignOtherPositions",
              HttpMethod.POST,
              "/api/office/other-positions/assignments",
              "{\"rows\":[{\"insuredSum\":\"deadStock\",\"key\":\"x\"}],\"templateId\":\"AAAAAAAAAAAAAAAAAAAAAA\"}",
              DECIDERS),
          new Operation(
              "removeAssignments",
              HttpMethod.POST,
              "/api/office/other-positions/assignment-removals",
              "{\"row\":{\"insuredSum\":\"deadStock\",\"key\":\"x\"},\"templateId\":\"AAAAAAAAAAAAAAAAAAAAAA\"}",
              DECIDERS),
          new Operation(
              "checkCertificate",
              HttpMethod.POST,
              "/api/office/checks",
              "{\"code\":\"10001.1.00000000000000000000000000000000\"}",
              OFFICE),
          new Operation(
              "checkLegacyCertificate",
              HttpMethod.POST,
              "/api/office/legacy-checks",
              "{\"totalSum\":417000,\"positionCount\":1,\"code\":\"00000000000000000000\"}",
              OFFICE),
          new Operation(
              "getAdminPositionTemplates",
              HttpMethod.GET,
              "/api/admin/position-templates",
              null,
              ADMINS),
          new Operation(
              "createPositionTemplate",
              HttpMethod.POST,
              "/api/admin/position-templates",
              "{}",
              ADMINS),
          new Operation(
              "changePositionTemplate",
              HttpMethod.PUT,
              "/api/admin/position-templates/AAAAAAAAAAAAAAAAAAAAAA",
              "{\"version\":1}",
              ADMINS),
          new Operation(
              "withdrawPositionTemplate",
              HttpMethod.POST,
              "/api/admin/position-templates/AAAAAAAAAAAAAAAAAAAAAA/withdrawal",
              "{\"version\":1}",
              ADMINS),
          new Operation(
              "restorePositionTemplate",
              HttpMethod.POST,
              "/api/admin/position-templates/AAAAAAAAAAAAAAAAAAAAAA/restoration",
              "{\"version\":1}",
              ADMINS),
          new Operation(
              "adoptLegacyPositionTemplates",
              HttpMethod.POST,
              "/api/admin/position-templates/legacy-list",
              "{}",
              ADMINS),
          new Operation(
              "getPositionTemplateHistory",
              HttpMethod.GET,
              "/api/admin/position-templates/history",
              null,
              ADMINS));

  /**
   * A valid creation body.
   *
   * @return the JSON
   */
  private static String creation() {
    return MandateTestData.json(
        MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
  }

  /**
   * A valid update body.
   *
   * @return the JSON
   */
  private static String update() {
    ObjectNode body = JSON.createObjectNode().put("version", 0);
    body.set("content", JSON.valueToTree(MandateTestData.valid()));
    return JSON.writeValueAsString(body);
  }

  /**
   * A browser in a login step, with CSRF cookie.
   *
   * @param step the step
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser browserIn(Step step) throws Exception {
    if (step == Step.AUTHENTICATED) {
      return loggedIn().browser();
    }
    if (ANONYMOUS.contains(step) && step != Step.ANONYMOUS) {
      return endedByAccountChange(step);
    }
    if (RESET.contains(step)) {
      return inReset(step);
    }
    if (step == Step.ADMINISTRATOR
        || step == Step.BOTH_ROLES
        || step == Step.EXPORTER
        || step == Step.DIRECT_DEBITOR
        || OFFICE.contains(step)
        || step == Step.AWAITING_APPROVAL) {
      TrustedPerson person = loggedIn();
      Document change =
          switch (step) {
            case ADMINISTRATOR -> new Document("roles", List.of("ADMINISTRATOR"));
            case BOTH_ROLES -> new Document("roles", List.of("ADMINISTRATOR", "TRUSTED_PERSON"));
            case EXPORTER -> new Document("roles", List.of("EXPORT"));
            case DIRECT_DEBITOR -> new Document("roles", List.of("DIRECT_DEBIT"));
            case OFFICE_MANAGER -> new Document("roles", List.of("OFFICE_MANAGER"));
            case OFFICE_CLERK -> new Document("roles", List.of("OFFICE_CLERK"));
            default -> new Document("status", "PENDING_APPROVAL");
          };
      // Roles and status are read at every request, so the session reflects the change at once.
      setAccount(person.username(), change);
      assertThat(person.browser().step()).isEqualTo(step.loginStep);
      return person.browser();
    }
    LoginBrowser browser = new LoginBrowser(mvc);
    if (step == Step.ANONYMOUS) {
      browser.state();
      return browser;
    }
    if (step == Step.REGISTRATION_PASSWORD) {
      String code = codes.generate();
      invitations.createIfFewerThan(
          Invitation.open(
              UUID.randomUUID(),
              InvitationKind.INVITATION,
              "Matrix",
              null,
              clock.instant(),
              clock.instant().plus(Duration.ofDays(7))),
          codes.hash(InvitationCodes.withoutSeparators(code)),
          Integer.MAX_VALUE);
      MvcResult redeemed =
          browser.sendJson(
              MockMvcRequestBuilders.post("/api/registration/invitation"),
              "{\"code\":\"" + code + "\"}");
      assertThat(redeemed.getResponse().getStatus()).isEqualTo(200);
      assertThat(browser.step()).isEqualTo(step.loginStep);
      return browser;
    }
    String username = IdentityTestSupport.newUsername();
    provisioning.provision(
        username,
        IdentityTestSupport.START_PASSWORD.toCharArray(),
        clock.instant().plus(Duration.ofDays(7)));
    if (SECOND_FACTOR.contains(step)) {
      new LoginBrowser(mvc)
          .completeInitialSetup(
              username,
              IdentityTestSupport.START_PASSWORD,
              IdentityTestSupport.OWN_PASSWORD,
              new SoftwarePasskey(LoginBrowser.ORIGIN));
      if (step == Step.LOCKED_SECOND_FACTOR) {
        setAccount(username, new Document("lock", lock()));
      }
      assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    } else {
      assertThat(browser.login(username, IdentityTestSupport.START_PASSWORD)).isEqualTo(200);
      if (step == Step.REGISTRATION_PASSKEY) {
        // A provisional record of an account creation with a password factor in the session.
        // The deadline lies after the real date, because the TTL monitor works by real time.
        setAccount(
            username,
            new Document("status", "REGISTERING")
                .append("registrationExpiresAt", Date.from(Instant.parse("2099-01-01T00:00:00Z"))));
      }
      if (step == Step.PASSKEY_ENROLLMENT) {
        assertThat(
                browser
                    .setInitialPassword(IdentityTestSupport.OWN_PASSWORD)
                    .getResponse()
                    .getStatus())
            .isEqualTo(200);
      }
    }
    assertThat(browser.step()).isEqualTo(step.loginStep);
    return browser;
  }

  /**
   * A complete login whose account is then locked or set to wait for a reset; its session ends with
   * the next request (003 FR-006, FR-011).
   *
   * @param step one of the locked contexts or {@link Step#RESET_PENDING}
   * @return the browser, anonymous after its next request
   * @throws Exception if a request fails
   */
  private LoginBrowser endedByAccountChange(Step step) throws Exception {
    TrustedPerson person = loggedIn();
    Document change =
        switch (step) {
          case LOCKED_ADMINISTRATOR ->
              new Document("roles", List.of("ADMINISTRATOR")).append("lock", lock());
          case LOCKED_BOTH_ROLES ->
              new Document("roles", List.of("ADMINISTRATOR", "TRUSTED_PERSON"))
                  .append("lock", lock());
          case RESET_PENDING -> new Document("status", "RESET_PENDING");
          default -> new Document("lock", lock());
        };
    setAccount(person.username(), change);
    assertThat(person.browser().step()).isEqualTo(step.loginStep);
    return person.browser();
  }

  /**
   * A browser in a step of a reset of the own access; the session is written directly, because the
   * redemption of reset codes follows with US2 (003 research R6).
   *
   * @param step {@link Step#RESET_PASSWORD} or {@link Step#RESET_PASSKEY}
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser inReset(Step step) throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    Instant deadline = clock.instant().plus(Duration.ofMinutes(60));
    if (step == Step.RESET_PASSWORD) {
      ResetSessionSupport.resetPassword(
          sessions, browser, UUID.randomUUID(), UUID.randomUUID(), deadline);
    } else {
      String username = loggedIn().username();
      setAccount(
          username,
          new Document("status", "RESET_PENDING")
              .append(
                  "reset",
                  new Document("pendingPasswordHash", "x")
                      .append("expiresAt", Date.from(deadline))));
      Account account = accounts.findByUsername(username);
      assertThat(account).isNotNull();
      ResetSessionSupport.resetPasskey(
          sessions, browser, account, UUID.randomUUID(), deadline, clock.instant());
    }
    assertThat(browser.step()).isEqualTo(step.loginStep);
    return browser;
  }

  /**
   * A lock by an invented administrator (003 data-model.md: accounts.lock).
   *
   * @return the stored sub-document
   */
  private Document lock() {
    return new Document("lockedAt", Date.from(clock.instant()))
        .append("lockedBy", SOME_ID)
        .append("note", "Verdacht");
  }

  /**
   * Changes stored fields of an account directly.
   *
   * @param username the user name
   * @param set the fields to set
   */
  private void setAccount(String username, Document set) {
    mongo
        .getCollection("accounts")
        .updateOne(new Document("username", username), new Document("$set", set));
  }

  /**
   * The request of an operation with a body.
   *
   * @param operation the operation
   * @param body the body, or null
   * @return the request
   */
  private static MockHttpServletRequestBuilder request(Operation operation, @Nullable String body) {
    MockHttpServletRequestBuilder request =
        MockMvcRequestBuilders.request(operation.method(), operation.path());
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return request;
  }

  /**
   * Status and problem code of an answer.
   *
   * @param result the result
   * @return for example {@code 403 FORBIDDEN}
   * @throws Exception if the body cannot be read
   */
  private static String answer(MvcResult result) throws Exception {
    String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    String code = "";
    if (text.startsWith("{")) {
      code = JSON.readTree(text).path("code").asString("");
    }
    return result.getResponse().getStatus() + " " + code;
  }

  /**
   * Counts of the collections that a denied request must not change.
   *
   * @return collection to number of documents
   */
  private Map<String, Long> counts() {
    Map<String, Long> counts = new java.util.TreeMap<>();
    for (String collection :
        List.of("mandates", "change_log", "accounts", "passkeys", "deletion_holds")) {
      counts.put(collection, count(collection, new Document()));
    }
    return counts;
  }

  /** T5, T14: outside its step every operation is denied with 401 or 403, without change. */
  @Test
  @DisplayName("jede Operation außerhalb ihres Anmeldeschritts → 401/403 ohne Änderung")
  void deniedOutsideItsStep() throws Exception {
    Map<Step, LoginBrowser> browsers = new EnumMap<>(Step.class);
    for (Step step : Step.values()) {
      browsers.put(step, browserIn(step));
    }
    Map<String, Long> before = counts();
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      if (operation.steps() == null) {
        continue;
      }
      for (Step step : Step.values()) {
        if (operation.steps().contains(step)) {
          continue;
        }
        String result = answer(browsers.get(step).send(request(operation, operation.body())));
        String status = result.substring(0, 3);
        String code = result.substring(4);
        if (!Set.of("401", "403").contains(status) || !DENIALS.contains(code)) {
          failures.add(operation.name() + " in " + step + ": " + result);
        }
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    for (Step step : Step.values()) {
      assertThat(browsers.get(step).step()).as(step.name()).isEqualTo(step.loginStep);
    }
  }

  /**
   * A trusted person without the role of an administrator is denied every operation of the account
   * administration; each attempt is recorded as {@code ACCESS_DENIED} (003 US4 scenario 2, FR-001,
   * threat T-K11).
   */
  @Test
  @DisplayName(
      "Vertrauensperson: Kontoverwaltung verweigert, nichts geändert, Versuch protokolliert")
  void trustedPersonDeniedAccountAdministration() throws Exception {
    LoginBrowser trusted = browserIn(Step.AUTHENTICATED);
    Map<String, Long> before = counts();
    long deniedBefore = count("security_events", new Document("type", "ACCESS_DENIED"));
    List<Operation> administration =
        OPERATIONS.stream()
            .filter(operation -> operation.path().startsWith("/api/admin/accounts"))
            .toList();

    for (Operation operation : administration) {
      assertThat(answer(trusted.send(request(operation, operation.body()))))
          .as(operation.name())
          .isEqualTo("403 FORBIDDEN");
    }

    assertThat(counts()).isEqualTo(before);
    assertThat(count("security_events", new Document("type", "ACCESS_DENIED")) - deniedBefore)
        .isEqualTo(administration.size());
  }

  /** In its own step no operation is stopped by the login step check. */
  @Test
  @DisplayName("in ihrem Anmeldeschritt passiert jede Operation die Schrittprüfung")
  void allowedInItsStep() throws Exception {
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      List<Step> steps =
          operation.steps() == null ? List.of(Step.values()) : List.copyOf(operation.steps());
      for (Step step : steps) {
        String result = answer(browserIn(step).send(request(operation, operation.body())));
        if (STEP_DENIALS.contains(result.substring(4))
            && !"passkeyLogin".equals(operation.name())) {
          failures.add(operation.name() + " in " + step + ": " + result);
        }
      }
    }

    assertThat(failures).isEmpty();
  }

  /** T8, FR-042: every changing operation without or with a wrong CSRF token → 403, no change. */
  @Test
  @DisplayName("zustandsändernde Operationen ohne oder mit falschem CSRF-Token → 403 ohne Änderung")
  void csrf() throws Exception {
    LoginBrowser browser = browserIn(Step.AUTHENTICATED);
    browser.send(request(OPERATIONS.get(20), creation()));
    Map<String, Long> before = counts();
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      if (HttpMethod.GET.equals(operation.method())) {
        continue;
      }
      String without = answer(browser.perform(request(operation, operation.body())));
      String wrong =
          answer(
              browser.perform(
                  request(operation, operation.body())
                      .header(LoginBrowser.CSRF_HEADER, "falsches-token")));
      if (!without.startsWith("403") || !wrong.startsWith("403")) {
        failures.add(operation.name() + ": " + without + " / " + wrong);
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * FR-022: hostile input is rejected with 400 (or 422 for field rules), recorded, no change. The
   * content of a change is checked only against an existing own mandate; so changes are sent to an
   * own mandate.
   */
  @Test
  @DisplayName("überlange Werte, falsche Typen, unbekannte Felder und Operatorobjekte → abgewiesen")
  void hostileInput() throws Exception {
    LoginBrowser authenticated = browserIn(Step.AUTHENTICATED);
    Map<Step, LoginBrowser> browsers =
        Map.of(
            Step.AUTHENTICATED, authenticated,
            Step.PASSWORD_CHANGE, browserIn(Step.PASSWORD_CHANGE),
            Step.REGISTRATION_PASSWORD, browserIn(Step.REGISTRATION_PASSWORD),
            Step.ADMINISTRATOR, browserIn(Step.ADMINISTRATOR),
            Step.SECOND_FACTOR, browserIn(Step.SECOND_FACTOR));
    String ownMandate =
        tools.jackson.databind.json.JsonMapper.builder()
            .build()
            .readTree(
                authenticated
                    .send(request(OPERATIONS.get(20), creation()))
                    .getResponse()
                    .getContentAsString(StandardCharsets.UTF_8))
            .path("id")
            .asString();
    Map<String, Long> before = counts();
    long rejectedBefore = count("security_events", new Document("type", "INPUT_REJECTED"));
    List<String> failures = new ArrayList<>();
    int sent = 0;

    for (Operation operation : OPERATIONS) {
      if (operation.body() == null || operation.body().equals("{}")) {
        continue;
      }
      LoginBrowser browser =
          operation.steps() == null
              ? browserIn(Step.ANONYMOUS)
              : operation.steps().stream()
                  .map(browsers::get)
                  .filter(java.util.Objects::nonNull)
                  .findFirst()
                  .orElse(null);
      if (browser == null) {
        continue;
      }
      for (String body : hostile(operation.body())) {
        MockHttpServletRequestBuilder request =
            "updateMandate".equals(operation.name())
                ? request(
                    new Operation(
                        operation.name(),
                        operation.method(),
                        "/api/mandates/" + ownMandate,
                        body,
                        operation.steps()),
                    body)
                : request(operation, body);
        String result = answer(browser.send(request));
        sent++;
        if (!result.startsWith("400") && !result.startsWith("422")) {
          failures.add(
              operation.name()
                  + " "
                  + body.substring(0, Math.min(80, body.length()))
                  + ": "
                  + result);
        }
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED")) - rejectedBefore)
        .isEqualTo(sent);
  }

  /**
   * Hostile variants of a valid body: unknown field, operator object, wrong type and overlong value
   * in the first text field.
   *
   * @param valid the valid body
   * @return the variants
   */
  private static List<String> hostile(String valid) {
    ObjectNode base = (ObjectNode) JSON.readTree(valid);
    String field = firstTextField(base);
    List<String> variants = new ArrayList<>();
    ObjectNode unknown = base.deepCopy();
    unknown.put("unbekannt", "x");
    variants.add(JSON.writeValueAsString(unknown));
    if (field != null) {
      ObjectNode operator = base.deepCopy();
      operator.putObject(field).put("$ne", "");
      variants.add(JSON.writeValueAsString(operator));
      ObjectNode wrongType = base.deepCopy();
      wrongType.put(field, 4711);
      variants.add(JSON.writeValueAsString(wrongType));
      ObjectNode overlong = base.deepCopy();
      overlong.put(field, "x".repeat(OVERLONG));
      variants.add(JSON.writeValueAsString(overlong));
    }
    ObjectNode content = base.get("content") instanceof ObjectNode node ? node : null;
    if (content != null) {
      ObjectNode nested = base.deepCopy();
      ((ObjectNode) nested.get("content").get("policyholder")).putObject("lastName").put("$ne", "");
      variants.add(JSON.writeValueAsString(nested));
      ObjectNode longName = base.deepCopy();
      ((ObjectNode) longName.get("content").get("policyholder")).put("lastName", "x".repeat(3000));
      variants.add(JSON.writeValueAsString(longName));
    }
    return variants;
  }

  /**
   * The first top-level field holding text.
   *
   * @param body the body
   * @return the field name, or null
   */
  private static @Nullable String firstTextField(ObjectNode body) {
    for (String name : body.propertyNames()) {
      if (body.get(name).isString()) {
        return name;
      }
    }
    return null;
  }

  /**
   * One operation of the contract.
   *
   * @param name the operationId
   * @param method the HTTP method
   * @param path the path with IDs filled in
   * @param body a valid body, or null
   * @param steps the contexts it is allowed in, or null for every context
   */
  private record Operation(
      String name,
      HttpMethod method,
      String path,
      @Nullable String body,
      @Nullable Set<Step> steps) {}
}
