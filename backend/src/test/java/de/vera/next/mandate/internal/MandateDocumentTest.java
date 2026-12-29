package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The day of the last review survives every change of the stored mandate (040 T-U4). */
class MandateDocumentTest {

  /** An invented day. */
  private static final LocalDate REVIEWED = LocalDate.of(2026, 3, 4);

  /** An invented time. */
  private static final Instant NOW = Instant.parse("2026-11-29T09:00:00Z");

  /** A lifted version (045). */
  private static final LiftedVersion LIFTED =
      new LiftedVersion(1, NOW, LiftedVersion.Reason.REVOKED);

  /**
   * A stored mandate that was reviewed.
   *
   * @return the mandate
   */
  private static MandateDocument reviewed() {
    return new MandateDocument(
        "m-1",
        30000,
        UserId.random(),
        MandateStatus.ACTIVE,
        LocalDate.of(2025, 12, 1),
        null,
        List.of(),
        WrappedDataKey.of(new byte[16]),
        3,
        UUID.randomUUID(),
        NOW,
        NOW,
        new byte[] {1},
        new OpenVersion(2, NOW),
        REVIEWED,
        List.of(LIFTED));
  }

  /**
   * Every way to change a mandate besides a new review.
   *
   * @return the changed mandates
   */
  static Stream<MandateDocument> changed() {
    MandateDocument mandate = reviewed();
    return Stream.of(
        mandate.withOpenVersion(null),
        mandate.withTerminations(
            MandateStatus.ARCHIVED,
            new TerminationHistory(null, List.of()),
            mandate.liftedVersions(),
            null,
            NOW),
        mandate.withContent(new byte[] {2}, NOW),
        mandate.withHandover(LocalDate.of(2025, 12, 2), NOW),
        MandateDocument.fromBson(mandate.toBson()));
  }

  /**
   * No change loses the day.
   *
   * @param changed the changed mandate
   */
  @ParameterizedTest
  @MethodSource("changed")
  @DisplayName("Tag der Überprüfung bleibt bei jeder Änderung und beim Speichern")
  void keepsDay(MandateDocument changed) {
    assertThat(changed.sumsReviewedOn()).isEqualTo(REVIEWED);
  }

  /**
   * No change besides a change of the terminations loses the lifted versions (045 FR-014).
   *
   * @param changed the changed mandate
   */
  @ParameterizedTest
  @MethodSource("changed")
  @DisplayName("aufgehobene Versionen bleiben bei jeder Änderung und beim Speichern")
  void keepsLiftedVersions(MandateDocument changed) {
    assertThat(changed.liftedVersions()).containsExactly(LIFTED);
    assertThat(changed.isLifted(1)).isTrue();
    assertThat(changed.isLifted(2)).isFalse();
  }

  /** A change of the terminations may lift a version and bring back another content (045). */
  @Test
  @DisplayName("Rücknahme speichert Aufhebung und Inhalt, sonst bleibt der Inhalt")
  void liftsWithTerminations() {
    LiftedVersion second = new LiftedVersion(2, NOW, LiftedVersion.Reason.RECORDED_IN_ERROR);
    TerminationHistory none = TerminationHistory.EMPTY;

    MandateDocument lifted =
        reviewed()
            .withTerminations(
                MandateStatus.ACTIVE, none, List.of(LIFTED, second), new byte[] {9}, NOW);

    assertThat(lifted.liftedVersions()).containsExactly(LIFTED, second);
    assertThat(lifted.content()).containsExactly(9);
    assertThat(reviewed().withTerminations(MandateStatus.ACTIVE, none, List.of(), null, NOW))
        .satisfies(kept -> {
          assertThat(kept.content()).containsExactly(1);
          assertThat(kept.toBson()).doesNotContainKey("liftedVersions");
        });
  }

  /** Mandates stored before 045 have no lifted version. */
  @Test
  @DisplayName("ohne Aufhebung kein Feld, alter Bestand bleibt lesbar")
  void withoutLiftedVersions() {
    org.bson.Document stored = reviewed().toBson();
    stored.remove("liftedVersions");

    MandateDocument read = MandateDocument.fromBson(stored);

    assertThat(read.liftedVersions()).isEmpty();
    assertThat(read.toBson()).doesNotContainKey("liftedVersions");
  }

  /** A review changes the day, the version and the time, nothing else. */
  @Test
  @DisplayName("Überprüfung ändert nur Tag, Version und Zeitpunkt")
  void review() {
    MandateDocument before = reviewed();
    Instant later = NOW.plusSeconds(60);

    MandateDocument after = before.withSumsReviewed(LocalDate.of(2026, 11, 29), later);

    org.bson.Document expected = before.toBson();
    expected.put("sumsReviewedOn", "2026-11-29");
    expected.put("version", 4L);
    expected.put("updatedAt", java.util.Date.from(later));
    assertThat(after.toBson()).isEqualTo(expected);
  }

  /** Mandates stored before 040 have no day, and none is written. */
  @Test
  @DisplayName("ohne Überprüfung kein Feld")
  void without() {
    org.bson.Document stored = reviewed().toBson();
    stored.remove("sumsReviewedOn");

    MandateDocument read = MandateDocument.fromBson(stored);

    assertThat(read.sumsReviewedOn()).isNull();
    assertThat(read.toBson()).doesNotContainKey("sumsReviewedOn");
  }
}
