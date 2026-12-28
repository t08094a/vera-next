package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateContent.Address;
import de.vera.next.mandate.internal.MandateContent.BankAccount;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import de.vera.next.mandate.internal.PolicyholderChange.Holder;
import de.vera.next.mandate.internal.PolicyholderChange.Reason;
import de.vera.next.mandate.internal.PolicyholderChanges.Payer;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** State of a version and payer of a fiscal year after changes (042 FR-006, FR-013, FR-014). */
class PolicyholderChangesTest {

  private static final Holder FIRST = holder("Anna", true);

  private static final Holder SECOND = holder("Bernd", false);

  private static final Holder THIRD = holder("Clara", true);

  /** Change in version 3 on the last day of 2026, change in version 5 on 1 June 2027. */
  private static final MandateContent TWICE =
      content(
          THIRD,
          change(3, Reason.FARM_TRANSFER, "2026-12-31", FIRST),
          change(5, Reason.FARM_TRANSFER, "2027-06-01", SECOND));

  /**
   * Invented data of a holder.
   *
   * @param name the name, part of every field
   * @param debit whether with direct debit
   * @return the holder
   */
  private static Holder holder(String name, boolean debit) {
    return new Holder(
        new Policyholder(
            null, name, name + "-Testhof", new MandateContent.Contact("1", null, null)),
        new Address(name + "weg", "1", "80331", "München"),
        debit,
        debit ? new BankAccount(name, "DE89370400440532013000") : null);
  }

  /**
   * A change without handover.
   *
   * @param version the version
   * @param reason the reason
   * @param effectiveOn the transfer
   * @param previous the former holder
   * @return the change
   */
  private static PolicyholderChange change(
      int version, Reason reason, String effectiveOn, Holder previous) {
    return new PolicyholderChange(
        version, reason, LocalDate.parse(effectiveOn), null, null, previous);
  }

  /**
   * Content with a holder and changes.
   *
   * @param holder the current holder
   * @param changes the changes, the oldest first
   * @return the content
   */
  private static MandateContent content(Holder holder, PolicyholderChange... changes) {
    BigDecimal zero = new BigDecimal("0.00");
    return new MandateContent(
            holder.policyholder(),
            holder.address(),
            holder.directDebit(),
            holder.bankAccount(),
            LocalDate.of(2020, 1, 1),
            null,
            null,
            null,
            null,
            new MandateContent.InsuredSums(zero, zero, zero, zero, zero, zero, zero, zero, zero),
            List.of(),
            List.of())
        .withHolder(holder, List.of(changes));
  }

  /**
   * Every version has the holder of its time with all fields.
   *
   * @param version the version
   * @param position 1 for the first holder and so on
   */
  @ParameterizedTest
  @CsvSource({"1, 1", "2, 1", "3, 2", "4, 2", "5, 3", "6, 3"})
  @DisplayName("Stand einer Version hat alle Angaben ihres Versicherungsnehmers")
  void asOfVersion(int version, int position) {
    MandateContent state = TWICE.asOfVersion(version);

    assertThat(state.holder()).isEqualTo(List.of(FIRST, SECOND, THIRD).get(position - 1));
    assertThat(state.policyholderChanges()).hasSize(position - 1);
  }

  /** Content from before 042 has no list. */
  @Test
  @DisplayName("alter Inhalt ohne Liste wird mit leerer Liste gelesen")
  void contentWithoutList() {
    JsonMapper json = JsonMapper.builder().build();
    ObjectNode stored = (ObjectNode) json.valueToTree(content(FIRST));
    stored.remove("policyholderChanges");

    MandateContent read = json.treeToValue(stored, MandateContent.class);

    assertThat(read.policyholderChanges()).isEmpty();
    assertThat(read.holder()).isEqualTo(FIRST);
  }

  /**
   * The payer of a year is who holds the mandate after all closed changes until its last day.
   *
   * @param openVersion the open version, or null
   * @param yearEnd the last day of the fiscal year
   * @param reference the expected mandate reference
   */
  @ParameterizedTest
  @CsvSource({
    ", 2025-12-31, 10001",
    ", 2026-12-30, 10001",
    ", 2026-12-31, 10001-2",
    ", 2027-05-31, 10001-2",
    ", 2027-12-31, 10001-3",
    "5, 2027-12-31, 10001-2",
    "3, 2027-12-31, 10001",
    "6, 2027-12-31, 10001-3",
  })
  @DisplayName("Zahler je Jahr, letzter Tag des Jahres zählt mit, offener Wechsel nicht")
  void payer(@Nullable Integer openVersion, String yearEnd, String reference) {
    OpenVersion open = openVersion == null ? null : new OpenVersion(openVersion, Instant.EPOCH);

    Payer payer = PolicyholderChanges.payer(TWICE, open, LocalDate.parse(yearEnd), null);

    assertThat(payer.mandateReference(10001)).isEqualTo(reference);
    assertThat(payer.data()).isEqualTo(List.of(FIRST, SECOND, THIRD).get(payer.position() - 1));
  }

  /**
   * After a termination by the acquirer the one before stays payer; another kind changes nothing.
   */
  @Test
  @DisplayName("Kündigung des Erwerbers: der bisherige zahlt, bei regulärer der neue")
  void payerAfterTermination() {
    LocalDate yearEnd = LocalDate.of(2027, 12, 31);
    LocalDate received = LocalDate.of(2027, 6, 2);

    for (Termination.Kind kind : Termination.Kind.values()) {
      Payer payer =
          PolicyholderChanges.payer(TWICE, null, yearEnd, new Termination(kind, yearEnd, received));
      assertThat(payer.data()).as(kind.name()).isEqualTo(kind.byAcquirer() ? SECOND : THIRD);
    }
  }

  /** The name comes from a version of the payer, never from one of another holder. */
  @Test
  @DisplayName("Name aus einer Version des Zahlers")
  void versionOfName() {
    Payer second = PolicyholderChanges.payer(TWICE, null, LocalDate.of(2026, 12, 31), null);

    assertThat(second.firstVersion()).isEqualTo(3);
    assertThat(second.versionOfName(2, 6)).isEqualTo(3);
    assertThat(second.versionOfName(4, 6)).isEqualTo(4);
    assertThat(second.versionOfName(6, 6)).isEqualTo(4);
    assertThat(second.toString()).doesNotContain("Bernd");
  }
}
