package de.vera.next.catalog.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Reading and writing of the templates (037 data-model.md: position_templates). */
@Component
public class TemplateStore {

  /** Collection of the templates. */
  static final String COLLECTION = "position_templates";

  private final MongoTemplate mongo;
  private final TemplateRules rules;

  /**
   * Creates the store.
   *
   * @param mongo database access
   * @param rules the order of sums and groups
   */
  TemplateStore(MongoTemplate mongo, TemplateRules rules) {
    this.mongo = mongo;
    this.rules = rules;
  }

  /**
   * Reads the whole catalog, withdrawn templates included.
   *
   * @return the templates by sum, group and title
   */
  public List<StoredTemplate> all() {
    return mongo.findAll(Document.class, COLLECTION).stream()
        .map(StoredTemplate::from)
        .sorted(Comparator.comparing(StoredTemplate::properties, rules.order()))
        .toList();
  }

  /**
   * Finds a template.
   *
   * @param id the ID
   * @return the template, if it exists
   */
  Optional<StoredTemplate> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(StoredTemplate::from);
  }

  /**
   * Finds a template that positions can be assigned to (048 FR-007, FR-017).
   *
   * @param id the unchecked ID
   * @return the valid template
   * @throws ValidationFailedException at {@code templateId}: {@code REQUIRED}, or {@code UNKNOWN},
   *     also for a withdrawn one
   */
  StoredTemplate assignable(@Nullable String id) {
    if (id == null) {
      throw new ValidationFailedException(List.of(new FieldError("templateId", "REQUIRED")));
    }
    return find(id)
        .filter(StoredTemplate::active)
        .orElseThrow(
            () -> new ValidationFailedException(List.of(new FieldError("templateId", "UNKNOWN"))));
  }

  /**
   * Finds the templates adopted from articles of the old system.
   *
   * @param articleIds the article numbers
   * @return article number to template ID
   */
  Map<String, String> idsByLegacyArticle(Set<String> articleIds) {
    return map(StoredTemplate.LEGACY_ARTICLE, articleIds, StoredTemplate.LEGACY_ARTICLE, "_id");
  }

  /**
   * Reads the titles of templates.
   *
   * @param ids the template IDs
   * @return ID to title
   */
  Map<String, String> titles(Set<String> ids) {
    return map("_id", ids, "_id", "title");
  }

  /**
   * Reads two fields of the templates with given values.
   *
   * @param field the field to search
   * @param values the values
   * @param key the field of the keys
   * @param value the field of the values
   * @return key to value of the templates found
   */
  private Map<String, String> map(String field, Set<String> values, String key, String value) {
    if (values.isEmpty()) {
      return Map.of();
    }
    return mongo.find(Query.query(where(field).in(values)), Document.class, COLLECTION).stream()
        .collect(Collectors.toMap(found -> found.getString(key), found -> found.getString(value)));
  }

  /**
   * Counts the templates, withdrawn ones included.
   *
   * @return the number
   */
  long count() {
    return mongo.count(new Query(), COLLECTION);
  }

  /**
   * Stores new templates.
   *
   * @param templates the templates
   * @throws org.springframework.dao.DuplicateKeyException if a valid template of the same title,
   *     sum and group exists
   */
  void insert(List<StoredTemplate> templates) {
    mongo.insert(templates.stream().map(StoredTemplate::toDocument).toList(), COLLECTION);
  }

  /**
   * Replaces a template, if nobody changed it since.
   *
   * @param changed the changed template with its new version
   * @return whether the version before was still the stored one
   * @throws org.springframework.dao.DuplicateKeyException if a valid template of the same title,
   *     sum and group exists
   */
  boolean replace(StoredTemplate changed) {
    Query before =
        Query.query(where("_id").is(changed.id()).and("version").is(changed.version() - 1));
    return mongo.replace(before, changed.toDocument(), COLLECTION).getMatchedCount() == 1;
  }
}
