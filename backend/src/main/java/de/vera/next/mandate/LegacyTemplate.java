package de.vera.next.mandate;

/**
 * A template of the list of the old system (037 FR-016, research R7).
 *
 * @param articleId the 13 digits of the article in the old system
 * @param properties the properties, which pass {@link TemplateRules#check}
 */
public record LegacyTemplate(String articleId, TemplateProperties properties) {}
