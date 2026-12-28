package de.vera.next.catalog.internal;

import de.vera.next.mandate.PositionTemplates;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Tells {@code mandate} which templates exist and how they are called (037 FR-009, FR-010, FR-017);
 * no other property. Reads the catalog on every call, so a change applies at once.
 */
@ConditionalOnWebApplication
@Component
class TemplateDirectory implements PositionTemplates {

  private final TemplateStore store;

  /**
   * Creates the directory.
   *
   * @param store the templates
   */
  TemplateDirectory(TemplateStore store) {
    this.store = store;
  }

  @Override
  public boolean exists(String templateId) {
    return store.find(templateId).isPresent();
  }

  @Override
  public Map<String, String> idsByLegacyArticle(Set<String> articleIds) {
    return store.idsByLegacyArticle(articleIds);
  }

  @Override
  public Map<String, String> titles(Set<String> templateIds) {
    return store.titles(templateIds);
  }
}
