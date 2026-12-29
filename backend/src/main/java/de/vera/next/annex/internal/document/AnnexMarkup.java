package de.vera.next.annex.internal.document;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The markup of a text (041 FR-003, plan T-A5; data-model.md „Auszeichnung“): empty lines separate
 * paragraphs, {@code "# "} begins a heading, {@code "- "} an item, a line of underscores is a line
 * to write on. Nothing else has an effect, so a text can bring neither links nor active content.
 */
final class AnnexMarkup {

  /** Beginning of a heading. */
  private static final String HEADING = "# ";

  /** Beginning of an item. */
  private static final String ITEM = "- ";

  /** A line to write on: at least three underscores and nothing else but blanks behind. */
  private static final Pattern WRITING_LINE = Pattern.compile("_{3,}+ *+");

  /** Utility class. */
  private AnnexMarkup() {}

  /** The kinds of blocks. */
  enum Kind {
    /** A heading. */
    HEADING,
    /** A paragraph; keeps its line breaks. */
    PARAGRAPH,
    /** An item of a list. */
    ITEM,
    /** A line to write on by hand. */
    WRITING_LINE
  }

  /**
   * A block of a text.
   *
   * @param kind the kind
   * @param text the text without markup, empty for a line to write on
   */
  record Block(Kind kind, String text) {}

  /**
   * Splits a text into blocks.
   *
   * @param text the text
   * @return the blocks in order
   */
  static List<Block> blocks(String text) {
    List<Block> blocks = new ArrayList<>();
    List<String> paragraph = new ArrayList<>();
    for (String line : text.split("\n", -1)) {
      if (line.isBlank()) {
        end(paragraph, blocks);
      } else if (line.startsWith(HEADING)) {
        end(paragraph, blocks);
        blocks.add(new Block(Kind.HEADING, line.substring(HEADING.length())));
      } else if (line.startsWith(ITEM)) {
        end(paragraph, blocks);
        blocks.add(new Block(Kind.ITEM, line.substring(ITEM.length())));
      } else if (WRITING_LINE.matcher(line).matches()) {
        end(paragraph, blocks);
        blocks.add(new Block(Kind.WRITING_LINE, ""));
      } else {
        paragraph.add(line);
      }
    }
    end(paragraph, blocks);
    return blocks;
  }

  /**
   * Ends the current paragraph, if there is one.
   *
   * @param lines its lines; empty afterwards
   * @param blocks gets the paragraph
   */
  private static void end(List<String> lines, List<Block> blocks) {
    if (!lines.isEmpty()) {
      blocks.add(new Block(Kind.PARAGRAPH, String.join("\n", lines)));
      lines.clear();
    }
  }
}
