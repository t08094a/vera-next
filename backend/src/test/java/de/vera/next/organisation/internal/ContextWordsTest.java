package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.PublicOrganisation;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Context words from name and short name (006 FR-015, research R7, US4). */
class ContextWordsTest {

  private static final AccessContact CONTACT = new AccessContact("Büro", "a@example.org", null);

  private final OrganisationStore store = mock(OrganisationStore.class);

  private final ContextWords words = new ContextWords(store);

  /** Wörter ab 4 Zeichen, Kurzname ganz, Füllwörter nicht, Umschreibung der Umlaute. */
  @Test
  @DisplayName("Wörter ab 4 Zeichen, Kurzname ganz, Füllwörter nicht, Umschreibung der Umlaute")
  void derivesWords() {
    when(store.current())
        .thenReturn(
            Optional.of(
                new PublicOrganisation(
                    "Versicherungsverein für Brandfälle Buchheim a. G.",
                    "Brand & Sturm",
                    CONTACT)));

    assertThat(words.contextWords())
        .containsExactlyInAnyOrder(
            "versicherungsverein",
            "brandfälle",
            "brandfaelle",
            "buchheim",
            "brand & sturm",
            "brand",
            "sturm");
  }

  /** kurzer Kurzname zählt nicht als Ganzes. */
  @Test
  @DisplayName("kurzer Kurzname zählt nicht als Ganzes")
  void shortShortName() {
    when(store.current())
        .thenReturn(Optional.of(new PublicOrganisation("Verein Musterstadt", "VMS", CONTACT)));

    assertThat(words.contextWords()).containsExactlyInAnyOrder("verein", "musterstadt");
  }

  /** ohne Organisation keine Wörter. */
  @Test
  @DisplayName("ohne Organisation keine Wörter")
  void noOrganisation() {
    when(store.current()).thenReturn(Optional.empty());

    assertThat(words.contextWords()).isEmpty();
  }

  /** ß und ö werden umgeschrieben. */
  @Test
  @DisplayName("ß und ö werden umgeschrieben")
  void transcribes() {
    assertThat(ContextWords.transcribe("großöfen")).isEqualTo("grossoefen");
  }
}
