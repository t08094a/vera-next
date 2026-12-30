package de.vera.next.catalog.internal;

import de.vera.next.mandate.TemplateProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/** The properties of a template by field name, for storage, history and answers (037). */
public final class TemplateFields {

  /** Not instantiable. */
  private TemplateFields() {}

  /**
   * Lists the properties.
   *
   * @param properties the properties
   * @return the values by field name in the order of the form; missing ones as {@code null}
   */
  public static Map<String, @Nullable String> of(TemplateProperties properties) {
    Map<String, @Nullable String> fields = new LinkedHashMap<>();
    fields.put("insuredSum", properties.insuredSum());
    fields.put("group", properties.group());
    fields.put("title", properties.title());
    fields.put("kind", properties.kind());
    fields.put("machineType", properties.machineType());
    fields.put("vehicleType", properties.vehicleType());
    fields.put("cropType", properties.cropType());
    fields.put("measureUnit", properties.measureUnit());
    return fields;
  }

  /**
   * Reads the properties of a stored template or proposal.
   *
   * @param document the document
   * @return the properties; missing ones as {@code null}
   */
  static TemplateProperties from(Document document) {
    return new TemplateProperties(
        document.getString("insuredSum"),
        document.getString("group"),
        document.getString("title"),
        document.getString("kind"),
        document.getString("machineType"),
        document.getString("vehicleType"),
        document.getString("cropType"),
        document.getString("measureUnit"));
  }
}
