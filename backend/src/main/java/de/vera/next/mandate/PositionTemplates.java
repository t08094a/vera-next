package de.vera.next.mandate;

import java.util.Map;
import java.util.Set;

/**
 * Port to the catalog of position templates (037; docs/adr/0034), implemented by {@code catalog}.
 * {@code mandate} keeps only the ID of a template and asks here whether it exists and how it is
 * called; it never reads the properties, because a position does not follow its template (FR-013).
 */
public interface PositionTemplates {

  /**
   * Tells whether a template exists, valid or withdrawn.
   *
   * @param templateId the ID
   * @return {@code true} if it exists
   */
  boolean exists(String templateId);

  /**
   * Finds the templates that were adopted from articles of the old system (FR-017).
   *
   * @param articleIds the article numbers
   * @return article number to template ID; articles without a template are missing
   */
  Map<String, String> idsByLegacyArticle(Set<String> articleIds);

  /**
   * Returns the titles of templates as they are today, withdrawn ones included.
   *
   * @param templateIds the IDs
   * @return ID to title; unknown IDs are missing
   */
  Map<String, String> titles(Set<String> templateIds);

  /**
   * Returns the templates that positions without a template of their own were assigned to later
   * (048 FR-019, FR-021).
   *
   * @param positionIds the positions
   * @return position ID to template ID; positions without an assignment are missing
   */
  Map<String, String> assigned(Set<String> positionIds);

  /**
   * Tells whether a proposal for a position is open (048 FR-003).
   *
   * @param positionId the position
   * @return {@code true} if it is
   */
  boolean proposed(String positionId);
}
