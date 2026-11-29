package de.vera.next.identity.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Indexes of the identity collections (data-model.md): unique user names, handles and passkeys, TTL
 * of waiting times and known devices. Created at start, before requests are served.
 */
@Component
class IdentityIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  IdentityIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; identical existing indexes stay unchanged. */
  @Override
  public void start() {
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
