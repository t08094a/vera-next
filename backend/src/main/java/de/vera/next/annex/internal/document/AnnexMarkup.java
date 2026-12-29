package de.vera.next.annex.internal.document;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The markup of a text (041 FR-003, plan T-A5; data-model.md „Auszeichnung“): empty lines separate
 * paragraphs, {@code "# "} begins a heading, {@code "- "} an item, a line of underscores is a line
 * to write on. Nothing else has an effect, so a text can bring neither links nor active content.
 *
 * <p>The sections of a product information sheet know {@code "+ "} for an optional cover and no
 * lines to write on (043 FR-011).
 */
public final class AnnexMarkup {

  /** Beginning of a heading. */
  private static final String HEADING = "# ";

  /** Beginning of an item. */
  private static final String ITEM = "- ";

  /** Beginning of an optional cover in a sheet. */
  private static final String OPTION = "+ ";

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
    /** An optional cover, only in a sheet. */
    OPTION,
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
    return blocks(text, false);
  }

  /**
   * Splits a section of a product information sheet into blocks (043 FR-011).
   *
   * @param text the text of the section
   * @return the blocks in order
   */
  static List<Block> sheetBlocks(String text) {
    return blocks(text, true);
  }

  /**
   * Whether a section of a sheet has an item with the sign of the section (043 FR-011).
   *
   * @param text the text of the section
   * @return {@code true} if there is an item with a text
   */
  public static boolean hasItem(String text) {
    return sheetBlocks(text).stream()
        .anyMatch(block -> block.kind() == Kind.ITEM && !block.text().isBlank());
  }

  /**
   * Splits a text into blocks.
   *
   * @param text the text
   * @param sheet whether it is a section of a sheet
   * @return the blocks in order
   */
  private static List<Block> blocks(String text, boolean sheet) {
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
      } else if (sheet && line.startsWith(OPTION)) {
        end(paragraph, blocks);
        blocks.add(new Block(Kind.OPTION, line.substring(OPTION.length())));
      } else if (!sheet && WRITING_LINE.matcher(line).matches()) {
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
