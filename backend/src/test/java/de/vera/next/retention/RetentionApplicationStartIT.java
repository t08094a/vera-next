package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.support.MongoTestSupport;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * The retention process connects with the role {@code veraRetention} even if the environment
 * configures another connection, for example the profile {@code local} or {@code
 * SPRING_MONGODB_URI} of the web application in the same container (tasks.md T074; research R1, R2;
 * plan T-L1).
 */
class RetentionApplicationStartIT {

  /** Removes the connection of the web application set by the test. */
  @AfterEach
  void clearConnection() {
    System.clearProperty("spring.mongodb.uri");
  }

  /**
   * A connection of the web application in the environment does not win over the retention role.
   */
  @Test
  @DisplayName("Verbindung der Rolle veraRetention hat Vorrang vor der Umgebung")
  void retentionConnectionWins() {
    MongoTestSupport.start();
    System.setProperty("spring.mongodb.uri", MongoTestSupport.applicationConnectionString());
    Map<String, Object> properties =
        new HashMap<>(new RetentionCommand(RetentionCommand.Kind.STATUS).properties());
    properties.put("spring.mongodb.uri", MongoTestSupport.retentionConnectionString());

    try (ConfigurableApplicationContext context = RetentionApplication.start(properties)) {
      assertThat(context.getEnvironment().getProperty("spring.mongodb.uri"))
          .isEqualTo(MongoTestSupport.retentionConnectionString());
      assertThat(SpringApplication.exit(context)).isZero();
    }
  }
}
