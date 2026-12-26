package de.vera.next.mandate.internal;

import java.time.LocalDate;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * Termination of a mandate (data-model.md: mandates.termination; FR-063, FR-069).
 *
 * <p>Written by US5; read already by the list and the view, because it decides the effective status
 * (FR-065).
 *
 * @param kind ordinary, death or exclusion for non-payment
 * @param endsOn end of the contract, set by the system
 * @param receivedOn receipt of the termination; missing for an exclusion
 * @param letter the stored letter (030 FR-010); never for an exclusion
 */
public record Termination(
    Kind kind, LocalDate endsOn, @Nullable LocalDate receivedOn, @Nullable LetterReference letter) {

  /** Kinds of termination (contracts/openapi.yaml: TerminationKind). */
  public enum Kind {
    /** Ordinary termination at the end of the year. */
    ORDINARY,
    /** Extraordinary termination because of death. */
    DEATH,
    /** Exclusion for non-payment; archives at once. */
    NON_PAYMENT
  }

  /**
   * Checks that an exclusion has no letter.
   *
   * @param kind the kind
   * @param endsOn end of the contract
   * @param receivedOn receipt
   * @param letter the stored letter
   */
  public Termination {
    if (kind == Kind.NON_PAYMENT && letter != null) {
      throw new IllegalArgumentException("An exclusion has no letter");
    }
  }

  /**
   * A termination without stored letter.
   *
   * @param kind the kind
   * @param endsOn end of the contract
   * @param receivedOn receipt; missing for an exclusion
   */
  public Termination(Kind kind, LocalDate endsOn, @Nullable LocalDate receivedOn) {
    this(kind, endsOn, receivedOn, null);
  }

  /**
   * The same termination with another letter.
   *
   * @param stored the reference, or null
   * @return the copy
   */
  Termination withLetter(@Nullable LetterReference stored) {
    return new Termination(kind, endsOn, receivedOn, stored);
  }

  /**
   * Converts to a MongoDB document; dates as ISO text.
   *
   * @return the document
   */
  Document toBson() {
    Document document = new Document("kind", kind.name()).append("endsOn", endsOn.toString());
    if (receivedOn != null) {
      document.append("receivedOn", receivedOn.toString());
    }
    if (letter != null) {
      document.append("letter", letter.toBson());
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document, or null
   * @return the termination, or null
   */
  static @Nullable Termination fromBson(@Nullable Document document) {
    return document == null ? null : read(document);
  }

  /**
   * Reads the fields of a termination, also of an earlier one.
   *
   * @param document the document
   * @return the termination
   */
  static Termination read(Document document) {
    String received = document.getString("receivedOn");
    return new Termination(
        Kind.valueOf(document.getString("kind")),
        LocalDate.parse(document.getString("endsOn")),
        received == null ? null : LocalDate.parse(received),
        LetterReference.fromBson(document.get("letter", Document.class)));
  }
}
