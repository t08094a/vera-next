package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.search.PositionMatcher.Match;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Result of a search (contracts/openapi.yaml: PositionSearchResult; data-model.md: SearchResult).
 *
 * @param total the number of all hits
 * @param complete false if not all mandates could be searched (026 FR-013)
 * @param hits the first {@link #MAX_HITS} hits
 */
public record SearchResult(int total, boolean complete, List<Hit> hits) {

  /** Most hits of an answer (FR-008). */
  public static final int MAX_HITS = 200;

  /**
   * Hides the hits.
   *
   * @return the numbers only
   */
  @Override
  public String toString() {
    return "SearchResult[total=" + total + ", complete=" + complete + "]";
  }

  /**
   * A found position (data-model.md: Hit); never holds bank data or the text of an internal remark.
   *
   * @param mandateId the mandate
   * @param mandateNumber its number
   * @param policyholderName the name in the found state
   * @param archived whether the mandate is effectively archived
   * @param terminationKind kind of the termination, if terminated
   * @param terminationEndsOn end of the contract, if terminated
   * @param versionNumber the version the hit opens, or null for the mandate page
   * @param positionId the position
   * @param title its title
   * @param amount the amount per piece
   * @param quantity the number of pieces
   * @param insuredSum the field name of the insured sum
   * @param groupName the group or room, if any
   * @param buildingName the building, if the mandate has several
   * @param matches where the term was found besides the title
   * @param state how it differs from the insurance valid today
   * @param stateVersion the version the mark names, if any
   * @param stateDate the date the mark names, if any
   */
  public record Hit(
      String mandateId,
      int mandateNumber,
      String policyholderName,
      boolean archived,
      @Nullable String terminationKind,
      @Nullable LocalDate terminationEndsOn,
      @Nullable Integer versionNumber,
      String positionId,
      String title,
      String amount,
      String quantity,
      String insuredSum,
      @Nullable String groupName,
      @Nullable String buildingName,
      List<Match> matches,
      HitState.Kind state,
      @Nullable Integer stateVersion,
      @Nullable LocalDate stateDate) {

    /**
     * Hides the content.
     *
     * @return the IDs only
     */
    @Override
    public String toString() {
      return "Hit[mandateId=" + mandateId + ", positionId=" + positionId + "]";
    }
  }
}
