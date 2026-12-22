package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Version 1 for mandates from before the versioning (020 research R8; tasks.md T015). */
class VersionBootstrapIT extends MandateIntegrationTest {

  @Autowired private VersionBootstrap bootstrap;

  /** A mandate without versions and without open version gets a closed version 1, once. */
  @Test
  @DisplayName("Bestand ohne Version erhält abgeschlossene V1, wiederholbar ohne Doppel")
  void createsFirstVersionOnce() throws Exception {
    TrustedPerson person = loggedIn();
    String old = createMandate(person);
    String current = createMandate(person);
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", old), new Document("$unset", new Document("openVersion", "")));

    assertThat(bootstrap.run()).isEqualTo(1);
    assertThat(bootstrap.run()).isZero();

    Document version =
        mongo.getCollection("mandate_versions").find(new Document("mandateId", old)).first();
    assertThat(version).isNotNull();
    assertThat(version.getInteger("number")).isEqualTo(1);
    assertThat(version.getString("validFrom")).isEqualTo("2026-01-01");
    assertThat(version.getString("kind")).isEqualTo("NEW");
    assertThat(count("mandate_versions", new Document("mandateId", current))).isZero();
    assertThat(
            count(
                "change_log",
                new Document("subjectId", old)
                    .append("action", "VERSION_CLOSED")
                    .append("actorId", new Document("$exists", false))))
        .isEqualTo(1);
  }
}
