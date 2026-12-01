package de.vera.next.maintenance;

import de.vera.next.VeraApplication;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Entry point of the maintenance tool, without web server (FR-046, FR-055;
 * docs/operations/maintenance.md).
 *
 * <p>Starts the application context of VERA next without web server and without scheduled
 * archiving, connected with the database role {@code veraMaintenance} given by {@code
 * VERA_MAINTENANCE_MONGODB_URI}, runs one command and exits with 0 after success.
 */
public final class MaintenanceApplication {

  /** Environment variable with the connection of the maintenance role. */
  static final String MAINTENANCE_URI = "VERA_MAINTENANCE_MONGODB_URI";

  /** Not instantiable. */
  private MaintenanceApplication() {}

  /**
   * Runs one maintenance command.
   *
   * @param args the command, see {@link MaintenanceCommand}
   */
  @SuppressWarnings("SystemOut") // usage text of a command line tool
  public static void main(String[] args) {
    MaintenanceCommand command;
    try {
      command = MaintenanceCommand.parse(List.of(args));
    } catch (IllegalArgumentException usage) {
      System.err.println(usage.getMessage());
      System.exit(2);
      return;
    }
    String uri = System.getenv(MAINTENANCE_URI);
    if (uri == null || uri.isBlank()) {
      System.err.println(MAINTENANCE_URI + " fehlt: Verbindung mit der Rolle veraMaintenance");
      System.exit(2);
      return;
    }
    Map<String, Object> properties = new HashMap<>(command.properties());
    properties.put("spring.mongodb.uri", uri);
    System.exit(SpringApplication.exit(start(properties)));
  }

  /**
   * Starts the context of the maintenance tool.
   *
   * @param properties the command and connection
   * @return the context after the command ran
   */
  static ConfigurableApplicationContext start(Map<String, Object> properties) {
    Map<String, Object> all = new HashMap<>(properties);
    all.put("vera.archiving.enabled", "false");
    all.put("vera.registration-expiry.enabled", "false");
    return new SpringApplicationBuilder(VeraApplication.class)
        .web(WebApplicationType.NONE)
        .properties(all)
        .run();
  }
}
