package de.vera.next.identity.internal;

import de.vera.next.identity.SessionTermination;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** Implementation of {@link SessionTermination} on the session collection (FR-055, FR-062). */
@Component
class MongoSessionTermination implements SessionTermination {

  private final SessionDirectory directory;
  private final KnownDevices devices;
  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param directory the sessions of an account
   * @param devices the known devices
   * @param mongo the template
   */
  MongoSessionTermination(SessionDirectory directory, KnownDevices devices, MongoTemplate mongo) {
    this.directory = directory;
    this.devices = devices;
    this.mongo = mongo;
  }

  /**
   * Ends every session of one account and forgets their devices.
   *
   * @param username the user name of the account
   * @return the number of ended sessions
   */
  @Override
  public int terminateFor(String username) {
    return directory.endOthers(username, null);
  }

  /**
   * Ends every session and forgets all known devices.
   *
   * @return the number of ended sessions
   */
  @Override
  public int terminateAll() {
    long ended =
        mongo
            .getCollection(SessionConfiguration.COLLECTION)
            .deleteMany(new Document())
            .getDeletedCount();
    devices.forgetAll();
    return Math.toIntExact(ended);
  }
}
