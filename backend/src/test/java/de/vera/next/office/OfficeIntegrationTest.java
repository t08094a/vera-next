package de.vera.next.office;

import de.vera.next.support.MongoTestSupport;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Base of the integration tests of the office, connected with the role of the application. */
abstract class OfficeIntegrationTest extends OfficeIntegrationSupport {

  /**
   * Connects the application to the test database.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }
}
