package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.FreePositions.Found;
import de.vera.next.mandate.FreePositions.Reading;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Reading the positions without a template of all mandates (048 FR-013, research R3). */
class FreePositionsIT extends MandateIntegrationTest {

  private static final String TEMPLATE = "Pflug_AAAAAAAAAAAAAAAA";

  @Autowired private FreePositions free;

  private TrustedPerson person;

  /**
   * Every test starts with a logged in person.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void logIn() throws Exception {
    person = loggedIn();
  }

  /** Every person's positions count, those with a template and single values do not. */
  @Test
  @DisplayName("freie Positionen aller Vertrauenspersonen mit Betrag mal Anzahl und Wörtern")
  void readsAllPersons() throws Exception {
    mongo.insert(
        new Document("_id", TEMPLATE)
            .append("insuredSum", "deadStock")
            .append("title", "Pflug")
            .append("kind", "GENERAL")
            .append("active", true)
            .append("version", 1L)
            .append("updatedAt", Date.from(clock.instant())),
        "position_templates");
    String mandate = createMandate(person);
    add(person, mandate, "deadStock", "Güllefaß, 5 m³", ",\"quantity\":\"3\"");
    add(
        person,
        mandate,
        "deadStock",
        "Pflug",
        ",\"quantity\":\"1\",\"templateId\":\"" + TEMPLATE + "\"");
    TrustedPerson other = loggedIn();
    add(other, createMandate(other), "livestock", "---", ",\"quantity\":\"1\"");

    Reading reading = free.read();

    assertThat(reading.mandates()).isEqualTo(2);
    assertThat(reading.unreadable()).isZero();
    assertThat(reading.positions()).hasSize(2);
    Found barrel = found(reading, "Güllefaß, 5 m³");
    assertThat(barrel.mandateId()).isEqualTo(mandate);
    assertThat(barrel.insuredSum()).isEqualTo("deadStock");
    assertThat(barrel.group()).isNull();
    assertThat(barrel.words()).containsExactly("guellefass", "5", "m3");
    assertThat(barrel.value()).isEqualByComparingTo("3000");
    assertThat(barrel).hasToString("Found[redacted]");
    assertThat(found(reading, "---").words()).containsExactly("---");
  }

  /** Terminated mandates count until the end of the contract; the open version is what counts. */
  @Test
  @DisplayName("gekündigte Mandate zählen bis zum Vertragsende, offene Versionen mit")
  void runningMandatesOnly() throws Exception {
    String open = createMandate(person);
    add(person, open, "deadStock", "Vor dem Abschluss", "");
    closeVersion(person, open);
    openVersion(person, open);
    add(person, open, "deadStock", "In der offenen Version", "");
    String terminated = with("Gekündigt");
    storeDirectly(terminated, termination("2026-11-29"));
    String ended = with("Beendet");
    storeDirectly(ended, termination("2026-11-28"));
    String archived = with("Archiviert");
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String restricted = with("Eingeschränkt");
    storeDirectly(restricted, mark("restrictedAt"));
    String reduced = with("Gekürzt");
    storeDirectly(reduced, mark("reducedAt"));
    String deleted = with("Gelöscht");
    storeDirectly(deleted, new Document("status", "DELETED"));

    assertThat(free.read().positions())
        .extracting(Found::title)
        .containsExactlyInAnyOrder("Vor dem Abschluss", "In der offenen Version", "Gekündigt");
    assertThat(free.kept(List.of(open, archived, restricted, reduced, deleted, "unbekannt")))
        .containsExactlyInAnyOrder(open, archived, restricted);
  }

  /** Rooms are named by kind; a free group counts as no group, templates do not know it. */
  @Test
  @DisplayName("Raum mit seiner Art, freie Gruppe wie ohne Gruppe")
  void groups() throws Exception {
    String mandate = createMandate(person);
    String free1 = group(mandate, "deadStock", "GENERAL");
    String stable = group(mandate, "deadStock", "CATTLE_STABLE");
    add(person, mandate, "deadStock", "In freier Gruppe", ",\"groupId\":\"" + free1 + "\"");
    add(person, mandate, "deadStock", "Im Stall", ",\"groupId\":\"" + stable + "\"");

    Reading reading = free.read();

    assertThat(found(reading, "In freier Gruppe").group()).isNull();
    assertThat(found(reading, "Im Stall").group()).isEqualTo("CATTLE_STABLE");
  }

