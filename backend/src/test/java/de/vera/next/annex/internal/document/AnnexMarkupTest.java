package de.vera.next.annex.internal.document;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.annex.internal.document.AnnexMarkup.Block;
import de.vera.next.annex.internal.document.AnnexMarkup.Kind;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The markup of a text (041 FR-003; data-model.md „Auszeichnung“). */
class AnnexMarkupTest {

  /** Every kind of line, also directly after each other. */
  @Test
  @DisplayName("Überschrift, Absatz mit Zeilenumbruch, Aufzählung und Schreiblinie")
  void blocks() {
    assertThat(
            AnnexMarkup.blocks(
                "# Titel\nErste Zeile\nZweite Zeile\n\nNeuer Absatz\n- eins\n- zwei\n___\n_____"))
        .containsExactly(
            new Block(Kind.HEADING, "Titel"),
            new Block(Kind.PARAGRAPH, "Erste Zeile\nZweite Zeile"),
            new Block(Kind.PARAGRAPH, "Neuer Absatz"),
            new Block(Kind.ITEM, "eins"),
            new Block(Kind.ITEM, "zwei"),
            new Block(Kind.WRITING_LINE, ""),
            new Block(Kind.WRITING_LINE, ""));
  }

  /** Nothing but the four kinds has an effect. */
  @Test
  @DisplayName("alles andere erscheint wörtlich")
  void literal() {
    for (String text :
        new String[] {
          "#Titel",
          "## Titel",
          "-eins",
          "* eins",
          "__",
          "___ x",
          "<b>x</b>",
          "[a](https://b)",
          "**x**"
        }) {
      assertThat(AnnexMarkup.blocks(text)).containsExactly(new Block(Kind.PARAGRAPH, text));
    }
  }

  /** Several empty lines count as one, a line of blanks is empty. */
  @Test
  @DisplayName("mehrere Leerzeilen trennen wie eine")
  void emptyLines() {
    assertThat(AnnexMarkup.blocks("a\n\n  \n\nb"))
        .containsExactly(new Block(Kind.PARAGRAPH, "a"), new Block(Kind.PARAGRAPH, "b"));
  }

  /** Only a sheet knows optional covers, and it has no lines to write on (043 FR-011). */
  @Test
  @DisplayName("Informationsblatt: „+ “ ist eine Zusatzleistung, Unterstriche erscheinen wörtlich")
  void sheet() {
    String text = "# Titel\n- eins\n+ wählbar\nText\n___\n+eng";
    assertThat(AnnexMarkup.sheetBlocks(text))
        .containsExactly(
            new Block(Kind.HEADING, "Titel"),
            new Block(Kind.ITEM, "eins"),
            new Block(Kind.OPTION, "wählbar"),
            new Block(Kind.PARAGRAPH, "Text\n___\n+eng"));
    assertThat(AnnexMarkup.blocks("+ wählbar"))
        .containsExactly(new Block(Kind.PARAGRAPH, "+ wählbar"));
  }
}
