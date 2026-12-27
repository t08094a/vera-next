package de.vera.next.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.config.ScheduledTaskHolder;

/**
 * Access to the metrics and their content over real ports (035 FR-001 to FR-009, SC-003, SC-004;
 * specs/035-monitoring/contracts/metrics.md).
 */
@SpringBootTest(
    classes = VeraApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "management.server.port=0",
      "vera.monitoring.token=" + MetricsEndpointIT.TOKEN,
      // Tests switch the export off by default.
      "management.prometheus.metrics.export.enabled=true"
    })
class MetricsEndpointIT extends MandateIntegrationTest {

  /** Test value only. */
  static final String TOKEN = "Testtoken-0123456789-0123456789-0123456789";

  private static final String METRICS = "/actuator/prometheus";

  /** Every metric family the application may expose (positive list, FR-004). */
  private static final Pattern ALLOWED =
      Pattern.compile(
          "(http_server_requests|tasks_scheduled_execution|mongodb_driver|logback|jvm|process"
              + "|system|vera)_.*");

  @Autowired private Environment environment;
  @Autowired private List<ScheduledTaskHolder> scheduled;

  /**
   * Sends a request to one of the two ports.
   *
   * @param port the property with the port
   * @param path the path
   * @param authorization the header, or null
   * @return the response
   * @throws Exception if the request fails
   */
  private HttpResponse<String> request(String port, String path, String authorization)
      throws Exception {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(
            URI.create("http://localhost:" + environment.getProperty(port) + path));
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
  }

  /**
   * Reads the metrics with the token.
   *
   * @return the text in the format of Prometheus
   * @throws Exception if the request fails
   */
  private String scrape() throws Exception {
    HttpResponse<String> response = request("local.management.port", METRICS, "Bearer " + TOKEN);
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
    return response.body();
  }

  /**
   * The value of one series.
   *
   * @param metrics the metrics
   * @param series name and labels as written by Prometheus
   * @return the value
   */
  private static double value(String metrics, String series) {
    Matcher line =
        Pattern.compile("^" + Pattern.quote(series) + " (\\S+)$", Pattern.MULTILINE)
            .matcher(metrics);
    assertThat(line.find()).as(series).isTrue();
    return Double.parseDouble(line.group(1));
  }

  /** Only the token opens the metrics; every other attempt gets an empty 401. */
  @Test
  @DisplayName("Messwerte nur mit dem richtigen Token")
  void needsToken() throws Exception {
    assertThat(scrape()).contains("jvm_memory_used_bytes");
    for (String authorization :
        new String[] {
          null,
          "",
          "Bearer",
          "Bearer ",
          "Bearer falsch",
          "Bearer " + TOKEN + "x",
          "Bearer " + TOKEN.substring(1),
          TOKEN,
          "Basic " + TOKEN
        }) {
      HttpResponse<String> response = request("local.management.port", METRICS, authorization);
      assertThat(response.statusCode()).as(authorization).isEqualTo(401);
      assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
      assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
      assertThat(response.body()).as(authorization).isEmpty();
    }
  }

