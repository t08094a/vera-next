package de.vera.next.catalog.internal;

import de.vera.next.mandate.TemplateProperties;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * A template as stored (037 data-model.md: position_templates).
 *
 * @param id the random ID that positions refer to
 * @param properties the checked properties
 * @param active {@code false} once withdrawn; templates are never removed (FR-004)
 * @param legacyArticleId the article of the old system it was adopted from, or {@code null}
 * @param version counts the changes, from 1
 * @param updatedAt time of the last change
 */
public record StoredTemplate(
    String id,
    TemplateProperties properties,
    boolean active,
    @Nullable String legacyArticleId,
    long version,
    Instant updatedAt) {

  /** Field of the unique key of valid templates. */
  static final String ACTIVE_KEY = "activeKey";

  /** Field of the article of the old system. */
  static final String LEGACY_ARTICLE = "legacyArticleId";

  /**
   * What makes a valid template unique: sum, group and title without regard to case (FR-003).
   *
   * @param properties the properties
   * @return the key
   */
  static String key(TemplateProperties properties) {
    return properties.insuredSum()
        + "|"
        + Objects.requireNonNullElse(properties.group(), "")
        + "|"
        + Objects.requireNonNull(properties.title()).toLowerCase(Locale.ROOT);
  }

  /**
   * The next version of this template.
   *
   * @param changed the properties after the change
   * @param valid whether the template is offered after the change
   * @param now time of the change
   * @return the changed template
   */
  StoredTemplate next(TemplateProperties changed, boolean valid, Instant now) {
    return new StoredTemplate(id, changed, valid, legacyArticleId, version + 1, now);
  }

  /**
   * The document of this template. Missing properties are left out; withdrawn templates have no
   * unique key, so that their title can be used again.
   *
   * @return the document
   */
  Document toDocument() {
    Document document = new Document("_id", id);
    TemplateFields.of(properties).forEach((field, value) -> put(document, field, value));
    document.append("active", active);
    put(document, ACTIVE_KEY, active ? key(properties) : null);
    put(document, LEGACY_ARTICLE, legacyArticleId);
    return document.append("version", version).append("updatedAt", Date.from(updatedAt));
  }

  /**
   * Reads a template.
   *
   * @param document the document
   * @return the template
   */
  static StoredTemplate from(Document document) {
    return new StoredTemplate(
        document.getString("_id"),
        new TemplateProperties(
            document.getString("insuredSum"),
            document.getString("group"),
            document.getString("title"),
            document.getString("kind"),
            document.getString("machineType"),
            document.getString("vehicleType"),
            document.getString("cropType"),
            document.getString("measureUnit")),
        document.getBoolean("active", false),
        document.getString(LEGACY_ARTICLE),
        document.get("version", Number.class).longValue(),
        document.getDate("updatedAt").toInstant());
  }

  /**
   * Adds a value unless it is missing.
   *
   * @param document the document
   * @param field the field
   * @param value the value, or {@code null}
   */
  private static void put(Document document, String field, @Nullable String value) {
    if (value != null) {
      document.append(field, value);
    }
  }
}
