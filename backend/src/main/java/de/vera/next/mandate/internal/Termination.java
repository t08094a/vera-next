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
 */
public record Termination(Kind kind, LocalDate endsOn, @Nullable LocalDate receivedOn) {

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
   * Converts to a MongoDB document; dates as ISO text.
   *
   * @return the document
   */
  Document toBson() {
    Document document = new Document("kind", kind.name()).append("endsOn", endsOn.toString());
    if (receivedOn != null) {
      document.append("receivedOn", receivedOn.toString());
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
    if (document == null) {
      return null;
    }
    String received = document.getString("receivedOn");
    return new Termination(
        Kind.valueOf(document.getString("kind")),
        LocalDate.parse(document.getString("endsOn")),
        received == null ? null : LocalDate.parse(received));
  }
}
