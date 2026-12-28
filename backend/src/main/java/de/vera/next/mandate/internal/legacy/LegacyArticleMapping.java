package de.vera.next.mandate.internal.legacy;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * The mapping of the articles of the old system VERA to sums, kinds and groups of VERA next (024
 * FR-008, research R4, data-model.md: legacy-articles.csv).
 *
 * <p>An article ID has 13 digits: the sum (first digit), the group (first seven digits) and the
 * article. The longest matching prefix of the table wins: the article itself, else its group, else
 * its sum. Sums 5 to 7 are not in the table; they come from the table {@code sums} of the file.
 */
public final class LegacyArticleMapping {

  /** The table in the class path. */
  static final String RESOURCE = "/mandate/legacy-articles.csv";

  private static final int ARTICLE_LENGTH = 13;
  private static final int GROUP_LENGTH = 7;
  private static final int ATTRIBUTES = 8;
  private static final int LONGEST_INSTANCE = 6;
  private static final int COLUMN_SUM = 1;
  private static final int COLUMN_KIND = 2;
  private static final int COLUMN_GROUP = 3;
  private static final int COLUMN_MACHINE = 4;
  private static final int COLUMN_CROP = 5;
  private static final int COLUMN_VEHICLE = 6;
  private static final int COLUMN_TITLE = 7;
  private static final int COLUMN_ATTRIBUTES = 8;
  private static final int COLUMNS = 9;

  /** Attribute code of the free name of an article „Sonstiges“. */
  private static final String FREE_NAME = "998";

  /** Title of a heading of the old catalog. */
  private static final String HEADING = "0";

  /** End of the title of a second row for the same harvest value, such as „Futter 2“. */
  private static final String DOUBLE = " 2";

  /** Units of measure by attribute code of the old system. */
  static final Map<String, MeasureUnit> UNITS =
      Map.of(
          "20", MeasureUnit.METRE,
          "100", MeasureUnit.TONNE,
          "105", MeasureUnit.CUBIC_METRE,
          "110", MeasureUnit.KILOGRAM,
          "115", MeasureUnit.LITRE,
          "120", MeasureUnit.METRE,
          "125", MeasureUnit.KILOWATT,
          "130", MeasureUnit.QUINTAL,
          "140", MeasureUnit.SQUARE_METRE);

  private static final LegacyArticleMapping STANDARD = load();

  private final Map<String, Article> byPrefix;

  /**
   * Creates the mapping.
   *
   * @param byPrefix the articles, groups and sums by prefix
   */
  private LegacyArticleMapping(Map<String, Article> byPrefix) {
    this.byPrefix = Map.copyOf(byPrefix);
  }

  /**
   * The mapping of the table shipped with VERA next.
   *
   * @return the mapping
   */
  public static LegacyArticleMapping standard() {
    return STANDARD;
  }

  /**
   * Finds the mapping of an article.
   *
   * @param article the article ID without group instance
   * @return the article, the group or the sum it belongs to; empty if even the sum is unknown
   */
  public Optional<Article> find(String article) {
    Article exact = article.length() == ARTICLE_LENGTH ? byPrefix.get(article) : null;
    if (exact != null) {
      return Optional.of(exact);
    }
    for (int length : new int[] {GROUP_LENGTH, 1}) {
      if (article.length() >= length) {
        Article found = byPrefix.get(article.substring(0, length));
        if (found != null) {
          return Optional.of(found.unknown());
        }
      }
    }
    return Optional.empty();
  }

  /**
   * The articles that serve as templates of positions (037 FR-016, research R7): without
   * „Sonstiges“, headings and second rows for the same harvest value.
   *
   * @return the articles by their 13 digits, in ascending order
   */
  public SortedMap<String, Article> templates() {
    SortedMap<String, Article> templates = new TreeMap<>();
    byPrefix.forEach((id, article) -> {
      if (article.known()
          && !article.attributes().contains(FREE_NAME)
          && !HEADING.equals(article.title())
          && !article.title().endsWith(DOUBLE)) {
        templates.put(id, article);
      }
    });
    return templates;
  }

  /**
   * The name of a group of the catalog, such as „Rinderstall“ or „Wohnzimmer“.
   *
   * @param group the first seven digits of an article ID
   * @return the name, if the group is in the table
   */
  public Optional<String> groupTitle(String group) {
    Article found = group.length() == GROUP_LENGTH ? byPrefix.get(group) : null;
    return found == null ? Optional.empty() : Optional.of(found.title());
  }

