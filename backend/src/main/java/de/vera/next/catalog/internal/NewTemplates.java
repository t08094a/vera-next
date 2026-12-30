package de.vera.next.catalog.internal;

import de.vera.next.mandate.TemplateProperties;
import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Adds templates to the catalog under its rules, whoever adds them: an administrator (037), or a
 * decision on a proposal or an assignment (048 FR-006, FR-017).
 */
@Component
class NewTemplates {

  /** Most templates of a catalog, withdrawn ones included; fixed, a technical limit (FR-004). */
  static final int MAX_TEMPLATES = 2000;

  private final TemplateStore store;

  /**
   * Creates the component.
   *
   * @param store the templates
   */
  NewTemplates(TemplateStore store) {
    this.store = store;
  }

  /**
   * A valid template in its first version, not stored yet.
   *
   * @param properties the checked properties
   * @param legacyArticleId the article of the old system it is adopted from, or {@code null}
   * @param now time of the creation
   * @return the template
   */
  static StoredTemplate of(
      TemplateProperties properties, @Nullable String legacyArticleId, Instant now) {
    return new StoredTemplate(RandomIds.create(), properties, true, legacyArticleId, 1, now);
  }

  /**
   * Stores new templates; belongs to the running transaction.
   *
   * @param templates the templates
   * @throws ValidationFailedException {@code TOO_MANY} at {@code templates} or {@code DUPLICATE} at
   *     {@code title}
   */
  void add(List<StoredTemplate> templates) {
    if (store.count() + templates.size() > MAX_TEMPLATES) {
      throw new ValidationFailedException(List.of(new FieldError("templates", "TOO_MANY")));
    }
    unique(() -> store.insert(templates));
  }

  /**
   * Runs a write and reports a valid template of the same title, sum and group as field error.
   *
   * @param write the write
   */
  static void unique(Runnable write) {
    try {
      write.run();
    } catch (DuplicateKeyException duplicate) {
      throw new ValidationFailedException(List.of(new FieldError("title", "DUPLICATE")));
    }
  }
}
