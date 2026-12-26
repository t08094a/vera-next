package de.vera.next.mandate.internal;

import java.time.LocalDate;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * An earlier termination of a mandate, revoked or replaced by an exclusion (030 FR-004,
 * data-model.md: PastTermination). It decides nothing any more: status, contribution and deadlines
 * follow the current termination only.
 *
 * @param termination the termination as it was when it ended, never an exclusion
 * @param end how it ended
 * @param revokedOn receipt of the revocation; exactly for {@link End#REVOKED}
 * @param revocationLetter the letter of the revocation, if stored; only for {@link End#REVOKED}
 */
public record PastTermination(
    Termination termination,
    End end,
    @Nullable LocalDate revokedOn,
    @Nullable LetterReference revocationLetter) {

  /** How a termination ended (contracts/openapi.yaml: PastTermination.end). */
  public enum End {
    /** Revoked by the policyholder. */
    REVOKED,
    /** Replaced by an exclusion for non-payment (001 FR-069). */
    EXCLUDED
  }

  /**
   * Checks the rules of the data model.
   *
   * @param termination the termination
   * @param end how it ended
   * @param revokedOn receipt of the revocation
   * @param revocationLetter the letter of the revocation
   */
  public PastTermination {
    if (termination.kind() == Termination.Kind.NON_PAYMENT) {
      throw new IllegalArgumentException("An exclusion is final");
    }
    if ((end == End.REVOKED) != (revokedOn != null)) {
      throw new IllegalArgumentException("Exactly a revocation has a receipt");
    }
    if (end != End.REVOKED && revocationLetter != null) {
      throw new IllegalArgumentException("Only a revocation has a letter of revocation");
    }
  }

  /**
   * Converts to a MongoDB document; the termination is stored flat.
   *
   * @return the document
   */
  Document toBson() {
    Document document = termination.toBson().append("end", end.name());
    if (revokedOn != null) {
      document.append("revokedOn", revokedOn.toString());
    }
    if (revocationLetter != null) {
      document.append("revocationLetter", revocationLetter.toBson());
    }
    return document;
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the earlier termination
   */
  static PastTermination fromBson(Document document) {
    String revoked = document.getString("revokedOn");
    return new PastTermination(
        Termination.read(document),
        End.valueOf(document.getString("end")),
        revoked == null ? null : LocalDate.parse(revoked),
        LetterReference.fromBson(document.get("revocationLetter", Document.class)));
  }
}
