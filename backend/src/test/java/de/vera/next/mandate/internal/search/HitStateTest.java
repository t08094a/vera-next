package de.vera.next.mandate.internal.search;

import static de.vera.next.mandate.internal.search.TestMandates.TODAY;
import static de.vera.next.mandate.internal.search.TestMandates.content;
import static de.vera.next.mandate.internal.search.TestMandates.idOf;
import static de.vera.next.mandate.internal.search.TestMandates.mandate;
import static de.vera.next.mandate.internal.search.TestMandates.position;
import static de.vera.next.mandate.internal.search.TestMandates.version;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.SearchMandates.ClosedVersion;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import de.vera.next.mandate.internal.search.HitState.Kind;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every row of the table „Kennzeichnung“ in data-model.md (026 FR-010, SC-006, tasks.md T021). The
 * position under test always has the ID of the letter P.
 */
class HitStateTest {

  private static final String ID = idOf('P');

  private static final Position OLD = position('P', "alt", null);

  private static final Position NEW = position('P', "neu", null);

  private static final Position OTHER = position('X', "andere", null);

  /**
   * The mark of the position.
   *
   * @param mandate the mandate
   * @param source the version it was found in, null for the draft
   * @return the mark
   */
  private static HitState mark(SearchableMandate mandate, @Nullable ClosedVersion source) {
    return HitState.of(mandate, source, ID, TODAY);
  }

  /**
   * Expects a mark without version and date.
   *
   * @param kind the kind
   * @return the mark
   */
  private static HitState plain(Kind kind) {
    return new HitState(kind, null, null);
  }

  /** Row 1: only in the draft, also without any closed version. */
  @Test
  @DisplayName("Zeile 1: nur im Entwurf")
  void draftAdded() {
    assertThat(mark(mandate(content(NEW), version(1, "2026-01-01", OTHER)), null))
        .isEqualTo(plain(Kind.DRAFT_ADDED));
    assertThat(mark(mandate(content(NEW)), null)).isEqualTo(plain(Kind.DRAFT_ADDED));
  }

  /** Row 2: changed in the draft, even if a later version differs too. */
  @Test
  @DisplayName("Zeile 2: im Entwurf geändert, auch bei künftiger Version")
  void draftChanged() {
    assertThat(mark(mandate(content(NEW), version(1, "2026-01-01", OLD)), null))
        .isEqualTo(plain(Kind.DRAFT_CHANGED));
    Position third = position('P', "dritte", null);
    assertThat(
            mark(
                mandate(
                    content(third), version(2, "2027-01-01", NEW), version(1, "2026-01-01", OLD)),
                null))
        .isEqualTo(plain(Kind.DRAFT_CHANGED));
  }

  /** Row 3: removed by a version up to today; names the last version and the end. */
  @Test
  @DisplayName("Zeile 3: nicht mehr versichert, zuletzt in Version, seit Datum")
  void noLongerInsured() {
    ClosedVersion first = version(1, "2024-01-01", OLD);
    ClosedVersion second = version(2, "2025-01-01", NEW);
    ClosedVersion third = version(3, "2026-01-01", OTHER);
    SearchableMandate mandate = mandate(null, third, second, first);

    assertThat(mark(mandate, second))
        .isEqualTo(new HitState(Kind.NO_LONGER_INSURED, 2, LocalDate.of(2026, 1, 1)));
    assertThat(mark(mandate, first))
        .isEqualTo(new HitState(Kind.NO_LONGER_INSURED, 2, LocalDate.of(2026, 1, 1)));
  }

  /** Row 4: an earlier state of a position that is still insured. */
  @Test
  @DisplayName("Zeile 4: frühere Fassung")
  void earlierVersion() {
    ClosedVersion first = version(1, "2024-01-01", OLD);
    assertThat(mark(mandate(null, version(2, "2026-01-01", NEW), first), first))
        .isEqualTo(new HitState(Kind.EARLIER_VERSION, 1, null));
  }

  /** Row 5: applies only from a later date on. */
  @Test
  @DisplayName("Zeile 5: gilt ab künftigem Datum, neu, geändert oder erste Version")
  void validFrom() {
    ClosedVersion future = version(2, "2027-01-01", NEW);
    HitState expected = new HitState(Kind.VALID_FROM, null, LocalDate.of(2027, 1, 1));

    assertThat(mark(mandate(null, future, version(1, "2026-01-01", OTHER)), future))
        .isEqualTo(expected);
    assertThat(mark(mandate(null, future, version(1, "2026-01-01", OLD)), future))
        .isEqualTo(expected);
    ClosedVersion first = version(1, "2027-01-01", OLD);
    assertThat(mark(mandate(null, first), first)).isEqualTo(expected);
  }

