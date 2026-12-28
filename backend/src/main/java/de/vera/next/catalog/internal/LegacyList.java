package de.vera.next.catalog.internal;

import de.vera.next.mandate.LegacyTemplate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Compares the list of the old system with the catalog (037 FR-016, research R7). */
final class LegacyList {

  /** Not instantiable. */
  private LegacyList() {}

  /**
   * The articles without a template.
   *
   * @param list the list of the old system
   * @param templates the whole catalog, withdrawn templates included
   * @return the articles that were never adopted and whose title is free in their sum and group
   */
  static List<LegacyTemplate> missing(List<LegacyTemplate> list, List<StoredTemplate> templates) {
    Set<String> articles = new HashSet<>();
    Set<String> keys = new HashSet<>();
    for (StoredTemplate template : templates) {
      if (template.legacyArticleId() != null) {
        articles.add(template.legacyArticleId());
      }
      if (template.active()) {
        keys.add(StoredTemplate.key(template.properties()));
      }
    }
    return list.stream()
        .filter(entry ->
            !articles.contains(entry.articleId())
                && !keys.contains(StoredTemplate.key(entry.properties())))
        .toList();
  }
}
