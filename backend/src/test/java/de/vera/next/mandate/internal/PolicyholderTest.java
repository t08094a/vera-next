package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.MandateContent.Contact;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

/** Company, first name and last name of the policyholder (028 FR-022, FR-023, research R8). */
class PolicyholderTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * The display of every allowed combination.
   *
   * @param company company
   * @param firstName first name
   * @param lastName last name
   * @param expected the display
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "          | Hans | Huber        | Hans Huber",
        "          |      | Hof Testmann | Hof Testmann",
        "Huber GbR |      |              | Huber GbR",
        "Huber GbR | Hans | Huber        | Huber GbR, Hans Huber",
        "Huber GbR |      | Huber        | Huber GbR, Huber",
      })
  @DisplayName("Anzeige „Firma, Vorname Nachname“ ohne leere Teile")
  void displayName(String company, String firstName, String lastName, String expected) {
    assertThat(new Policyholder(company, firstName, lastName, null).displayName())
        .isEqualTo(expected);
  }

  /** Input that is not complete yet, for the list of drafts. */
  @Test
  @DisplayName("Anzeige unvollständiger Eingaben: nur Vorname, gar nichts")
  void displayOfIncompleteInput() {
    assertThat(Policyholder.displayName(null, "Hans", null)).isEqualTo("Hans");
    assertThat(Policyholder.displayName("Huber GbR", "Hans", null)).isEqualTo("Huber GbR, Hans");
    assertThat(Policyholder.displayName(null, null, null)).isEmpty();
  }

  /** Neither company nor last name, or a first name alone, is no policyholder. */
  @Test
  @DisplayName("ohne Firma und Nachnamen oder nur mit Vornamen nicht erzeugbar")
  void incompleteIsRejected() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Policyholder(null, null, null, null));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Policyholder(null, "Hans", null, null));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Policyholder("Huber GbR", "Hans", null, null));
  }

  /** Content stored before 028 counts as unreadable instead of a mandate without a name. */
  @Test
  @DisplayName("alter gespeicherter Inhalt mit „name“ ist nicht lesbar")
  void storedNameIsUnreadable() {
    assertThatThrownBy(() -> JSON.readValue("{\"name\":\"Hof Alt\"}", Policyholder.class))
        .hasRootCauseInstanceOf(IllegalArgumentException.class);
  }

  /** Stored content is read back as written, without the derived display. */
  @Test
  @DisplayName("Speicherform enthält nur die drei Felder und den Kontakt")
  void storedForm() {
    Policyholder both =
        new Policyholder("Huber GbR", "Hans", "Huber", new Contact("089 1", null, null));

    String stored = JSON.writeValueAsString(both);

    assertThat(stored).doesNotContain("displayName").doesNotContain("Huber GbR, Hans");
    assertThat(JSON.readValue(stored, Policyholder.class)).isEqualTo(both);
  }

  /** Other contact data keep all three fields; the text form shows no value. */
  @Test
  @DisplayName("Kontakt tauschen behält die drei Felder; toString ohne Werte")
  void withContactAndRedaction() {
    Policyholder both =
        new Policyholder("Huber GbR", "Hans", "Huber", new Contact("089 1", null, null));

    assertThat(both.withContact(null))
        .isEqualTo(new Policyholder("Huber GbR", "Hans", "Huber", null));
    assertThat(both.toString()).doesNotContain("Huber").doesNotContain("Hans");
  }
}
