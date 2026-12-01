package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.List;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Moves the single role of accounts from 001 into the set of roles of 002 (data-model.md:
 * accounts.roles). Idempotent; runs at every start before requests are served.
 */
@Component
public class RoleMigration {

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  RoleMigration(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Migrates all accounts that still carry the field {@code role}.
   *
   * @return the number of migrated accounts
   */
  public long migrate() {
    return mongo
        .updateMulti(
            Query.query(where("role").exists(true).and("roles").exists(false)),
            AggregationUpdate.update().set("roles").toValue(List.of("$role")).unset("role"),
            AccountRepository.COLLECTION)
        .getModifiedCount();
  }
}
