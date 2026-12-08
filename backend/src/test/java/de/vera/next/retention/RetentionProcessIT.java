package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.VeraApplication;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The retention process starts with the restricted role {@code veraRetention} and runs a command
 * (tasks.md T018, research R1, R2): no start-up work may touch accounts, sessions or other
 * collections outside the role.
 */
@SpringBootTest(
    classes = VeraApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "vera.retention.process=true",
      "vera.retention.command=STATUS",
      "vera.archiving.enabled=false",
      "vera.registration-expiry.enabled=false",
      "vera.identity.migrations.enabled=false"
    })
@Import(IdentityTestSupport.class)
@ExtendWith(OutputCaptureExtension.class)
class RetentionProcessIT {

  @Autowired private ApplicationContext context;

  /**
   * Connects as the retention user.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerRetentionConnection(registry);
  }

  /**
   * Startet mit der Rolle veraRetention und beendet status mit 0.
   *
   * @param output the output
   */
  @Test
  @DisplayName("startet mit der Rolle veraRetention und beendet status mit 0")
  void startsWithRetentionRole(CapturedOutput output) {
    assertThat(context.getBeansOfType(ExitCodeGenerator.class).values())
        .singleElement()
        .extracting(ExitCodeGenerator::getExitCode)
        .isEqualTo(0);
    assertThat(output.getOut()).contains("Letzter Lauf");
  }
}
