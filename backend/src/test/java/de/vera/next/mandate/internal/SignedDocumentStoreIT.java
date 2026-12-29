package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.MandateIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Storage of the signed documents (044 tasks.md T006; spec FR-031; data-model.md). */
class SignedDocumentStoreIT extends MandateIntegrationTest {

  private static final String COLLECTION = "signed_documents";

  @Autowired private MandateRepository mandates;
  @Autowired private SignedDocumentStore store;

  /**
   * Stores a document a minute after the last one.
   *
   * @param mandate the mandate
   * @param kind the kind
   * @param label the label, or null
   * @param text the content
   * @return the ID
   */
  private String insert(
      MandateDocument mandate, SignedDocumentKind kind, @Nullable String label, String text) {
    clock.advance(Duration.ofMinutes(1));
    byte[] content = text.getBytes(StandardCharsets.UTF_8);
    SignedDocument document =
        new SignedDocument(
            RandomIds.next(),
            kind,
            kind.needsVersion() ? 1 : null,
            label,
            LetterReference.MediaType.PDF,
            content.length,
            clock.instant(),
            false);
    store.insert(mandate, document, content);
    return document.id();
  }

  /**
   * The stored entry.
   *
   * @param id the ID
   * @return the entry
   */
  private Document stored(String id) {
    Document found = mongo.getCollection(COLLECTION).find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /** Content and label are encrypted and bound to document and mandate. */
  @Test
  @DisplayName("Inhalt und Bezeichnung verschlüsselt, an Dokument und Mandat gebunden")
  void encryptedAndBound() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument mandate = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    MandateDocument other = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    String first = insert(mandate, SignedDocumentKind.OTHER, "Vollmacht Hofstelle", "Inhalt eins");
    String second = insert(mandate, SignedDocumentKind.CERTIFICATE, null, "Inhalt zwei");

    assertThat(store.read(mandate, first).orElseThrow())
        .isEqualTo("Inhalt eins".getBytes(StandardCharsets.UTF_8));
    assertThat(store.read(other, first)).isEmpty();
    assertThat(store.find(other, first)).isEmpty();
    assertThat(store.all(other)).isEmpty();
    assertThat(store.all(mandate)).extracting(SignedDocument::id).containsExactly(second, first);
    assertThat(store.find(mandate, first).orElseThrow().label()).isEqualTo("Vollmacht Hofstelle");
    assertThat(stored(second))
        .containsOnlyKeys(
            "_id",
            "mandateId",
            "kind",
            "mediaType",
            "bytes",
            "storedAt",
            "content",
            "versionNumber");
    for (String field : List.of("content", "label")) {
      assertThat(
              new String(
                  stored(first).get(field, Binary.class).getData(), StandardCharsets.ISO_8859_1))
          .doesNotContain("Inhalt")
          .doesNotContain("Vollmacht");
    }

    // Neither another document nor another field accepts the value.
    mongo
        .getCollection(COLLECTION)
        .updateOne(
            new Document("_id", second),
            new Document("$set", new Document("content", stored(first).get("content"))));
    assertThatThrownBy(() -> store.read(mandate, second)).isInstanceOf(RuntimeException.class);
    mongo
        .getCollection(COLLECTION)
        .updateOne(
            new Document("_id", first),
            new Document("$set", new Document("label", stored(first).get("content"))));
    assertThatThrownBy(() -> store.all(mandate)).isInstanceOf(RuntimeException.class);
  }

  /** Removing touches only the named document, the kinds or the mandate. */
  @Test
  @DisplayName("Entfernen eines Dokuments, nach Art und aller Dokumente eines Mandats")
  void removes() throws Exception {
    TrustedPerson person = loggedIn();
    MandateDocument mandate = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    MandateDocument other = mandates.findOwn(person.id(), createMandate(person)).orElseThrow();
    for (SignedDocumentKind kind : SignedDocumentKind.values()) {
      insert(mandate, kind, kind.needsLabel() ? "x" : null, "x");
      insert(other, kind, kind.needsLabel() ? "x" : null, "x");
    }
    String receipt = insert(mandate, SignedDocumentKind.RECEIPT, null, "x");

    store.remove(other.id(), receipt);
    assertThat(store.usage(mandate.id()).count()).isEqualTo(6);
    store.remove(mandate.id(), receipt);
    assertThat(store.usage(mandate.id()).count()).isEqualTo(5);
    store.removeAllOf(mandate.id(), SignedDocumentKind.removedAtReduction());
    assertThat(store.all(mandate))
        .extracting(SignedDocument::kind)
        .containsExactlyInAnyOrder(SignedDocumentKind.CERTIFICATE, SignedDocumentKind.SEPA_MANDATE);
    store.removeAllOf(mandate.id());
    assertThat(store.usage(mandate.id()).count()).isZero();
    assertThat(store.usage(other.id()).count()).isEqualTo(5);
  }
}
