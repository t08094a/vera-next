package de.vera.next.identity.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Indexes of the identity collections (data-model.md): unique user names, handles and passkeys, TTL
 * of waiting times, known devices and provisional records of an account creation (002), the
 * overview of accounts (003), and the migrations of the roles and of the status {@code DISABLED}.
 * Created at start, before requests are served.
 */
@Component
class IdentityIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private final RoleMigration roleMigration;
  private final LockMigration lockMigration;
  private final boolean migrationsEnabled;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param roleMigration migration of the roles of 001
   * @param lockMigration migration of the status {@code DISABLED} into a lock (003)
   * @param migrationsEnabled whether the migrations of accounts run at start; off in the retention
   *     process, whose database role may not read or change accounts (004 research R2)
   */
  IdentityIndexes(
      MongoTemplate mongo,
      RoleMigration roleMigration,
      LockMigration lockMigration,
      @Value("${vera.identity.migrations.enabled:true}") boolean migrationsEnabled) {
    this.mongo = mongo;
    this.roleMigration = roleMigration;
    this.lockMigration = lockMigration;
    this.migrationsEnabled = migrationsEnabled;
  }

  /** Migrates the roles and creates the indexes; identical existing indexes stay unchanged. */
  @Override
  public void start() {
    if (migrationsEnabled) {
      roleMigration.migrate();
      lockMigration.migrate();
    }
    mongo
        .indexOps(AccountRepository.COLLECTION)
        .createIndex(new Index().on("username", Sort.Direction.ASC).unique());
    mongo
        .indexOps(AccountRepository.COLLECTION)
        .createIndex(new Index().on("webAuthnUserHandle", Sort.Direction.ASC).unique());
    mongo
        .indexOps(MongoThrottleStore.COLLECTION)
        .createIndex(new Index().on("expireAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps(KnownDevices.COLLECTION)
        .createIndex(
            new Index()
                .on("tokenHash", Sort.Direction.ASC)
                .on("userId", Sort.Direction.ASC)
                .unique());
    mongo
        .indexOps(KnownDevices.COLLECTION)
        .createIndex(new Index().on("userId", Sort.Direction.ASC));
    mongo
        .indexOps(KnownDevices.COLLECTION)
        .createIndex(new Index().on("expireAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo.indexOps("passkeys").createIndex(new Index().on("userHandle", Sort.Direction.ASC));
    // Feature 002: provisional records of an account creation (data-model.md 002) are removed by
    // the database once their deadline has passed; documents without the field stay.
    mongo
        .indexOps(AccountRepository.COLLECTION)
        .createIndex(
            new Index()
                .on("registrationExpiresAt", Sort.Direction.ASC)
                .expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps("passkeys")
        .createIndex(
            new Index().on("pendingUntil", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps(AccountRepository.COLLECTION)
        .createIndex(
            new Index().on("status", Sort.Direction.ASC).on("registeredAt", Sort.Direction.ASC));
    // Feature 003: overview of accounts and count of capable administrators (data-model.md 003).
    mongo
        .indexOps(AccountRepository.COLLECTION)
        .createIndex(new Index().on("status", Sort.Direction.ASC).on("lock", Sort.Direction.ASC));
    running = true;
  }

  /** Nothing to stop. */
  @Override
  public void stop() {
    running = false;
  }

  /**
   * Tells whether the indexes were created.
   *
   * @return true after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }
}
