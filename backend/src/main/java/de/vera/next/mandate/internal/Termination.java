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
 * @param kind ordinary, by the acquirer of the farm or exclusion for non-payment
 * @param endsOn end of the contract, set by the system
 * @param receivedOn receipt of the termination; missing for an exclusion
 * @param letter the stored letter (030 FR-010); never for an exclusion
 * @param changeVersion version of the change of the policyholder on which a termination by the
 *     acquirer rests (042 FR-016); missing for the other kinds
 * @param zeroVersion number of the closed version of 0,00 € set because of this termination (045
 *     data-model.md); missing without one
 */
public record Termination(
    Kind kind,
    LocalDate endsOn,
    @Nullable LocalDate receivedOn,
    @Nullable LetterReference letter,
    @Nullable Integer changeVersion,
    @Nullable Integer zeroVersion) {

  /** Kinds of termination (contracts/openapi.yaml: TerminationKind). */
  public enum Kind {
    /** Ordinary termination at the end of the year. */
    ORDINARY,
    /** Extraordinary termination by the acquirer of the farm on the day of receipt (042). */
    ACQUIRER_IMMEDIATE,
    /** Extraordinary termination by the acquirer of the farm at the end of the year (042). */
    ACQUIRER_YEAR_END,
    /** Exclusion for non-payment; archives at once. */
    NON_PAYMENT;

    /**
     * Whether the acquirer of the farm terminated; then the previous policyholder pays the
     * contribution (042 FR-014).
     *
     * @return true for both kinds of the acquirer
     */
    public boolean byAcquirer() {
      return this == ACQUIRER_IMMEDIATE || this == ACQUIRER_YEAR_END;
    }
  }

  /**
   * Stored kind of a termination because of death, which had no legal basis (042 FR-012); it counts
   * as an ordinary one with its stored end.
   */
  private static final String FORMER_DEATH = "DEATH";

  /**
   * Checks that an exclusion has no letter.
   *
   * @param kind the kind
   * @param endsOn end of the contract
   * @param receivedOn receipt
   * @param letter the stored letter
   * @param changeVersion version of the change on which it rests
   * @param zeroVersion number of the version of 0,00 €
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
    this(kind, endsOn, receivedOn, null, null, null);
  }

  /**
   * The same termination with another letter.
   *
   * @param stored the reference, or null
   * @return the copy
   */
  Termination withLetter(@Nullable LetterReference stored) {
    return new Termination(kind, endsOn, receivedOn, stored, changeVersion, zeroVersion);
  }

  /**
   * The same termination, resting on a change of the policyholder (042 FR-016).
   *
   * @param versionNumber the version of the change
   * @return the copy
   */
  Termination restingOn(int versionNumber) {
    return new Termination(kind, endsOn, receivedOn, letter, versionNumber, zeroVersion);
  }

  /**
   * The same termination with the version of 0,00 € set because of it (045 FR-003).
   *
   * @param versionNumber the number of the version, or null without one
   * @return the copy
   */
  Termination withZeroVersion(@Nullable Integer versionNumber) {
    return new Termination(kind, endsOn, receivedOn, letter, changeVersion, versionNumber);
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
    if (changeVersion != null) {
      document.append("changeVersion", changeVersion);
    }
    if (zeroVersion != null) {
      document.append("zeroVersion", zeroVersion);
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
    String kind = document.getString("kind");
    return new Termination(
        FORMER_DEATH.equals(kind) ? Kind.ORDINARY : Kind.valueOf(kind),
        LocalDate.parse(document.getString("endsOn")),
        received == null ? null : LocalDate.parse(received),
        LetterReference.fromBson(document.get("letter", Document.class)),
        document.getInteger("changeVersion"),
        document.getInteger("zeroVersion"));
  }
}
