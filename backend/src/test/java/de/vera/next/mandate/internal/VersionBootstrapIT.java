package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.organisation.LetterheadCompleted;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.trustedperson.TrustedPersonDetailsCompleted;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Version 1 for mandates from before the versioning (020 research R8; tasks.md T015). */
class VersionBootstrapIT extends MandateIntegrationTest {

  @Autowired private VersionBootstrap bootstrap;

  @Autowired private org.springframework.context.ApplicationEventPublisher events;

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
    // 021 FR-015a: no document while the letterhead lacks a required part.
    MongoTestSupport.removeLetterhead();
    assertThat(bootstrap.createMissingDocuments()).isZero();
    mongo.getCollection("organisation").insertOne(MongoTestSupport.testLetterhead());
    // The version gets its PDF once.
    assertThat(bootstrap.createMissingDocuments()).isEqualTo(1);
    assertThat(bootstrap.createMissingDocuments()).isZero();
    assertThat(count("mandate_version_documents", new Document("mandateId", old))).isEqualTo(1);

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

  /**
   * Storing a complete letterhead creates the missing documents in the background, without restart
   * (021 FR-015a).
   */
  @Test
  @DisplayName("vollständiger Briefkopf gespeichert: fehlende Dokumente entstehen ohne Neustart")
  void afterLetterhead() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id), new Document("$unset", new Document("openVersion", "")));
    MongoTestSupport.removeLetterhead();
    bootstrap.run();
    assertThat(bootstrap.createMissingDocuments()).isZero();
    mongo.getCollection("organisation").insertOne(MongoTestSupport.testLetterhead());

    events.publishEvent(new LetterheadCompleted());

    long deadline = System.nanoTime() + java.time.Duration.ofSeconds(10).toNanos();
    while (count("mandate_version_documents", new Document("mandateId", id)) == 0
        && System.nanoTime() < deadline) {
      Thread.sleep(50);
    }
    assertThat(count("mandate_version_documents", new Document("mandateId", id))).isEqualTo(1);
  }

  /**
   * A missing document waits while its trusted person lacks name and phone; once she stores them,
   * it is created without restart and shows her details at that time (023 FR-008, research R5).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: fehlendes Dokument wartet auf Name und Telefon, entsteht danach ohne Neustart")
  void waitsForTrustedPersonDetails() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id), new Document("$unset", new Document("openVersion", "")));
    bootstrap.run();
    try (com.mongodb.client.MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("trusted_person_details")
          .deleteOne(new Document("_id", person.id().value().toString()));
    }
    assertThat(bootstrap.createMissingDocuments()).isZero();

    storeDetails(person.id(), person.username());
    events.publishEvent(new TrustedPersonDetailsCompleted(person.id()));

    long deadline = System.nanoTime() + java.time.Duration.ofSeconds(10).toNanos();
    while (count("mandate_version_documents", new Document("mandateId", id)) == 0
        && System.nanoTime() < deadline) {
      Thread.sleep(50);
    }
    assertThat(count("mandate_version_documents", new Document("mandateId", id))).isEqualTo(1);
  }

  /** A reduced version gets no document: its snapshot no longer holds what it showed. */
  @Test
  @DisplayName("gekürzte Version erhält kein Dokument")
  void reducedVersionGetsNone() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id), new Document("$unset", new Document("openVersion", "")));
    bootstrap.run();
    try (com.mongodb.client.MongoClient admin =
        MongoTestSupport.openAdministratorClientWithUuids()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("mandate_versions")
          .updateOne(
              new Document("mandateId", id),
              new Document(
                  "$set", new Document("reducedAt", java.util.Date.from(clock.instant()))));
    }

    assertThat(bootstrap.createMissingDocuments()).isZero();
  }
}
