package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.MachineDetails;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.search.SearchText.Word;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Compares a position with a search term (026 FR-002, FR-003; data-model.md: Durchsuchte Angaben).
 * Every word must occur in the position or its surroundings, at least one in the position itself.
 */
final class PositionMatcher {

  /** Most places where a term was found that a hit names (data-model.md: Hit.matches). */
  static final int MAX_MATCHES = 3;

  /** Longest text of such a place (FR-009). */
  static final int MAX_TEXT = 160;

  /** Characters shown before the found word in an excerpt. */
  private static final int LEAD = 60;

  /** Field whose text never leaves the server (FR-009). */
  private static final String INTERNAL_NOTE = "internalNote";

  private static final Pattern TOKEN = Pattern.compile("\\S+");

  private final List<Word> words;

  /**
   * Creates the matcher of a term.
   *
   * @param words the words of the term, at least one
   */
  PositionMatcher(List<Word> words) {
    if (words.isEmpty()) {
      throw new IllegalArgumentException("A term needs at least one word");
    }
    this.words = List.copyOf(words);
  }

  /**
   * Compares one position.
   *
   * @param position the position
   * @param surroundings names of group, building and, in a search over all mandates, policyholder;
   *     they only narrow the result
   * @return the places where words were found that the title lacks, empty if the position is no hit
   */
  Optional<List<Match>> match(Position position, List<String> surroundings) {
    List<Field> fields = fields(position);
    List<String> normalizedSurroundings = surroundings.stream().map(SearchText::normalize).toList();
    boolean inPosition = false;
    for (Word word : words) {
      if (fields.stream().anyMatch(field -> field.contains(word))) {
        inPosition = true;
      } else if (normalizedSurroundings.stream().noneMatch(word::in)) {
        return Optional.empty();
      }
    }
    return inPosition ? Optional.of(places(position.title(), fields)) : Optional.empty();
  }

  /**
   * The places where the words were found that the title does not contain.
   *
   * @param title the title
   * @param fields the searched fields
   * @return at most {@link #MAX_MATCHES} places
   */
  private List<Match> places(String title, List<Field> fields) {
    String normalizedTitle = SearchText.normalize(title);
    List<Word> missing = words.stream().filter(word -> !word.in(normalizedTitle)).toList();
    List<Match> places = new ArrayList<>();
    for (Field field : fields) {
      Optional<Word> found = missing.stream().filter(field::contains).findFirst();
      if (found.isPresent() && !"title".equals(field.name()) && places.size() < MAX_MATCHES) {
        places.add(
            new Match(
                field.name(),
                INTERNAL_NOTE.equals(field.name()) ? null : excerpt(field.value(), found.get())));
      }
    }
    return List.copyOf(places);
  }

  /**
   * A text, or its part around the first occurrence of a word.
   *
   * @param text the text
   * @param word the word
   * @return at most {@link #MAX_TEXT} characters
   */
  private static String excerpt(String text, Word word) {
    if (text.length() <= MAX_TEXT) {
      return text;
    }
    int found = 0;
    Matcher token = TOKEN.matcher(text);
    while (token.find()) {
      if (word.inIdentifier(SearchText.normalize(token.group()))) {
        found = token.start();
        break;
      }
    }
    // Two characters are left for the ellipses at both ends.
    int length = MAX_TEXT - 2;
    int start = Math.min(Math.max(0, found - LEAD), text.length() - length);
    int end = start + length;
    if (Character.isLowSurrogate(text.charAt(start))) {
      start++;
    }
    if (end < text.length() && Character.isLowSurrogate(text.charAt(end))) {
      end--;
    }
    return (start > 0 ? "…" : "") + text.substring(start, end) + (end < text.length() ? "…" : "");
  }

  /**
   * The searched fields of a position, identifiers first so they are named first.
   *
   * @param position the position
   * @return the fields that have a value
   */
  private static List<Field> fields(Position position) {
    List<Field> fields = new ArrayList<>();
    add(fields, "title", position.title());
    VehicleDetails vehicle = position.vehicle();
    if (vehicle != null) {
      identifier(fields, "vehicle.registrationPlate", vehicle.registrationPlate());
      identifier(fields, "vehicle.vin", vehicle.vin());
      add(fields, "vehicle.manufacturer", vehicle.manufacturer());
      add(fields, "vehicle.model", vehicle.model());
      if (vehicle.vehicleType() != null) {
        add(fields, "vehicle.vehicleType", TypeLabels.of(vehicle.vehicleType()));
      }
    }
    MachineDetails machine = position.machine();
    if (machine != null) {
      identifier(fields, "machine.serialNumber", machine.serialNumber());
      add(fields, "machine.manufacturer", machine.manufacturer());
      add(fields, "machine.model", machine.model());
      add(fields, "machine.variant", machine.variant());
      add(fields, "machine.yearOfManufacture", text(machine.yearOfManufacture()));
      if (machine.machineType() != null) {
        add(fields, "machine.machineType", TypeLabels.of(machine.machineType()));
      }
    }
    SingleItemDetails item = position.singleItem();
    if (item != null) {
      identifier(fields, "singleItem.registrationPlate", item.registrationPlate());
      identifier(fields, "singleItem.serialNumber", item.serialNumber());
      add(fields, "singleItem.model", item.model());
      add(fields, "singleItem.yearOfManufacture", text(item.yearOfManufacture()));
    }
    if (position.harvest() != null) {
      add(fields, "harvest.cropType", TypeLabels.of(position.harvest().cropType()));
    }
    add(fields, "description", position.description());
    add(fields, "publicNote", position.publicNote());
    add(fields, INTERNAL_NOTE, position.internalNote());
    return fields;
  }

  /**
   * A number as text.
   *
   * @param number the number, if any
   * @return the text, if any
   */
  private static @Nullable String text(@Nullable Integer number) {
    return number == null ? null : number.toString();
  }

  /**
   * Adds a text field with a value.
   *
   * @param fields the fields
   * @param name the name of the field
   * @param value the value, if any
   */
  private static void add(List<Field> fields, String name, @Nullable String value) {
    if (value != null) {
      fields.add(new Field(name, value, SearchText.normalize(value), false));
    }
  }

  /**
   * Adds an identifier with a value.
   *
   * @param fields the fields
   * @param name the name of the field
   * @param value the value, if any
   */
  private static void identifier(List<Field> fields, String name, @Nullable String value) {
    if (value != null) {
      fields.add(new Field(name, value, SearchText.normalize(value), true));
    }
  }

  /**
   * A searched field.
   *
   * @param name its name as in the interface
   * @param value the value as entered
   * @param normalized the normalized value
   * @param identifier whether separators are disregarded
   */
  private record Field(String name, String value, String normalized, boolean identifier) {

    /**
     * Tells whether the field contains a word.
     *
     * @param word the word
     * @return true if it does
     */
    boolean contains(Word word) {
      return identifier ? word.inIdentifier(normalized) : word.in(normalized);
    }

    /**
     * Hides the values.
     *
     * @return the name only
     */
    @Override
    public String toString() {
      return "Field[" + name + "]";
    }
  }

  /**
   * A place where a word was found (contracts/openapi.yaml: PositionMatch).
   *
   * @param field the name of the field
   * @param text the value or an excerpt; null for the internal remark
   */
  public record Match(String field, @Nullable String text) {

    /**
     * Hides the text.
     *
     * @return the field only
     */
    @Override
    public String toString() {
      return "Match[" + field + "]";
    }
  }
}
