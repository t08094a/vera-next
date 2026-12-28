package de.vera.next.monitoring;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import de.vera.next.support.MongoTestSupport;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Without any setting the application offers no metrics (035 FR-005, US2 scenario 1). */
@SpringBootTest(
    classes = VeraApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.prometheus.metrics.export.enabled=true")
class MonitoringDisabledIT {

  @Autowired private Environment environment;

  /**
   * Connects the application to the test database.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** No second port opens, and the port of the application knows no metrics. */
  @Test
  @DisplayName("ohne Einstellung kein Anschluss und keine Messwerte")
  void offByDefault() throws Exception {
    assertThat(environment.getProperty("management.server.port")).isEqualTo("-1");
    assertThat(environment.getProperty("local.management.port")).isNull();
    try (HttpClient client = HttpClient.newHttpClient()) {
      HttpResponse<String> response =
          client.send(
              HttpRequest.newBuilder(
                      URI.create(
                          "http://localhost:"
                              + environment.getProperty("local.server.port")
                              + "/actuator/prometheus"))
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode()).isIn(401, 403, 404);
      assertThat(response.body()).doesNotContain("jvm_");
    }
  }
}
