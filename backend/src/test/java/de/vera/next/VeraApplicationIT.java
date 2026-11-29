package de.vera.next;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.MongoTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The whole application starts with all modules wired together. */
@SpringBootTest
class VeraApplicationIT {

  @Autowired private ApplicationContext context;

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** The context starts, including the start-up checks in profile "test". */
  @Test
  @DisplayName("Anwendung startet mit allen Modulen")
  void startsWithAllModules() {
    assertThat(context.getBean(StartupSafetyChecks.class)).isNotNull();
  }
}
