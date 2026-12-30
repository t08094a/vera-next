package de.vera.next.mandate;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Positions without a template of their own in the mandates of every trusted person (048 research
 * R3), published for {@code catalog}. Hands out only the fields of {@link Found}; the caller checks
 * the role, records the read and never shows the IDs.
 */
public interface FreePositions {

  /**
   * Reads the positions of the running mandates as they are today, open versions included (048
   * FR-013).
   *
   * @return the positions, how many mandates were read and how many could not be
   */
  Reading read();

  /**
   * Tells whether a position exists in an insured sum and has no template of its own. A template
   * belongs to one sum, so a position that has moved to another one no longer matches it (048
   * FR-009).
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @param insuredSum the field name of the insured sum
   * @return {@code false} also for a deleted, restricted, reduced or unreadable mandate
   */
  boolean isFree(String mandateId, String positionId, String insuredSum);

  /**
   * Tells which mandates still have positions: neither deleted nor reduced by the retention run.
   *
   * @param mandateIds the mandates
   * @return those that are kept
   */
  Set<String> kept(Collection<String> mandateIds);

  /**
   * The positions of all running mandates.
   *
   * @param positions the positions without a template of their own
   * @param mandates the number of mandates read
   * @param unreadable the number of mandates that could not be read and are missing
   */
  record Reading(List<Found> positions, int mandates, int unreadable) {}

  /**
   * A position without a template of its own; {@link #toString()} names no values.
   *
   * @param mandateId the mandate, never shown
   * @param positionId the position, never shown
   * @param insuredSum the field name of the insured sum
   * @param group the kind of the room, stable or standard group; {@code null} without group or in a
   *     free one, which no template knows
   * @param title the title as entered
   * @param words the words of the title without regard to case, umlauts, accents and punctuation;
   *     at least one
   * @param value the amount times the quantity
   */
  record Found(
      String mandateId,
      String positionId,
      String insuredSum,
      @Nullable String group,
      String title,
      List<String> words,
      BigDecimal value) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Found[redacted]";
    }
  }
}