  /**
   * Reads the table.
   *
   * @return the mapping
   */
  private static LegacyArticleMapping load() {
    try (InputStream in =
        Objects.requireNonNull(
            LegacyArticleMapping.class.getResourceAsStream(RESOURCE), RESOURCE)) {
      Map<String, Article> rows = new HashMap<>();
      String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
      for (String line : text.lines().toList()) {
        if (line.isBlank() || line.startsWith("#") || line.startsWith("articleIdPrefix")) {
          continue;
        }
        String[] cells = line.split(";", -1);
        if (cells.length != COLUMNS) {
          throw new IllegalStateException("Malformed row of " + RESOURCE);
        }
        List<String> attributes = new ArrayList<>();
        for (String code : cells[COLUMN_ATTRIBUTES].split("\\|", -1)) {
          attributes.add(code.endsWith("P") ? code.substring(0, code.length() - 1) : code);
        }
        while (attributes.size() < ATTRIBUTES) {
          attributes.add("");
        }
        rows.put(
            cells[0],
            new Article(
                cells[COLUMN_SUM],
                PositionKind.valueOf(cells[COLUMN_KIND]),
                cells[COLUMN_GROUP].isEmpty() ? null : GroupKind.valueOf(cells[COLUMN_GROUP]),
                cells[COLUMN_MACHINE].isEmpty() ? null : MachineType.valueOf(cells[COLUMN_MACHINE]),
                cells[COLUMN_CROP].isEmpty() ? null : CropType.valueOf(cells[COLUMN_CROP]),
                cells[COLUMN_VEHICLE].isEmpty() ? null : VehicleType.valueOf(cells[COLUMN_VEHICLE]),
                cells[COLUMN_TITLE],
                List.copyOf(attributes.subList(0, ATTRIBUTES)),
                cells[0].length() == ARTICLE_LENGTH));
      }
      return new LegacyArticleMapping(rows);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The mapping of an article.
   *
   * @param insuredSum the field name of the sum of VERA next
   * @param kind {@code HARVEST}, {@code VEHICLE} (with registration plate), {@code MACHINE} (with
   *     make) or {@code GENERAL}
   * @param group the kind of the group (stable, room, standard group of the household), or {@code
   *     null}
   * @param machineType the kind of machine, or {@code null}
   * @param cropType the crop of a harvest value, or {@code null}
   * @param vehicleType the kind of vehicle, or {@code null}
   * @param title the name of the article in the catalog; of a group or sum for unknown articles
   * @param attributes the codes of the attributes 1 to 8, without the mark {@code P}; empty for
   *     unknown articles
   * @param known whether the article itself is in the catalog
   */
  public record Article(
      String insuredSum,
      PositionKind kind,
      @Nullable GroupKind group,
      @Nullable MachineType machineType,
      @Nullable CropType cropType,
      @Nullable VehicleType vehicleType,
      String title,
      List<String> attributes,
      boolean known) {

    /**
     * The unit of the measure of the article: that of its first attribute with a unit.
     *
     * @return the unit, or {@code null} for vehicles, harvest values and articles without a measure
     */
    public @Nullable MeasureUnit measureUnit() {
      if (kind == PositionKind.VEHICLE || kind == PositionKind.HARVEST) {
        return null;
      }
      return attributes.stream()
          .filter(UNITS::containsKey)
          .map(UNITS::get)
          .findFirst()
          .orElse(null);
    }

    /**
     * The mapping of an article that is not in the catalog: the group or sum, without attributes.
     *
     * @return the unknown article
     */
    Article unknown() {
      return new Article(
          insuredSum,
          kind == PositionKind.VEHICLE ? PositionKind.MACHINE : kind,
          group,
          machineType,
          null,
          null,
          title,
          List.of("", "", "", "", "", "", "", ""),
          false);
    }
  }

  /**
   * An article ID of a row of the table {@code data}.
   *
   * @param article the digits without group instance
   * @param instance the group instance after {@code #}, or empty
   */
  public record ArticleId(String article, String instance) {

    /**
     * Reads an article ID such as {@code 2121302130010#2}.
     *
     * @param raw the value of the column {@code articleID}
     * @return the ID, or empty for an empty or malformed value
     */
    public static Optional<ArticleId> parse(@Nullable String raw) {
      if (raw == null) {
        return Optional.empty();
      }
      String text = raw.strip();
      int hash = text.indexOf('#');
      String digits = hash < 0 ? text : text.substring(0, hash);
      String instance = hash < 0 ? "" : text.substring(hash + 1);
      // The old system writes „Sonstiges“ of the household as „…#“ with an empty instance.
      if (!onlyDigits(digits, ARTICLE_LENGTH)
          || (!instance.isEmpty() && !onlyDigits(instance, LONGEST_INSTANCE))
          || instance.indexOf('#') >= 0) {
        return Optional.empty();
      }
      return Optional.of(new ArticleId(digits, instance));
    }

    /**
     * Whether a text consists of 1 to {@code maxLength} digits.
     *
     * @param text the text
     * @param maxLength the most digits
     * @return {@code true} for digits only
     */
    private static boolean onlyDigits(String text, int maxLength) {
      return !text.isEmpty()
          && text.length() <= maxLength
          && text.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    /**
     * The group the article belongs to: its first seven digits.
     *
     * @return the group
     */
    public String group() {
      return article.length() >= GROUP_LENGTH ? article.substring(0, GROUP_LENGTH) : article;
    }

    /**
     * Whether the row is the head of a group, which carries the name of a stable or room.
     *
     * @return {@code true} for an article ending in {@code 000}
     */
    public boolean header() {
      return article.length() == ARTICLE_LENGTH && article.endsWith("000");
    }

    /**
     * The first digit, the sum of the old system.
     *
     * @return 1 to 9
     */
    public int sum() {
      return article.charAt(0) - '0';
    }
  }
}
