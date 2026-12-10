package de.vera.next.banking.internal.notice;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.banking.Bank;
import de.vera.next.banking.internal.notice.DirectoryChanges.Change;
import de.vera.next.banking.internal.notice.DirectoryChanges.Field;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Changes of known bank codes between two versions (007 T050, FR-017, R-20). */
class DirectoryChangesTest {

  private static final Bank BERLIN = new Bank("10000000", "BBk Berlin", "Berlin", "MARKDEF1100");
  private static final Bank NORIS = new Bank("76026000", "norisbank Berlin", "Berlin", null);

  /** Neue und weggefallene Bankleitzahlen sind keine auffällige Änderung. */
  @Test
  @DisplayName("neue und weggefallene Bankleitzahlen sind keine auffällige Änderung")
  void ignoresAddedAndRemoved() {
    Bank added = new Bank("20000000", "Neue Bank", "Teststadt", null);

    DirectoryChanges changes =
        DirectoryChanges.between(
            Map.of(BERLIN.bankCode(), BERLIN, NORIS.bankCode(), NORIS),
            Map.of(BERLIN.bankCode(), BERLIN, added.bankCode(), added));

    assertThat(changes.count()).isZero();
    assertThat(changes.first()).isEmpty();
  }

  /** Name, Ort und BIC einer bekannten Bankleitzahl werden mit altem und neuem Wert erkannt. */
  @Test
  @DisplayName("Name, Ort und BIC einer bekannten Bankleitzahl mit altem und neuem Wert")
  void findsChangedFields() {
    Bank forged = new Bank("10000000", "Fremde Bank", "Hamburg", "EVILDEFFXXX");
    Bank withBic = new Bank("76026000", "norisbank Berlin", "Berlin", "NORSDE51XXX");

    DirectoryChanges changes =
        DirectoryChanges.between(
            Map.of(BERLIN.bankCode(), BERLIN, NORIS.bankCode(), NORIS),
            Map.of(forged.bankCode(), forged, withBic.bankCode(), withBic));

    assertThat(changes.count()).isEqualTo(4);
    assertThat(changes.first())
        .containsExactly(
            new Change("10000000", Field.NAME, "BBk Berlin", "Fremde Bank"),
            new Change("10000000", Field.PLACE, "Berlin", "Hamburg"),
            new Change("10000000", Field.BIC, "MARKDEF1100", "EVILDEFFXXX"),
            new Change("76026000", Field.BIC, "", "NORSDE51XXX"));
  }

  /** Höchstens 20 Änderungen werden genannt, gezählt werden alle. */
  @Test
  @DisplayName("höchstens 20 Änderungen werden genannt, gezählt werden alle")
  void limitsListedChanges() {
    Map<String, Bank> before = new TreeMap<>();
    Map<String, Bank> after = new TreeMap<>();
    for (int i = 0; i < 30; i++) {
      String code = Integer.toString(20_000_000 + i);
      before.put(code, new Bank(code, "Bank " + i, "Ort", null));
      after.put(code, new Bank(code, "Neue Bank " + i, "Ort", null));
    }

    DirectoryChanges changes = DirectoryChanges.between(before, after);

    assertThat(changes.count()).isEqualTo(30);
    assertThat(changes.first()).hasSize(DirectoryChanges.LISTED);
    assertThat(changes.first().getFirst().bankCode()).isEqualTo("20000000");
  }
}
