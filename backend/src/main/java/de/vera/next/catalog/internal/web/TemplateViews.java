package de.vera.next.catalog.internal.web;

import de.vera.next.catalog.internal.StoredTemplate;
import de.vera.next.catalog.internal.TemplateFields;
import java.util.LinkedHashMap;
import java.util.Map;

/** Answers of the catalog (037 contracts/api.md); missing properties are left out. */
final class TemplateViews {

  /** Not instantiable. */
  private TemplateViews() {}

  /**
   * A template for trusted persons.
   *
   * @param template the template
   * @return ID, properties and whether it is offered
   */
  static Map<String, Object> template(StoredTemplate template) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", template.id());
    TemplateFields.of(template.properties())
        .forEach((field, value) -> {
          if (value != null) {
            view.put(field, value);
          }
        });
    view.put("active", template.active());
    return view;
  }

  /**
   * A template for administrators.
   *
   * @param template the template
   * @return the view for trusted persons with version and time of the last change
   */
  static Map<String, Object> adminTemplate(StoredTemplate template) {
    Map<String, Object> view = template(template);
    view.put("version", template.version());
    view.put("updatedAt", template.updatedAt().toString());
    return view;
  }
}
