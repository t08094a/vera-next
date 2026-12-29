package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.MandateIntegrationTest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;

/**
 * Storage of closed versions (020 FR-001, FR-021; data-model.md: MandateVersion.number,
 * MandateVersion.content, MandateVersion.summary; tasks.md T006).
 */
class MandateVersionStoreIT extends MandateIntegrationTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  @Autowired private MandateRepository mandates;
  @Autowired private MandateVersionStore versions;
  @Autowired private ContentProtection protection;

  /** Inserted versions come back by number; a number is taken once per mandate. */
  @Test
  @DisplayName("Einfügen, in Nummernfolge lesen, Nummer je Mandat nur einmal")
  void insertAndRead() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    MandateDocument mandate = mandates.findOwn(person.id(), id).orElseThrow();
    StoredContent content = protection.decrypt(mandate);

    versions.insert(version(mandate, content, 2, "v-2"));
    versions.insert(version(mandate, content, 1, "v-1"));

    assertThat(versions.all(id)).extracting(MandateVersion::number).containsExactly(1, 2);
    assertThat(versions.latest(mandate)).map(MandateVersion::number).contains(2);
    assertThat(versions.find(id, 1)).isPresent();
    assertThat(versions.find(id, 3)).isEmpty();
    assertThatThrownBy(() -> versions.insert(version(mandate, content, 2, "v-other")))
        .isInstanceOf(DuplicateKeyException.class);
    StoredContent read =
        protection.decryptVersion(versions.find(id, 1).orElseThrow(), mandate.dataKey());
    assertThat(read.content().policyholder().displayName())
        .isEqualTo(content.content().policyholder().displayName());
  }

  /**
   * A lifted version stays readable, but is neither the latest nor a state (045 FR-013, FR-014).
   */
  @Test
  @DisplayName("045: aufgehobene Version zählt nicht, ihre Nummer wird nicht neu vergeben")
  void liftedVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    MandateDocument mandate = mandates.findOwn(person.id(), id).orElseThrow();
    assertThat(versions.nextNumber(id)).isEmpty();
    StoredContent content = protection.decrypt(mandate);
    versions.insert(version(mandate, content, 1, "v-1"));
    versions.insert(version(mandate, content, 2, "v-2"));
    LiftedVersion second = new LiftedVersion(2, clock.instant(), LiftedVersion.Reason.REVOKED);

    MandateDocument lifted =
        mandate.withTerminations(
            MandateStatus.ACTIVE, TerminationHistory.EMPTY, List.of(second), null, clock.instant());

    assertThat(versions.latest(lifted)).map(MandateVersion::number).contains(1);
    assertThat(versions.counting(lifted)).extracting(MandateVersion::number).containsExactly(1);
    assertThat(versions.heads(List.of(lifted)))
        .extracting(MandateVersionStore.VersionHead::number)
        .containsExactly(1);
    assertThat(versions.lastClosings(List.of(lifted)).get(id).number()).isEqualTo(1);
    assertThat(versions.all(id)).hasSize(2);
    assertThat(versions.nextNumber(id)).hasValue(3);
  }

  /** A snapshot of another number or mandate is rejected by the cipher (FR-021). */
  @Test
  @DisplayName("Schnappschuss mit falscher Nummer oder falschem Mandat wird abgewiesen")
  void boundToMandateAndNumber() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    MandateDocument mandate = mandates.findOwn(person.id(), id).orElseThrow();
    MandateVersion stored = version(mandate, protection.decrypt(mandate), 1, "v-1");

    MandateVersion otherNumber = copy(stored, id, 2);
    MandateVersion otherMandate = copy(stored, "X".repeat(22), 1);

    assertThatThrownBy(() -> protection.decryptVersion(otherNumber, mandate.dataKey()))
        .isInstanceOf(RuntimeException.class);
    assertThatThrownBy(() -> protection.decryptSummary(otherMandate, mandate.dataKey()))
        .isInstanceOf(RuntimeException.class);
    assertThat(protection.decryptSummary(stored, mandate.dataKey()).isEmpty()).isTrue();
  }

  /**
   * A version of a mandate with an empty summary.
   *
   * @param mandate the mandate
   * @param content the snapshot
   * @param number the number
   * @param versionId the ID
   * @return the version
   */
  private MandateVersion version(
      MandateDocument mandate, StoredContent content, int number, String versionId) {
    VersionSummary empty =
        new VersionSummary(
            List.of(), List.of(), List.of(), List.of(), new VersionSummary.Totals(ZERO, ZERO));
    return new MandateVersion(
        versionId,
        mandate.id(),
        number,
        Instant.EPOCH,
        Instant.EPOCH,
        LocalDate.of(2026, 1, 1),
        VersionKind.NEW,
        ZERO,
        ZERO,
        protection.encryptVersion(content, mandate.dataKey(), mandate.id(), number),
        protection.encryptSummary(empty, mandate.dataKey(), mandate.id(), number),
        null);
  }

  /**
   * A copy with another mandate and number, the ciphertexts unchanged.
   *
   * @param stored the version
   * @param mandateId the mandate
   * @param number the number
   * @return the copy
   */
  private static MandateVersion copy(MandateVersion stored, String mandateId, int number) {
    return new MandateVersion(
        stored.id(),
        mandateId,
        number,
        stored.startedAt(),
        stored.closedAt(),
        stored.validFrom(),
        stored.kind(),
        stored.totalSumNew(),
        stored.totalSumPrevious(),
        stored.content(),
        stored.summary(),
        null);
  }
}