  /** Row 5 with two later versions: the first one with this state names the date. */
  @Test
  @DisplayName("Zeile 5: zwei künftige Versionen, Datum der ersten mit dieser Fassung")
  void validFromFirstLaterVersion() {
    ClosedVersion third = version(3, "2027-06-01", NEW);
    SearchableMandate mandate =
        mandate(null, third, version(2, "2027-01-01", NEW), version(1, "2026-01-01", OTHER));

    assertThat(mark(mandate, third))
        .isEqualTo(new HitState(Kind.VALID_FROM, null, LocalDate.of(2027, 1, 1)));
  }

  /** Row 6: insured today, removed later; goes before a draft. */
  @Test
  @DisplayName("Zeile 6: entfällt ab, vor dem Entwurf")
  void endsOn() {
    ClosedVersion valid = version(1, "2026-01-01", OLD);
    ClosedVersion future = version(2, "2027-01-01", OTHER);
    HitState expected = new HitState(Kind.ENDS_ON, null, LocalDate.of(2027, 1, 1));

    assertThat(mark(mandate(null, future, valid), valid)).isEqualTo(expected);
    assertThat(mark(mandate(content(OTHER), future, valid), valid)).isEqualTo(expected);
  }

  /** Row 7: insured today, changed later. */
  @Test
  @DisplayName("Zeile 7: ändert sich ab, vor dem Entwurf")
  void changesOn() {
    ClosedVersion valid = version(1, "2026-01-01", OLD);
    ClosedVersion future = version(2, "2027-01-01", NEW);
    HitState expected = new HitState(Kind.CHANGES_ON, null, LocalDate.of(2027, 1, 1));

    assertThat(mark(mandate(null, future, valid), valid)).isEqualTo(expected);
    assertThat(mark(mandate(content(OTHER), future, valid), valid)).isEqualTo(expected);
  }

  /** Rows 8 and 9: insured today, removed or changed in the draft. */
  @Test
  @DisplayName("Zeilen 8 und 9: im Entwurf entfernt bzw. geändert")
  void draftRemovedOrChanged() {
    ClosedVersion valid = version(1, "2026-01-01", OLD);

    assertThat(mark(mandate(content(OTHER), valid), valid)).isEqualTo(plain(Kind.DRAFT_REMOVED));
    assertThat(mark(mandate(content(NEW), valid), valid)).isEqualTo(plain(Kind.DRAFT_CHANGED));
  }

  /** Row 10: as insured today, from the closed state, the draft or an equal older version. */
  @Test
  @DisplayName("Zeile 10: heute gültig, keine Kennzeichnung")
  void current() {
    ClosedVersion first = version(1, "2025-01-01", OLD);
    ClosedVersion valid = version(2, "2026-01-01", OLD, OTHER);

    assertThat(mark(mandate(null, valid, first), valid)).isEqualTo(plain(Kind.CURRENT));
    assertThat(mark(mandate(content(OLD), valid), null)).isEqualTo(plain(Kind.CURRENT));
    assertThat(mark(mandate(null, valid, first), first)).isEqualTo(plain(Kind.CURRENT));
    // Valid from today on counts as valid today.
    ClosedVersion today = version(1, "2026-12-24", OLD);
    assertThat(mark(mandate(null, today), today)).isEqualTo(plain(Kind.CURRENT));
  }

  /** An unchanged position in the draft is judged by the closed versions (note below the table). */
  @Test
  @DisplayName("unverändert im Entwurf: gilt wie die neueste abgeschlossene Version")
  void unchangedDraftFollowsClosedVersions() {
    ClosedVersion future = version(2, "2027-01-01", NEW);

    assertThat(mark(mandate(content(NEW), future, version(1, "2026-01-01", OTHER)), null))
        .isEqualTo(new HitState(Kind.VALID_FROM, null, LocalDate.of(2027, 1, 1)));
  }

  /** The sort order is no content of the certificate (020 FR-011). */
  @Test
  @DisplayName("nur die Reihenfolge geändert: keine Kennzeichnung")
  void sortOrderDoesNotCount() {
    Position moved = position('P', "alt", 7);

    assertThat(mark(mandate(content(moved), version(1, "2026-01-01", OLD)), null))
        .isEqualTo(plain(Kind.CURRENT));
  }
}
