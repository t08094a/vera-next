package de.vera.next.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mongodb.MongoException;
import de.vera.next.ApplicationConfiguration;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimitExceededException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.support.MongoTestSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hardening of all HTTP answers (tasks.md T027, FR-031, FR-032, FR-043, FR-044, research R10, R11,
 * R17).
 */
@ApplicationModuleTest
@Import(ApplicationConfiguration.class)
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class WebHardeningIT {

  private static final String PROBLEM = "application/problem+json";

  /** Correlation IDs are 128-bit random values, Base64url. */
  private static final String CORRELATION_ID = "[A-Za-z0-9_-]{22}";

  @Autowired private MockMvc mvc;

  @MockitoBean private SecurityEventLog events;

  /**
   * Connects the context to the test database; the module creates its indexes at start.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /**
   * Serves the assets of this test from their own folder. Below {@code static} they would reach
   * every other test, where the folder on the disk answers differently from the one in the JAR.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void assets(DynamicPropertyRegistry registry) {
    registry.add("spring.web.resources.static-locations", () -> "classpath:/web-hardening/");
  }

  /**
   * A rejected field names field and code, never the value; the rejection is recorded
   * (contracts/openapi.yaml: Invalid → 422).
   */
  @Test
  @DisplayName("Feldfehler mit Feld und Code, ohne Eingabewert, als Sicherheitsereignis")
  void fieldErrorsNameFieldAndCode() throws Exception {
    MvcResult result =
        mvc.perform(get("/api/test/invalid"))
            .andExpect(status().isUnprocessableContent())
            .andExpect(content().contentType(PROBLEM))
            .andExpect(jsonPath("$.status").value(422))
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors[0].field").value("bankAccount.iban"))
            .andExpect(jsonPath("$.errors[0].code").value("INVALID_CHECKSUM"))
            .andExpect(jsonPath("$.correlationId").isString())
            .andReturn();

    assertThat(result.getResponse().getContentAsString()).doesNotContain("DE02");
    assertThat(result.getResponse().getHeader(CorrelationIds.HEADER))
        .matches(CORRELATION_ID)
        .isEqualTo(
            com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.correlationId"));
    verify(events).record(argThat(event -> event.type() == SecurityEventType.INPUT_REJECTED));
  }

  /** Bean validation errors are answered in the same format with a generic code. */
  @Test
  @DisplayName("Fehler der Bean Validation im selben Format")
  void beanValidationErrors() throws Exception {
    mvc.perform(
            post("/api/test/echo")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"zu lang für fünf\",\"count\":1,\"flag\":true}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("name"))
        .andExpect(jsonPath("$.errors[0].code").value("LENGTH"))
        .andExpect(
            content()
                .string(
                    org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("zu lang"))));
  }

  /** A valid request passes the strict JSON rules. */
  @Test
  @DisplayName("gültige Anfrage wird angenommen")
  void acceptsValidRequest() throws Exception {
    mvc.perform(
            post("/api/test/echo")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Anna\",\"count\":2,\"flag\":true}"))
        .andExpect(status().isOk())
        .andExpect(content().string("Anna:2:true"));
  }

  /**
   * Unknown fields, coerced types and duplicate keys are rejected without details (R10).
   *
   * @throws Exception if the request fails
   */
  @Test
  @DisplayName("unbekannte Felder, Typumwandlungen und doppelte Schlüssel abgewiesen")
  void rejectsLooseJson() throws Exception {
    for (String body :
        List.of(
            "{\"name\":\"Anna\",\"count\":2,\"flag\":true,\"ownerId\":\"x\"}",
            "{\"name\":\"Anna\",\"count\":\"2\",\"flag\":true}",
            "{\"name\":12,\"count\":2,\"flag\":true}",
            "{\"name\":\"Anna\",\"count\":2,\"flag\":\"true\"}",
            "{\"name\":\"Anna\",\"count\":2.5,\"flag\":true}",
            "{\"name\":\"Anna\",\"name\":\"Bert\",\"count\":2,\"flag\":true}",
            "{\"name\":\"Anna\",\"count\":2,\"flag\":true} {}",
            "kein JSON")) {
      MvcResult result =
          mvc.perform(post("/api/test/echo").contentType(MediaType.APPLICATION_JSON).content(body))
              .andExpect(status().isBadRequest())
              .andExpect(content().contentType(PROBLEM))
              .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
              .andReturn();
      assertThat(result.getResponse().getContentAsString())
          .as(body)
          .doesNotContain("ownerId")
          .doesNotContain("Anna")
          .doesNotContain("Bert")
          .doesNotContain("tools.jackson");
    }
  }

  /** Requests over 64 KB are rejected before they are read (FR-044). */
  @Test
  @DisplayName("Anfragen über 64 KB → 413")
  void rejectsLargeRequests() throws Exception {
    String large = "{\"name\":\"" + "x".repeat(70_000) + "\",\"count\":1,\"flag\":true}";

    mvc.perform(post("/api/test/echo").contentType(MediaType.APPLICATION_JSON).content(large))
        .andExpect(status().isContentTooLarge())
        .andExpect(content().contentType(PROBLEM))
        .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));
  }

  /** A conflict carries its code from the contract. */
  @Test
  @DisplayName("Konflikt → 409 mit Code")
  void mapsConflict() throws Exception {
    mvc.perform(get("/api/test/conflict"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_VERSION"))
        .andExpect(jsonPath("$.mandateId").doesNotExist());
  }

  /** A conflict about a named mandate carries its public ID (createMandate: ALREADY_CREATED). */
  @Test
  @DisplayName("Konflikt mit Mandat → 409 mit mandateId")
  void conflictNamesMandate() throws Exception {
    mvc.perform(get("/api/test/already-created"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ALREADY_CREATED"))
        .andExpect(jsonPath("$.mandateId").value("AAAAAAAAAAAAAAAAAAAAAA"));
  }

  /** A denial inside a service is answered with 403 and recorded (Constitution I). */
  @Test
  @DisplayName("Verweigerung im Service → 403 und Sicherheitsereignis")
  void mapsAccessDenied() throws Exception {
    mvc.perform(get("/api/test/denied"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    verify(events).record(argThat(event -> event.type() == SecurityEventType.ACCESS_DENIED));
  }

  /** Foreign and unknown resources and unknown paths get the same answer (FR-013). */
  @Test
  @DisplayName("nicht zugänglich und unbekannter Pfad identisch → 404")
  void mapsNotAccessibleLikeUnknown() throws Exception {
    String foreign =
        withoutCorrelationId(
            mvc.perform(get("/api/test/missing")).andExpect(status().isNotFound()).andReturn());
    String unknown =
        withoutCorrelationId(
            mvc.perform(get("/api/gibt-es-nicht")).andExpect(status().isNotFound()).andReturn());

    assertThat(foreign).isEqualTo(unknown).contains("\"code\":\"NOT_FOUND\"");
  }

  /** An exhausted usage limit is answered with 429 (FR-056). */
  @Test
  @DisplayName("Mengengrenze → 429")
  void mapsUsageLimit() throws Exception {
    mvc.perform(get("/api/test/limit"))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("USAGE_LIMIT_EXCEEDED"));
  }

  /**
   * Unexpected errors reveal nothing; the log names only class and correlation ID (R11).
   *
   * @param output captured console output
   * @throws Exception if the request fails
   */
  @Test
  @DisplayName("interner Fehler ohne Details, Log ohne Meldung")
  void hidesInternalErrors(CapturedOutput output) throws Exception {
    MvcResult result =
        mvc.perform(get("/api/test/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
            .andReturn();

    assertThat(result.getResponse().getContentAsString())
        .doesNotContain("SECRET-MARKER")
        .doesNotContain("IllegalStateException");
    assertThat(output.getAll())
        .contains("IllegalStateException")
        .contains(result.getResponse().getHeader(CorrelationIds.HEADER))
        .doesNotContain("SECRET-MARKER");
  }

  /**
   * Unexpected database errors are logged with cause chain, code and labels, still without
   * messages, so a failure in the CI can be diagnosed (003 ResetConcurrencyIT).
   *
   * @param output captured console output
   * @throws Exception if the request fails
   */
  @Test
  @DisplayName("interner Datenbankfehler: Log mit Ursachenkette, Code und Labels, ohne Meldung")
  void logsCauseChainOfDatabaseErrors(CapturedOutput output) throws Exception {
    mvc.perform(get("/api/test/database"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

    assertThat(output.getAll())
        .contains(
            "causes=org.springframework.dao.DataIntegrityViolationException"
                + " < com.mongodb.MongoException[code=112, labels=[TransientTransactionError]]")
        .doesNotContain("SECRET-MARKER");
  }

  /** API answers are never cached, never rendered as page and carry strict headers. */
  @Test
  @DisplayName("Header der API: HSTS, CSP mit sandbox, no-store")
  void hardensApiHeaders() throws Exception {
    mvc.perform(get("/api/test/conflict"))
        .andExpect(
            header().string("Strict-Transport-Security", "max-age=31536000; includeSubDomains"))
        .andExpect(
            header()
                .string(
                    "Content-Security-Policy",
                    "default-src 'none'; frame-ancestors 'none'; sandbox"))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"))
        .andExpect(header().string("X-Frame-Options", "DENY"));
  }

  /** Pages may only load own resources and cannot be embedded (FR-043). */
  @Test
  @DisplayName("Header der Seiten: CSP ohne fremde Inhalte, nicht einbettbar")
  void hardensPageHeaders() throws Exception {
    MvcResult result = mvc.perform(get("/seite")).andExpect(status().isOk()).andReturn();

    String csp = result.getResponse().getHeader("Content-Security-Policy");
    assertThat(csp)
        .contains("default-src 'self'")
        .contains("script-src 'self'")
        .contains("object-src 'none'")
        .contains("base-uri 'none'")
        .contains("frame-ancestors 'none'")
        .doesNotContain("unsafe-inline")
        .doesNotContain("unsafe-eval");
    assertThat(result.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
    assertThat(result.getResponse().getHeader("Strict-Transport-Security")).isNotNull();
  }

  /**
   * Only the pages of VERA may ask for the camera, no API answer and no embedded page (047 FR-011).
   */
  @Test
  @DisplayName("047: Kamera nur für eigene Seiten, Mikrofon und Ort weiter gesperrt")
  void allowsCameraForOwnPagesOnly() throws Exception {
    String others = ", microphone=(), geolocation=(), payment=(), usb=()";
    mvc.perform(get("/seite"))
        .andExpect(header().string("Permissions-Policy", "camera=(self)" + others));
    mvc.perform(get("/api/unbekannt"))
        .andExpect(header().string("Permissions-Policy", "camera=()" + others));
  }

  /**
   * The preview of documents must not loosen the policy, for example for {@code blob:} (032
   * FR-022).
   */
  @Test
  @DisplayName("Die Content-Security-Policy der Seiten ist wörtlich die vereinbarte")
  void keepsPagePolicyUnchanged() throws Exception {
    mvc.perform(get("/seite"))
        .andExpect(
            header()
                .string(
                    "Content-Security-Policy",
                    "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:;"
                        + " font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none';"
                        + " form-action 'self'; frame-ancestors 'none'"));
  }

  /**
   * Decoders, modules and fonts of the preview load despite {@code nosniff}, and only once, because
   * their folder names the version (032 FR-022, research R3).
   *
   * @param path address of the file
   * @param type expected content type
   */
  @ParameterizedTest
  @CsvSource({
    "/assets/pdfjs-test/decoder.js, text/javascript",
    "/assets/pdfjs-test/module.mjs, text/javascript",
    "/assets/pdfjs-test/font.ttf, font/ttf"
  })
  @DisplayName("Dateien der Vorschau kommen mit passendem Typ und bleiben im Zwischenspeicher")
  void deliversPreviewAssets(String path, String type) throws Exception {
    mvc.perform(get(path))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith(type))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Cache-Control", "public, max-age=31536000, immutable"));
  }

  /** Successful requests record no rejection. */
  @Test
  @DisplayName("erfolgreiche Anfrage ohne Sicherheitsereignis")
  void recordsNothingOnSuccess() throws Exception {
    mvc.perform(
            post("/api/test/echo")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Anna\",\"count\":2,\"flag\":true}"))
        .andExpect(status().isOk());

    verify(events, never()).record(argThat(event -> true));
  }

  /**
   * Removes the per-request correlation ID from a response body.
   *
   * @param result the response
   * @return the body without the correlation ID
   * @throws Exception if the body cannot be read
   */
  private static String withoutCorrelationId(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString().replaceAll("\"correlationId\":\"[^\"]*\"", "");
  }

  /** Endpoints that raise each kind of failure, plus a page and a strict JSON request. */
  @TestConfiguration
  static class HardeningTestEndpoints {

    /**
     * Lets all test requests through; headers come only from the web module.
     *
     * @param http security builder
     * @return the filter chain
     * @throws Exception if the chain cannot be built
     */
    @Bean
    SecurityFilterChain openForTest(HttpSecurity http) throws Exception {
      return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
          .csrf(csrf -> csrf.disable())
          .headers(headers -> headers.disable())
          .build();
    }

    /**
     * The test endpoints.
     *
     * @return the controller
     */
    @Bean
    FailureController failureController() {
      return new FailureController();
    }
  }

  /**
   * Strict request body.
   *
   * @param name at most five characters
   * @param count a whole number
   * @param flag a boolean
   */
  record EchoRequest(@Size(max = 5) String name, int count, boolean flag) {}

  /** Raises the failures under test. */
  @RestController
  static class FailureController {

    /**
     * Echoes a valid body.
     *
     * @param request the body
     * @return the values joined by colons
     */
    @PostMapping("/api/test/echo")
    String echo(@Valid @RequestBody EchoRequest request) {
      return request.name() + ":" + request.count() + ":" + request.flag();
    }

    /**
     * Rejects a field.
     *
     * @return never
     */
    @GetMapping("/api/test/invalid")
    String invalid() {
      throw new ValidationFailedException(
          List.of(
              new ValidationFailedException.FieldError("bankAccount.iban", "INVALID_CHECKSUM")));
    }

    /**
     * Raises a conflict.
     *
     * @return never
     */
    @GetMapping("/api/test/conflict")
    String conflict() {
      throw new StateConflictException("STALE_VERSION");
    }

    /**
     * Raises a conflict about a mandate.
     *
     * @return never
     */
    @GetMapping("/api/test/already-created")
    String alreadyCreated() {
      throw new StateConflictException("ALREADY_CREATED", "AAAAAAAAAAAAAAAAAAAAAA");
    }

    /**
     * Denies access like a service check.
     *
     * @return never
     */
    @GetMapping("/api/test/denied")
    String denied() {
      throw new org.springframework.security.access.AccessDeniedException("denied");
    }

    /**
     * Raises "not accessible".
     *
     * @return never
     */
    @GetMapping("/api/test/missing")
    String missing() {
      throw new ResourceNotAccessibleException();
    }

    /**
     * Raises an exhausted usage limit.
     *
     * @return never
     */
    @GetMapping("/api/test/limit")
    String limit() {
      throw new UsageLimitExceededException(UsageKind.MANDATE_READ);
    }

    /**
     * Raises an unexpected error whose message must not leak.
     *
     * @return never
     */
    @GetMapping("/api/test/boom")
    String boom() {
      throw new IllegalStateException("SECRET-MARKER internal details");
    }

    /**
     * Raises a translated database error with code and label whose messages must not leak.
     *
     * @return never
     */
    @GetMapping("/api/test/database")
    String database() {
      MongoException conflict = new MongoException(112, "SECRET-MARKER WriteConflict");
      conflict.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
      throw new DataIntegrityViolationException("SECRET-MARKER translated", conflict);
    }

    /**
     * A page outside the API.
     *
     * @return HTML
     */
    @GetMapping(value = "/seite", produces = MediaType.TEXT_HTML_VALUE)
    String page() {
      return "<p>Seite</p>";
    }
  }
}
