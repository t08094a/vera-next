package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.SearchMandates.ClosedVersion;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Decrypted mandates for the tests of the search; all values are invented. */
final class TestMandates {

  /** The current day of the tests. */
  static final LocalDate TODAY = LocalDate.of(2026, 12, 24);

  private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

  /** Utility class. */
  private TestMandates() {}

  /**
   * A position of which only ID, title and sort order matter.
   *
   * @param id a letter for the ID
   * @param title the title
   * @param sortOrder the sort order, optional
   * @return the position
   */
  static Position position(char id, String title, @Nullable Integer sortOrder) {
    return new Position(
        idOf(id),
        PositionKind.GENERAL,
        "deadStock",
        title,
        new BigDecimal("10.00"),
        1,
        sortOrder,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH);
  }

  /**
   * The ID of a letter.
   *
   * @param id the letter
   * @return the ID
   */
  static String idOf(char id) {
    return String.valueOf(id).repeat(22);
  }

  /**
   * Content with positions.
   *
   * @param positions the positions
   * @return the content
   */
  static MandateContent content(Position... positions) {
    MandateContent empty =
        new MandateContent(
            new MandateContent.Policyholder(null, null, "Huber, Anna", null),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2026, 1, 1),
            null,
            null,
            null,
            null,
            new MandateContent.InsuredSums(ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO));
    return empty.withGroups(List.of(), List.of(positions));
  }

  /**
   * A closed version.
   *
   * @param number the number
   * @param validFrom the ISO date from when it applies
   * @param positions the positions
   * @return the version
   */
  static ClosedVersion version(int number, String validFrom, Position... positions) {
    return new ClosedVersion(number, LocalDate.parse(validFrom), content(positions));
  }

  /**
   * An active mandate.
   *
   * @param draft the open version, or null
   * @param closed the closed versions by descending number
   * @return the mandate
   */
  static SearchableMandate mandate(@Nullable MandateContent draft, ClosedVersion... closed) {
    return new SearchableMandate("M".repeat(22), 30001, false, null, draft, List.of(closed));
  }
}
