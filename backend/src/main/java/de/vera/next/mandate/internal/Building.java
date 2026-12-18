package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Map;

/**
 * A building under the household contents of a mandate (spec 016 FR-006; data-model.md: Building),
 * part of the encrypted content. Its place in the order of the buildings is its place in {@link
 * MandateContent#buildings()}; there is no sort order field (research R13). {@link #toString()}
 * names no values, because the name is mandate content.
 *
 * @param id the ID, 22 characters Base64url; the first building of content stored before 016 has
 *     {@link #FIRST_BUILDING_ID}
 * @param name the name, 1 to 100 characters, unique in the mandate without regard to case
 * @param createdAt time of creation; stored like that of groups and positions, currently neither
 *     shown, logged nor exported
 */
public record Building(String id, String name, Instant createdAt) {

  /** ID of the first building that the normalization creates (research R3). */
  public static final String FIRST_BUILDING_ID = "AAAAAAAAAAAAAAAAAAAAAA";

  /** Name of the first building (016 FR-006). */
  public static final String FIRST_NAME = "Wohnhaus";

  /** Most buildings of a mandate (016 FR-013). */
  public static final int MAX_BUILDINGS = 20;

  /**
   * The first building of content without buildings: fixed ID, „Wohnhaus“, so every read of such
   * content shows the same building (research R3).
   *
   * @return the building
   */
  public static Building first() {
    return new Building(FIRST_BUILDING_ID, FIRST_NAME, Instant.EPOCH);
  }

  /**
   * The same building with another name.
   *
   * @param newName the name
   * @return the building
   */
  public Building withName(String newName) {
    return new Building(id, newName, createdAt);
  }

  /**
   * Adds the values for the change log.
   *
   * @param values the target
   * @param position the place in the order of the buildings, from 1
   */
  void putValues(Map<String, String> values, int position) {
    String prefix = "buildings." + id + ".";
    values.put(prefix + "name", name);
    values.put(prefix + "position", Integer.toString(position));
  }

  /**
   * Hides the name.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "Building[id=" + id + "]";
  }
}