  /** One damaged mandate does not hide the others. */
  @Test
  @DisplayName("nicht lesbares Mandat wird gezählt, die übrigen werden gelesen")
  void countsUnreadableMandates() throws Exception {
    with("Lesbar");
    String broken = with("Unlesbar");
    String position = found(free.read(), "Unlesbar").positionId();
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));

    Reading reading = free.read();

    assertThat(reading.positions()).extracting(Found::title).containsExactly("Lesbar");
    assertThat(reading.mandates()).isEqualTo(1);
    assertThat(reading.unreadable()).isEqualTo(1);
    assertThat(free.isFree(broken, position, "deadStock")).isFalse();
  }

  /** Whether a position can be assigned. */
  @Test
  @DisplayName("isFree nur für vorhandene Positionen dieser Summe in ungekürzten Mandaten")
  void tellsWhetherFree() throws Exception {
    String mandate = with("Frei");
    String position = found(free.read(), "Frei").positionId();

    assertThat(free.isFree(mandate, position, "deadStock")).isTrue();
    assertThat(free.isFree(mandate, position, "livestock")).isFalse();
    assertThat(free.isFree(mandate, "andere", "deadStock")).isFalse();
    assertThat(free.isFree("unbekannt", position, "deadStock")).isFalse();
    storeDirectly(mandate, mark("restrictedAt"));
    assertThat(free.isFree(mandate, position, "deadStock")).isFalse();
  }

  /**
   * Creates a mandate with one free position.
   *
   * @param title the title
   * @return the mandate
   * @throws Exception if a request fails
   */
  private String with(String title) throws Exception {
    clock.advance(Duration.ofSeconds(1));
    String mandate = createMandate(person);
    add(person, mandate, "deadStock", title, "");
    return mandate;
  }

  /**
   * Adds a position of 1,000 €.
   *
   * @param owner the owner
   * @param mandate the mandate
   * @param sum the sum
   * @param title the title
   * @param more further fields
   * @throws Exception if the request fails or is refused
   */
  private void add(TrustedPerson owner, String mandate, String sum, String title, String more)
      throws Exception {
    var result =
        postJson(
            owner,
            "/api/mandates/" + mandate + "/positions",
            "{\"version\":%d,\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"%s\",\"title\":\"%s\",\"amount\":\"1000\"%s}}"
                .formatted(
                    versionOf(owner, mandate),
                    sum,
                    title,
                    more.contains("quantity") ? more : ",\"quantity\":\"1\"" + more));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }

  /**
   * Adds a group.
   *
   * @param mandate the mandate
   * @param sum the sum
   * @param kind the kind
   * @return the ID
   * @throws Exception if the request fails or is refused
   */
  private String group(String mandate, String sum, String kind) throws Exception {
    var result =
        postJson(
            person,
            "/api/mandates/" + mandate + "/position-groups",
            "{\"version\":%1$d,\"group\":{\"insuredSum\":\"%2$s\",\"kind\":\"%3$s\",\"name\":\"Test %3$s\"}}"
                .formatted(versionOf(person, mandate), sum, kind));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    List<String> ids =
        com.jayway.jsonpath.JsonPath.read(
            body(result), "$.positionGroups[?(@.kind=='" + kind + "')].id");
    return ids.getFirst();
  }

  /**
   * Finds a position by its title.
   *
   * @param reading the positions
   * @param title the title
   * @return the position
   */
  private static Found found(Reading reading, String title) {
    return reading.positions().stream()
        .filter(position -> position.title().equals(title))
        .findFirst()
        .orElseThrow();
  }

  /**
   * A termination.
   *
   * @param endsOn the last day of the contract
   * @return the fields to set
   */
  private static Document termination(String endsOn) {
    return new Document(
        "termination",
        new Document("kind", "ORDINARY").append("endsOn", endsOn).append("receivedOn", endsOn));
  }

  /**
   * A mark of the retention.
   *
   * @param mark the field
   * @return the fields to set
   */
  private Document mark(String mark) {
    return new Document("retention", new Document(mark, Date.from(clock.instant())));
  }
}
