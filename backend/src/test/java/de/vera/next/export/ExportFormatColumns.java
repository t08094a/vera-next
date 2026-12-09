package de.vera.next.export;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Flattens mandates and their schema into columns, as a spreadsheet would (005 SC-004). */
final class ExportFormatColumns {

  /** Not instantiable. */
  private ExportFormatColumns() {}

  /**
   * The columns named by the schema of a mandate: every leaf property in point notation.
   *
   * @param schema the schema of a mandate
   * @return the columns in schema order
   */
  static List<String> columns(JsonNode schema) {
    List<String> columns = new ArrayList<>();
    collect(schema, "", columns);
    return columns;
  }

  /**
   * The leaves of a mandate in point notation.
   *
   * @param mandate the mandate
   * @return the names of the present values
   */
  static List<String> leaves(JsonNode mandate) {
    List<String> leaves = new ArrayList<>();
    for (Map.Entry<String, JsonNode> entry : mandate.properties()) {
      if (entry.getValue().isObject()) {
        for (String leaf : leaves(entry.getValue())) {
          leaves.add(entry.getKey() + "." + leaf);
        }
      } else {
        leaves.add(entry.getKey());
      }
    }
    return leaves;
  }

  /**
   * Collects the leaf properties of an object schema.
   *
   * @param schema the schema
   * @param prefix the prefix of the names
   * @param columns the collected names
   */
  private static void collect(JsonNode schema, String prefix, List<String> columns) {
    for (Map.Entry<String, JsonNode> property : schema.path("properties").properties()) {
      if ("object".equals(property.getValue().path("type").asString())) {
        collect(property.getValue(), prefix + property.getKey() + ".", columns);
      } else {
        columns.add(prefix + property.getKey());
      }
    }
  }
}
