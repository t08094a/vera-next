package de.vera.next.retention;

import de.vera.next.VeraApplication;
import de.vera.next.retention.internal.RetentionCommand;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

/**
 * Entry point of the retention process, without web server (spec 004; ADR 0010; research R1).
 *
 * <p>Started daily by the scheduler of the platform with {@code run}, by the operator with {@code
 * status} or {@code restored}. Connects with the database role {@code veraRetention} given by
 * {@value #RETENTION_URI}; without it the process does not start. The web application never has
 * these credentials.
 */
public final class RetentionApplication {

  /** Environment variable with the connection of the retention role. */
  public static final String RETENTION_URI = "VERA_RETENTION_MONGODB_URI";

  /** Exit code for a wrong call or a missing connection. */
  static final int USAGE_ERROR = 2;

  /** Not instantiable. */
  private RetentionApplication() {}

  /**
   * Runs one command.
   *
   * @param args {@code run}, {@code status} or {@code restored}
   */
  @SuppressWarnings("SystemOut") // usage text of a command line tool
  public static void main(String[] args) {
    RetentionCommand command;
    try {
      command = RetentionCommand.parse(List.of(args));
    } catch (IllegalArgumentException usage) {
      System.err.println(usage.getMessage());
      System.exit(USAGE_ERROR);
      return;
    }
    String uri = System.getenv(RETENTION_URI);
    if (uri == null || uri.isBlank()) {
      System.err.println(RETENTION_URI + " fehlt: Verbindung mit der Rolle veraRetention");
      System.exit(USAGE_ERROR);
      return;
    }
    Map<String, Object> properties = new HashMap<>(command.properties());
    properties.put("spring.mongodb.uri", uri);
    System.exit(SpringApplication.exit(start(properties)));
  }

  /** Name of the property source of the process. */
  static final String PROPERTY_SOURCE = "retentionProcess";

  /**
   * Starts the context of the retention process: no web server, no scheduled jobs of the web
   * application and no start-up work on collections the role may not use.
   *
   * <p>The properties take precedence over every other source. Otherwise a connection of the web
   * application in the same environment (profile {@code local}, {@code SPRING_MONGODB_URI}) would
   * replace the role {@code veraRetention}.
   *
   * @param properties command and connection
   * @return the context after the command ran
   */
  static ConfigurableApplicationContext start(Map<String, Object> properties) {
    Map<String, Object> all = new HashMap<>(properties);
    all.put("vera.archiving.enabled", "false");
    all.put("vera.registration-expiry.enabled", "false");
    all.put("vera.identity.migrations.enabled", "false");
    all.put(RetentionCommand.PROCESS, "true");
    return new SpringApplicationBuilder(VeraApplication.class)
        .web(WebApplicationType.NONE)
        .initializers(context ->
            context
                .getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource(PROPERTY_SOURCE, all)))
        .run();
  }
}
