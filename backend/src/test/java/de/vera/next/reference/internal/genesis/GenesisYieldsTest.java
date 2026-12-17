package de.vera.next.reference.internal.genesis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.reference.internal.ReferenceRejectedException;
import de.vera.next.reference.internal.RejectionReason;
import de.vera.next.reference.internal.genesis.GenesisYields.Yield;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Reading table 41241-0001 in the flat format {@code ffcsv} (014 T028, research R6). The fixture
 * follows the documented format; T035 aligns it with a real answer.
 */
class GenesisYieldsTest {

  /** Neuestes Erntejahr je Kultur, Zuordnung der Fruchtarten, andere Merkmale übergangen. */
  @Test
  @DisplayName(
      "Neuestes Erntejahr je Kultur, Zuordnung der Fruchtarten, andere Merkmale übergangen")
  void readsYields() {
    Map<Culture, Yield> yields = GenesisYields.read(GenesisFixture.table("69,9"), 2026);

    assertThat(yields)
        .containsEntry(Culture.GRAIN, new Yield(2026, new BigDecimal("69.9")))
        .containsEntry(Culture.POTATOES, new Yield(2026, new BigDecimal("421.3")))
        .containsEntry(Culture.SUGAR_BEET, new Yield(2026, new BigDecimal("793.0")))
        .containsEntry(Culture.SILAGE_MAIZE, new Yield(2025, new BigDecimal("432.7")))
        .doesNotContainKey(Culture.FORAGE);
  }

  /** ZIP-Antwort wird entpackt. */
  @Test
  @DisplayName("ZIP-Antwort wird entpackt")
  void zipped() throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      zip.putNextEntry(new ZipEntry("41241-0001_de_flat.csv"));
      zip.write(GenesisFixture.table("69,9"));
      zip.closeEntry();
    }

    assertThat(GenesisYields.read(out.toByteArray(), 2026)).containsKey(Culture.GRAIN);
  }

  /** Unplausibler Ertrag: IMPLAUSIBLE; ohne Getreide: ROW_MISSING; Spalten fehlen. */
  @Test
  @DisplayName("Unplausibler Ertrag: IMPLAUSIBLE; ohne Getreide: ROW_MISSING; Spalten fehlen")
  void refusals() {
    assertThatThrownBy(() -> GenesisYields.read(GenesisFixture.table("690,0"), 2026))
        .isInstanceOfSatisfying(
            ReferenceRejectedException.class,
            e -> assertThat(e.reason()).isEqualTo(RejectionReason.IMPLAUSIBLE));
    byte[] noGrain =
        String.join(
                "\n",
                GenesisFixture.HEADER,
                GenesisFixture.row(2026, "Kartoffeln", "Hektarerträge", "421,3", "dt/ha"))
            .getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> GenesisYields.read(noGrain, 2026))
        .isInstanceOfSatisfying(
            ReferenceRejectedException.class,
            e -> assertThat(e.reason()).isEqualTo(RejectionReason.ROW_MISSING));
    assertThatThrownBy(
            () -> GenesisYields.read("a;b;c\n1;2;3".getBytes(StandardCharsets.UTF_8), 2026))
        .isInstanceOfSatisfying(
            ReferenceRejectedException.class,
            e -> assertThat(e.reason()).isEqualTo(RejectionReason.PAGE_CHANGED));
  }

  /** Erntejahre in der Zukunft oder älter als drei Jahre zählen nicht. */
  @Test
  @DisplayName("Erntejahre in der Zukunft oder älter als drei Jahre zählen nicht")
  void years() {
    byte[] body =
        String.join(
                "\n",
                GenesisFixture.HEADER,
                GenesisFixture.row(
                    2027,
                    "Getreide zur Körnergewinnung insgesamt",
                    "Hektarerträge",
                    "80,0",
                    "dt/ha"),
                GenesisFixture.row(2022, "Kartoffeln", "Hektarerträge", "400,0", "dt/ha"),
                GenesisFixture.row(
                    2025,
                    "Getreide zur Körnergewinnung insgesamt",
                    "Hektarerträge",
                    "72,4",
                    "dt/ha"))
            .getBytes(StandardCharsets.UTF_8);

    assertThat(GenesisYields.read(body, 2026))
        .containsExactly(Map.entry(Culture.GRAIN, new Yield(2025, new BigDecimal("72.4"))));
  }

  /** Der Token steht nur im Header, nie in toString. */
  @Test
  @DisplayName("Der Token steht nur im Header, nie in toString")
  void tokenHidden() {
    GenesisClient client =
        new GenesisClient(java.net.URI.create("https://genesis.destatis.de"), "geheimertoken");

    assertThat(client.toString()).doesNotContain("geheimertoken");
  }
}