  /** The port is for reading: even with the token a writing request is refused. */
  @Test
  @DisplayName("schreibende Anfragen abgelehnt, auch mit Token")
  void refusesWriting() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create(
                    "http://localhost:"
                        + environment.getProperty("local.management.port")
                        + METRICS))
            .header("Authorization", "Bearer " + TOKEN)
            .POST(HttpRequest.BodyPublishers.noBody())
            .build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode()).isEqualTo(401);
      assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
      assertThat(response.body()).isEmpty();
    }
  }

  /** The port offers nothing else, and the port of the application offers no metrics. */
  @Test
  @DisplayName("keine weiteren Endpunkte, keine Messwerte am Anschluss der Anwendung")
  void offersNothingElse() throws Exception {
    for (String path :
        List.of(
            "/actuator",
            "/actuator/env",
            "/actuator/health",
            "/actuator/heapdump",
            "/actuator/metrics",
            "/actuator/loggers",
            "/api/organisation",
            "/index.html",
            "/")) {
      HttpResponse<String> response = request("local.management.port", path, "Bearer " + TOKEN);
      assertThat(response.statusCode()).as(path).isIn(401, 403, 404);
      assertThat(response.body()).as(path).doesNotContain("_links").doesNotContain("java.home");
    }
    HttpResponse<String> application = request("local.server.port", METRICS, "Bearer " + TOKEN);
    assertThat(application.statusCode()).isIn(401, 403, 404);
    assertThat(application.body()).doesNotContain("jvm_");
  }

  /** Dashboard and alerts find every metric with the labels of the contract. */
  @Test
  @DisplayName("alle Messwerte des Vertrags mit ihren Bezeichnungen, sonst keine")
  void exposesTheContract() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);
    scheduled.stream()
        .flatMap(holder -> holder.getScheduledTasks().stream())
        .filter(task -> task.toString().contains("ArchivingJob"))
        .forEach(task -> task.getTask().getRunnable().run());

    String metrics = scrape();

    for (Map.Entry<String, List<String>> expected :
        Map.of(
                "http_server_requests_seconds_bucket",
                List.of(
                    "uri=\"/api/mandates\"",
                    "method=\"POST\"",
                    "status=\"201\"",
                    "outcome=\"SUCCESS\"",
                    "le=\"0.5\""),
                "http_server_requests_seconds_count",
                List.of("uri=\"/api/mandates\""),
                "tasks_scheduled_execution_seconds_count",
                List.of(
                    "code_namespace=\"de.vera.next.mandate.internal.ArchivingJob\"",
                    "code_function=\"hourly\"",
                    "outcome=\"SUCCESS\""),
                "mongodb_driver_commands_seconds_count",
                List.of("collection=\"mandates\"", "command=\"insert\"", "status=\"SUCCESS\""),
                "mongodb_driver_commands_seconds_sum",
                List.of("collection=\"mandates\""),
                "mongodb_driver_pool_size",
                List.of("server_address="),
                "mongodb_driver_pool_checkedout",
                List.of("server_address="),
                "mongodb_driver_pool_waitqueuesize",
                List.of("server_address="),
                "logback_events_total",
                List.of("level=\"error\""),
                "jvm_memory_used_bytes",
                List.of("area=\"heap\""))
            .entrySet()) {
      assertThat(metrics.lines())
          .as(expected.getKey())
          .anyMatch(line ->
              line.startsWith(expected.getKey() + "{")
                  && expected.getValue().stream().allMatch(line::contains));
    }
    assertThat(metrics)
        .contains("jvm_memory_max_bytes{area=\"heap\"")
        .contains("mongodb_driver_pool_checkoutfailed_total{")
        .contains("jvm_threads_live_threads ")
        .contains("process_cpu_usage ");
    assertThat(value(metrics, "vera_security_events_unrecorded_total")).isZero();
    assertThat(
            metrics
                .lines()
                .filter(line -> line.startsWith("# TYPE "))
                .map(line -> line.split(" ", -1)[2]))
        .isNotEmpty()
        .allMatch(name -> ALLOWED.matcher(name).matches());
  }

  /** A failed login raises its counter; neither account, input, path nor mandate appears. */
  @Test
  @DisplayName("Fehlversuch zählt, Markerwerte erscheinen nicht")
  void countsWithoutPersonalData() throws Exception {
    String failed = "vera_security_events_total{type=\"LOGIN_FAILED\"}";
    double before = value(scrape(), failed);
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String session = person.browser().sessionCookie().getValue();
    assertThat(new LoginBrowser(mvc).login("markerkonto7q", IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(401);
    get(person, "/api/mandates/" + mandate);
    get(person, "/api/mandates/MarkerPfad7qAAAAAAAAAA");
    get(person, "/MarkerPfad7q/unbekannt?name=MarkerAbfrage7q");
    request("local.server.port", "/MarkerPfad7q/ohne-anmeldung", null);

    String metrics = scrape();

    assertThat(value(metrics, failed)).isEqualTo(before + 1);
    assertThat(metrics)
        .doesNotContainIgnoringCase("marker")
        .doesNotContain(mandate)
        .doesNotContain(session)
        .doesNotContain(person.id().value().toString())
        .doesNotContain(person.username())
        .doesNotContain(MandateTestData.NAME)
        .doesNotContain("127.0.0.1")
        .contains("uri=\"UNKNOWN\"");
  }
}
