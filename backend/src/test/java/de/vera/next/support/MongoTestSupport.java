package de.vera.next.support;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import java.io.IOException;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import org.bson.Document;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * MongoDB for integration tests, set up exactly like the local environment (tasks.md T012).
 *
 * <p>One container per test run: the same image as {@code compose.yaml}, a single-node replica set
 * with authentication (transactions need a replica set, research R8) and the application role from
 * {@code deploy/mongodb/app-role.js} (research R9). Tests connect as the application user, so
 * missing privileges show up in tests as they would in production; only {@link #resetDatabase()}
 * uses the administrator, because the application may not remove change log entries.
 *
 * <p>The TTL monitor is switched off: test clocks differ from real time, and records must not
 * disappear during a test.
 */
public final class MongoTestSupport {

  /** Same image and digest as in {@code compose.yaml}. */
  private static final DockerImageName IMAGE =
      DockerImageName.parse(
              "mongo:8.0.38@sha256:479e85ced54ffb8a40dade1dcde2da2a9ae858515b9415e9cc54bfb8f0575d01")
          .asCompatibleSubstituteFor("mongo");

  /** Directory with the database scripts, relative to the backend project directory. */
  private static final Path SCRIPTS = Path.of("..", "deploy", "mongodb");

  /** Name of the application database. */
  public static final String DATABASE = "vera";

  private static final int PORT = 27017;
  private static final int PASSWORD_BYTES = 16;
  private static final Duration SETUP_TIMEOUT = Duration.ofMinutes(2);
  private static final Duration POLL_INTERVAL = Duration.ofMillis(500);

  private static final String ROOT_PASSWORD = randomPassword();
  private static final String APP_PASSWORD = randomPassword();

  /** Password of the maintenance user of this run. */
  private static final String MAINTENANCE_PASSWORD = randomPassword();

  /** Password of the retention user of this run (feature 004). */
  private static final String RETENTION_PASSWORD = randomPassword();

  private static final GenericContainer<?> CONTAINER = createContainer();

  /** Not instantiable; all members are static. */
  private MongoTestSupport() {}

  /** Starts the container on first use and waits until the replica set and the role are ready. */
  public static synchronized void start() {
    if (!CONTAINER.isRunning()) {
      CONTAINER.start();
      awaitReplicaSetAndRole();
    }
  }

  /**
   * Registers the connection of the application user for a Spring test context.
   *
   * @param registry the registry of {@code @DynamicPropertySource}
   */
  public static void registerApplicationConnection(DynamicPropertyRegistry registry) {
    start();
    registry.add("spring.mongodb.uri", MongoTestSupport::applicationConnectionString);
  }

  /**
   * Connects an application context as the maintenance tool, with role {@code veraMaintenance} of
   * {@code deploy/mongodb/maintenance-role.js}.
   *
   * @param registry the properties of the test context
   */
  public static void registerMaintenanceConnection(DynamicPropertyRegistry registry) {
    start();
    registry.add(
        "spring.mongodb.uri",
        () -> connectionString("vera_maintenance", MAINTENANCE_PASSWORD, DATABASE));
  }

  /**
   * Connects an application context as the retention run, with role {@code veraRetention} of {@code
   * deploy/mongodb/retention-role.js} (feature 004, research R2).
   *
   * @param registry the properties of the test context
   */
  public static void registerRetentionConnection(DynamicPropertyRegistry registry) {
    start();
    registry.add("spring.mongodb.uri", MongoTestSupport::retentionConnectionString);
  }

  /**
   * Returns the connection string of the retention user.
   *
   * @return connection string to database {@value #DATABASE}
   */
  public static String retentionConnectionString() {
    start();
    return connectionString("vera_retention", RETENTION_PASSWORD, DATABASE);
  }

  /**
   * Returns the connection string of the application user with the restricted role.
   *
   * @return connection string to database {@value #DATABASE}
   */
  public static String applicationConnectionString() {
    start();
    return connectionString("vera_app", APP_PASSWORD, DATABASE);
  }

  /**
   * Opens a client with administrator rights, for test setup and inspection only.
   *
   * @return a new client; the caller closes it
   */
  public static MongoClient openAdministratorClient() {
    start();
    return MongoClients.create(connectionString("root", ROOT_PASSWORD, "admin"));
  }

  /**
   * Opens a client with administrator rights that writes UUIDs like the application (standard
   * representation), for test data of other modules (feature 004).
   *
   * @return a new client; the caller closes it
   */
  public static MongoClient openAdministratorClientWithUuids() {
    start();
    return MongoClients.create(
        com.mongodb.MongoClientSettings.builder()
            .applyConnectionString(
                new com.mongodb.ConnectionString(connectionString("root", ROOT_PASSWORD, "admin")))
            .uuidRepresentation(org.bson.UuidRepresentation.STANDARD)
            .build());
  }

  /**
   * Removes all documents of the application database, including append-only collections, so each
   * test starts from an empty database. Collections and their indexes stay, as in production, where
   * the application creates indexes once at start. Afterwards the database holds only the test
   * organisation ({@link #testOrganisation()}), as every instance in operation does.
   */
  public static void resetDatabase() {
    try (MongoClient client = openAdministratorClient()) {
      MongoDatabase database = client.getDatabase(DATABASE);
      for (String name : database.listCollectionNames()) {
        if (!name.startsWith("system.")) {
          database.getCollection(name).deleteMany(new Document());
        }
      }
      database.getCollection("organisation").insertOne(testOrganisation());
      database.getCollection("organisation").insertOne(testLetterhead());
    }
  }

  /**
   * Removes the letterhead that {@link #resetDatabase()} creates, for tests of an instance whose
   * administrator has not maintained it yet (021 FR-021).
   */
  public static void removeLetterhead() {
    try (MongoClient client = openAdministratorClient()) {
      client
          .getDatabase(DATABASE)
          .getCollection("organisation")
          .deleteOne(new Document("_id", "letterhead"));
    }
  }

  /**
   * Builds the complete letterhead every test database starts with: without it no mandate can be
   * created (021 FR-021). All values are invented.
   *
   * @return the stored document
   */
  public static Document testLetterhead() {
    java.util.Date created = java.util.Date.from(java.time.Instant.parse("2026-01-01T00:00:00Z"));
    return new Document("_id", "letterhead")
        .append("version", 1L)
        .append("website", "www.example.org")
        .append("managerName", "Gerda Geschäftsführung")
        .append("officeAddress", "Beispielweg 1, 12345 Musterstadt")
        .append("officePhone", "01234 5678")
        .append("chairman", "Max Vorsitz")
        .append("board", "Anna Zweit")
        .append("bankAccountHolder", "Testverein für Brandfälle")
        .append("bankIban", "DE02120300000000202051")
        .append("bankName", "Beispielbank")
        .append("mutualityText", "Inhaltsversicherung auf Gegenseitigkeit.")
        .append("taxNoticeText", "Steuern sind enthalten.")
        .append("receiptText", "Unterlagen erhalten.")
        .append("lastChangedAt", created)
        .append("lastChangedBy", "test")
        .append("lastChangedByName", "test");
  }

  /**
   * Removes the organisation that {@link #resetDatabase()} creates, for tests of an instance
   * without organisation (006 US1).
   */
  public static void removeOrganisation() {
    try (MongoClient client = openAdministratorClient()) {
      client.getDatabase(DATABASE).getCollection("organisation").deleteMany(new Document());
    }
  }

  /**
   * Builds the organisation every test database starts with, as on an instance in operation (006
   * FR-004: without it no invitation code can be created).
   *
   * @return the stored document
   */
  public static Document testOrganisation() {
    java.util.Date created = java.util.Date.from(java.time.Instant.parse("2026-01-01T00:00:00Z"));
    return new Document("_id", "organisation")
        .append("name", "Testverein für Brandfälle")
        .append("shortName", "Testverein")
        .append(
            "accessContact",
            new Document("label", "Geschäftsstelle").append("email", "zugang@example.org"))
        .append("version", 0L)
        .append("createdAt", created)
        .append("createdBy", "test")
        .append("createdByName", "test")
        .append("lastChangedAt", created)
        .append("lastChangedBy", "test")
        .append("lastChangedByName", "test");
  }

  /**
   * Builds a connection string to the mapped port.
   *
   * @param user the database user
   * @param password the user's password
   * @param authenticationDatabase database that holds the user
   * @return the connection string with direct connection to the single node
   */
  private static String connectionString(
      String user, String password, String authenticationDatabase) {
    return "mongodb://%s:%s@%s:%d/%s?authSource=%s&directConnection=true"
        .formatted(
            user,
            password,
            CONTAINER.getHost(),
            CONTAINER.getMappedPort(PORT),
            DATABASE,
            authenticationDatabase);
  }

  /**
   * Configures the container like the {@code mongodb} service in {@code compose.yaml}.
   *
   * @return the container, not yet started
   */
  @SuppressWarnings("resource") // Closed by the Testcontainers resource reaper after the run.
  private static GenericContainer<?> createContainer() {
    return new GenericContainer<>(IMAGE)
        .withExposedPorts(PORT)
        .withEnv("MONGO_INITDB_ROOT_USERNAME", "root")
        .withEnv("MONGO_INITDB_ROOT_PASSWORD", ROOT_PASSWORD)
        .withEnv("MONGO_APP_PASSWORD", APP_PASSWORD)
        .withEnv("MONGO_MAINTENANCE_PASSWORD", MAINTENANCE_PASSWORD)
        .withEnv("MONGO_RETENTION_PASSWORD", RETENTION_PASSWORD)
        .withCopyFileToContainer(
            MountableFile.forHostPath(SCRIPTS.resolve("entrypoint.sh"), 0755),
            "/deploy/mongodb/entrypoint.sh")
        .withCopyFileToContainer(
            MountableFile.forHostPath(SCRIPTS.resolve("init-replica-set.js")),
            "/deploy/mongodb/init-replica-set.js")
        .withCopyFileToContainer(
            MountableFile.forHostPath(SCRIPTS.resolve("app-role.js")),
            "/deploy/mongodb/app-role.js")
        .withCopyFileToContainer(
            MountableFile.forHostPath(SCRIPTS.resolve("maintenance-role.js")),
            "/deploy/mongodb/maintenance-role.js")
        .withCopyFileToContainer(
            MountableFile.forHostPath(SCRIPTS.resolve("retention-role.js")),
            "/deploy/mongodb/retention-role.js")
        .withCreateContainerCmdModifier(
            command -> command.withEntrypoint("/bin/bash", "/deploy/mongodb/entrypoint.sh"))
        // The TTL monitor works on real time, while tests set their own clock (often before the
        // real
        // date); it would remove counters and provisional records in the middle of a test. Tests
        // only
        // check that the TTL indexes exist; the deletion itself is MongoDB's (002 security review).
        .withCommand(
            "mongod",
            "--replSet",
            "rs0",
            "--keyFile",
            "/data/keyfile",
            "--bind_ip_all",
            "--setParameter",
            "ttlMonitorEnabled=false")
        .waitingFor(Wait.forLogMessage(".*Waiting for connections.*", 2))
        .withStartupTimeout(SETUP_TIMEOUT);
  }

  /**
   * Runs {@code init-replica-set.js} until it reports a writable primary with the role in place, as
   * the health check in {@code compose.yaml} does.
   */
  private static void awaitReplicaSetAndRole() {
    Instant deadline = Instant.now().plus(SETUP_TIMEOUT);
    String lastOutput = "";
    while (Instant.now().isBefore(deadline)) {
      ExecResult result = runSetupScript();
      if (result.getExitCode() == 0) {
        return;
      }
      lastOutput = result.getStdout() + result.getStderr();
      sleep(POLL_INTERVAL);
    }
    throw new IllegalStateException("MongoDB replica set not ready: " + lastOutput);
  }

  /**
   * Executes the setup script once inside the container as administrator.
   *
   * @return the result of mongosh
   */
  private static ExecResult runSetupScript() {
    try {
      return CONTAINER.execInContainer(
          "mongosh",
          "--quiet",
          "--norc",
          "mongodb://root:%s@localhost:%d/admin?directConnection=true"
              .formatted(ROOT_PASSWORD, PORT),
          "--file",
          "/deploy/mongodb/init-replica-set.js");
    } catch (IOException e) {
      throw new IllegalStateException("mongosh could not be executed", e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while setting up MongoDB", e);
    }
  }

  /**
   * Waits between two attempts.
   *
   * @param duration time to wait
   */
  private static void sleep(Duration duration) {
    try {
      Thread.sleep(duration);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while setting up MongoDB", e);
    }
  }

  /**
   * Creates a random password for one test run.
   *
   * @return hexadecimal password
   */
  private static String randomPassword() {
    byte[] bytes = new byte[PASSWORD_BYTES];
    new SecureRandom().nextBytes(bytes);
    return HexFormat.of().formatHex(bytes);
  }
}
