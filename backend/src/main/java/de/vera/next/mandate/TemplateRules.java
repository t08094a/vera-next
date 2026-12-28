package de.vera.next.mandate;

import java.util.Comparator;
import java.util.List;

/**
 * The rules for templates of positions (037 FR-002, FR-018; research R1; ADR 0034).
 *
 * <p>They live here, because the kinds, types and groups of positions belong to {@code mandate}: a
 * template that passes can be used for a position without a contradiction. The module {@code
 * catalog} keeps the templates and uses this interface.
 */
public interface TemplateRules {

  /**
   * Checks the properties of a template.
   *
   * @param unchecked the input
   * @return the properties with trimmed title
   * @throws de.vera.next.shared.ValidationFailedException with every field error found, without
   *     values
   */
  TemplateProperties check(TemplateProperties unchecked);

  /**
   * The order of a list of templates: by sum and group as in the form of a position, then by title
   * in German order.
   *
   * @return the order of checked properties
   */
  Comparator<TemplateProperties> order();

  /**
   * The list of templates of the old system, without „Sonstiges“, headings and the doubles of the
   * harvest values.
   *
   * @return the templates in the order of their article IDs
   */
  List<LegacyTemplate> legacyList();
}
