package de.vera.next.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.OutputStreamAppender;
import de.vera.next.VeraApplication;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.support.LoginBrowser;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The log as Splunk receives it (035 FR-014, FR-017): one JSON object per line, written by the same
 * encoder and format as in production ({@code logging.structured.format.console: ecs}).
 */
@SpringBootTest(classes = VeraApplication.class)
class StructuredLogIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String PASSWORD = "Markerkennwort 7q, falsch";

  @Autowired private Environment environment;

  private final ByteArrayOutputStream output = new ByteArrayOutputStream();
  private final OutputStreamAppender<ILoggingEvent> appender = new OutputStreamAppender<>();

  /** Adds an output in the format of production; the tests themselves log plain text. */
  @BeforeEach
  void captureProductionFormat() {
    Logger root = root();
    LoggerContext context = root.getLoggerContext();
    context.putObject(Environment.class.getName(), environment);
    StructuredLogEncoder encoder = new StructuredLogEncoder();
    encoder.setContext(context);
    encoder.setFormat("ecs");
    encoder.start();
    appender.setContext(context);
    appender.setEncoder(encoder);
    appender.setOutputStream(output);
    appender.start();
    root.addAppender(appender);
  }

  /** Removes the output. */
  @AfterEach
  void removeOutput() {
    root().detachAppender(appender);
    appender.stop();
  }

  /**
   * The root logger.
   *
   * @return the logger
   */
  private static Logger root() {
    return (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
  }

  /** The line of a failed login carries the ID of the response, and no input. */
  @Test
  @DisplayName("Fehlversuch: eine JSON-Zeile mit der Korrelations-ID der Antwort, ohne Eingaben")
  void writesOneJsonObjectPerLine() throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    ObjectNode login =
        JSON.createObjectNode().put("username", "markerkonto7q").put("password", PASSWORD);

    MvcResult result = browser.sendJson(post("/api/auth/login"), login.toString());

    assertThat(result.getResponse().getStatus()).isEqualTo(401);
    String id = result.getResponse().getHeader(CorrelationIds.HEADER);
    String text = output.toString(StandardCharsets.UTF_8);
    List<JsonNode> lines =
        text.lines()
            .map(JSON::readTree)
            .filter(line -> line.path("correlationId").asString("").equals(id))
            .toList();
    assertThat(lines).hasSize(1);
    JsonNode line = lines.getFirst();
    assertThat(Instant.parse(line.path("@timestamp").asString())).isBefore(Instant.now());
    assertThat(line.path("log").path("level").asString()).isEqualTo("INFO");
    assertThat(line.path("log").path("logger").asString()).isEqualTo("vera.security");
    assertThat(line.path("event").path("type").asString()).isEqualTo("LOGIN_FAILED");
    assertThat(line.path("message").asString()).startsWith("security_event type=LOGIN_FAILED");
    assertThat(text)
        .doesNotContain("markerkonto7q")
        .doesNotContain(PASSWORD)
        .doesNotContain("127.0.0.1");
  }

  /** Neither account, session nor mandate appears in the log of normal work (035 FR-017). */
  @Test
  @DisplayName("Konto-ID, Sitzungs-ID und Mandatsinhalte fehlen im Log")
  void hidesAccountSessionAndMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    get(person, "/api/mandates/" + mandate);

    String text = output.toString(StandardCharsets.UTF_8);

    assertThat(text)
        .contains("LOGIN_SUCCEEDED")
        .doesNotContain(person.browser().sessionCookie().getValue())
        .doesNotContain(person.browser().csrfCookie().getValue())
        .doesNotContain(person.id().value().toString())
        .doesNotContain(person.username())
        .doesNotContain(MandateTestData.NAME);
  }

  /** A long stack trace stays one readable line: Docker splits lines at 16 KiB. */
  @Test
  @DisplayName("Langer Stacktrace: eine Zeile unter 10 000 Zeichen, die Ursache steht vorn")
  void limitsTheStackTrace() {
    LoggerFactory.getLogger(StructuredLogIT.class).error("deep failure", deepFailure(300));

    List<String> lines =
        output
            .toString(StandardCharsets.UTF_8)
            .lines()
            .filter(line -> line.contains("deep failure"))
            .toList();
    assertThat(lines).hasSize(1);
    assertThat(lines.getFirst().length()).isLessThan(10_000);
    assertThat(JSON.readTree(lines.getFirst()).path("error").path("stack_trace").asString())
        .startsWith("java.lang.IllegalArgumentException");
  }

  /**
   * An exception with a long chain of causes.
   *
   * @param depth number of wrapping exceptions
   * @return the outermost exception
   */
  private static Exception deepFailure(int depth) {
    Exception failure = new IllegalArgumentException("root cause");
    for (int i = 0; i < depth; i++) {
      failure = new IllegalStateException("wrapper", failure);
    }
    return failure;
  }
}
