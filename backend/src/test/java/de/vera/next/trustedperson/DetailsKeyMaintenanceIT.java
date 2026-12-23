package de.vera.next.trustedperson;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.MandateIntegrationSupport;
import de.vera.next.support.MongoTestSupport;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Key maintenance of the details of trusted persons (023 FR-011, research R3; tasks.md T030;
 * data-model.md: trusted_person_details.dataKey, trusted_person_details.content). Runs with the
 * database role {@code veraMaintenance}, which alone may re-encrypt the change log.
 */
class DetailsKeyMaintenanceIT extends MandateIntegrationSupport {

  @Autowired private TrustedPersonKeyMaintenance maintenance;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /**
   * Details and change log values are re-encrypted with a new key; both stay readable.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Angaben und Verlauf mit neuem Schlüssel, danach weiter lesbar")
  void reencryptsDetailsAndHistory() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    save(person, "09123 1", 0);
    clock.advance(Duration.ofMinutes(1));
    save(person, "09123 2", 1);
    byte[] before = dataKey(person);

    TrustedPersonKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report.reencrypted()).isEqualTo(1);
    assertThat(report.skipped()).isZero();
    assertThat(dataKey(person)).isNotEqualTo(before);
    assertThat(body(get(person, "/api/trusted-person/details"))).contains("09123 2");
    assertThat(body(get(person, "/api/trusted-person/details/history")))
        .contains("09123 1")
        .contains("09123 2");
  }

  /**
   * A change read before the key maintenance fails with a stale version instead of encrypting with
   * the retired key; the details stay readable (code review 023).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Speichern mit dem Stand vor der Schlüsselpflege: STALE_VERSION, Angaben lesbar")
  void changeReadBeforeMaintenanceIsStale() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    save(person, "09123 1", 0);

    maintenance.reencryptAll();
    MvcResult stale = send(person, "09123 2", 1);

    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(stale.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .contains("STALE_VERSION");
    assertThat(body(get(person, "/api/trusted-person/details")))
        .contains("09123 1")
        .contains("\"version\":2");
  }

  /**
   * Unreadable details of one account skip only this account; the run goes on (code review 023).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("nicht lesbare Angaben eines Kontos: übersprungen, Lauf geht weiter")
  void unreadableAccountIsSkipped() throws Exception {
    TrustedPerson damaged = loggedInWithoutDetails();
    TrustedPerson fine = loggedInWithoutDetails();
    save(damaged, "09123 1", 0);
    save(fine, "09123 2", 0);
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("trusted_person_details")
          .updateOne(
              new Document("_id", damaged.id().value().toString()),
              new Document("$set", new Document("content", new Binary(new byte[] {1, 2, 3}))));
    }

    TrustedPersonKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report.reencrypted()).isEqualTo(1);
    assertThat(report.skipped()).isEqualTo(1);
    assertThat(body(get(fine, "/api/trusted-person/details"))).contains("09123 2");
  }

  /**
   * Stores name and phone over HTTP.
   *
   * @param person the logged in person
   * @param phone the phone
   * @param version the version read before
   * @throws Exception if the request fails
   */
  private void save(TrustedPerson person, String phone, long version) throws Exception {
    MvcResult saved = send(person, phone, version);
    assertThat(saved.getResponse().getStatus())
        .as(saved.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .isEqualTo(200);
  }

  /**
   * Sends name and phone over HTTP.
   *
   * @param person the logged in person
   * @param phone the phone
   * @param version the version read before
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult send(TrustedPerson person, String phone, long version) throws Exception {
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.put("/api/trusted-person/details")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Max\",\"phone\":\"" + phone + "\",\"version\":" + version + "}"));
  }

  /**
   * The wrapped data key of a person as stored.
   *
   * @param person the person
   * @return the key bytes
   */
  private static byte[] dataKey(TrustedPerson person) {
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      Document stored =
          admin
              .getDatabase(MongoTestSupport.DATABASE)
              .getCollection("trusted_person_details")
              .find(new Document("_id", person.id().value().toString()))
              .first();
      assertThat(stored).isNotNull();
      return stored.get("dataKey", Binary.class).getData();
    }
  }
}
