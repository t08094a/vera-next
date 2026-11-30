package de.vera.next.mandate;

import de.vera.next.support.MongoTestSupport;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base of the integration tests of the mandates, connected with the database role of the
 * application (deploy/mongodb/app-role.js).
 */
public abstract class MandateIntegrationTest extends MandateIntegrationSupport {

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
