package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.MandateIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Storage of the letters (030 tasks.md T021; spec FR-021, FR-031; data-model.md). */
class MandateLetterStoreIT extends MandateIntegrationTest {

  @Autowired private MandateRepository mandates;
  @Autowired private MandateLetterStore letters;

  /**
   * A letter to store.
   *
   * @param text the content
   * @return the letter
   */
  private CheckedLetter letter(String text) {
    byte[] content = text.getBytes(StandardCharsets.UTF_8);
    return new CheckedLetter(
        new LetterReference(
            RandomIds.next(),
            LetterReference.MediaType.PDF,
            content.length,
            clock.instant(),
            false),
        content);
  }

  /** The content is stored encrypted, bound to its ID and its mandate. */
  @Test
  @DisplayName("verschlüsselt gespeichert, an Kennung und Mandat gebunden, vertauscht nicht lesbar")
  void encryptedAndBound() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument mandate = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    MandateDocument other = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    CheckedLetter first = letter("Erstes Schreiben");
    CheckedLetter second = letter("Zweites Schreiben");
    letters.insert(mandate, first);
    letters.insert(mandate, second);
    String firstId = first.reference().id();
    String secondId = second.reference().id();

    assertThat(letters.read(firstId, mandate).orElseThrow()).isEqualTo(first.content());
    assertThat(letters.read(firstId, other)).isEmpty();
    Document stored =
        mongo.getCollection("mandate_letters").find(new Document("_id", firstId)).first();
    assertThat(stored).isNotNull().containsOnlyKeys("_id", "mandateId", "content", "createdAt");
    assertThat(
            new String(stored.get("content", Binary.class).getData(), StandardCharsets.ISO_8859_1))
        .doesNotContain("Schreiben");

    mongo
        .getCollection("mandate_letters")
        .updateOne(
            new Document("_id", secondId),
            new Document("$set", new Document("content", stored.get("content"))));
    assertThatThrownBy(() -> letters.read(secondId, mandate)).isInstanceOf(RuntimeException.class);
  }

  /** Removing touches only the named letters or those of the mandate. */
  @Test
  @DisplayName("Entfernen einzelner und aller Schreiben eines Mandats")
  void removes() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument mandate = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    MandateDocument other = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    CheckedLetter first = letter("1");
    letters.insert(mandate, first);
    letters.insert(mandate, letter("2"));
    letters.insert(other, letter("3"));

    letters.remove(List.of());
    assertThat(count("mandate_letters", new Document())).isEqualTo(3);
    letters.remove(List.of(first.reference().id()));
    assertThat(count("mandate_letters", new Document("mandateId", mandate.id()))).isEqualTo(1);
    letters.removeAllOf(mandate.id());
    assertThat(count("mandate_letters", new Document("mandateId", mandate.id()))).isZero();
    assertThat(count("mandate_letters", new Document("mandateId", other.id()))).isEqualTo(1);
  }
}
