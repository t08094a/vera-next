package de.vera.next.export.internal;

import de.vera.next.mandate.ExportKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The groups of positions of a mandate in the file: rooms, stables and free groups (spec 015
 * FR-009), in the array {@code gruppen}. A position names its group in {@code gruppe}; the array
 * also holds groups without positions. The sort order appears only in the full export, like that of
 * the positions.
 */
final class ExportGroups {

  /** Prefix of the group values of a mandate. */
  private static final String PREFIX = "groups.";

  /** Kinds of a group in the file. */
  private static final Map<String, String> KINDS =
      Map.ofEntries(
          Map.entry("LIVING_ROOM", "WOHNZIMMER"),
          Map.entry("DINING_ROOM", "ESSZIMMER"),
          Map.entry("KITCHEN", "KUECHE"),
          Map.entry("BEDROOM", "SCHLAFZIMMER"),
          Map.entry("CHILDRENS_ROOM", "KINDERZIMMER"),
          Map.entry("YOUTH_ROOM", "JUGENDZIMMER"),
          Map.entry("GUEST_ROOM", "FREMDENZIMMER"),
          Map.entry("SEWING_ROOM", "NAEH_BUEGELZIMMER"),
          Map.entry("BATHROOM", "BAD_WC"),
          Map.entry("HALLWAY", "FLUR_DIELE"),
          Map.entry("STUDY", "ARBEITSZIMMER"),
          Map.entry("CELLAR", "KELLER"),
          Map.entry("ATTIC", "DACHBODEN"),
          Map.entry("GARAGE", "GARAGE"),
          Map.entry("OTHER_ROOM", "SONSTIGER_RAUM"),
          Map.entry("CATTLE_STABLE", "RINDERSTALL"),
          Map.entry("PIG_STABLE", "SCHWEINESTALL"),
          Map.entry("OTHER_STABLE", "SONSTIGER_STALL"),
          Map.entry("GENERAL", "GRUPPE"));

  /** Not instantiated. */
  private ExportGroups() {}

  /**
   * The groups of a mandate for the file.
   *
   * @param values the values of the mandate
   * @param kind the kind of export
   * @return one tree per group in the order of the mandate
   */
  static List<Map<String, Object>> of(Map<String, String> values, ExportKind kind) {
    Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
    for (Map.Entry<String, String> entry : values.entrySet()) {
      String path = entry.getKey();
      int point = path.indexOf('.', PREFIX.length());
      if (!path.startsWith(PREFIX) || point < 0) {
        continue;
      }
      Map<String, Object> tree =
          groups.computeIfAbsent(
              path.substring(PREFIX.length(), point), id -> new LinkedHashMap<>());
      String raw = entry.getValue();
      switch (path.substring(point + 1)) {
        case "insuredSum" -> tree.put("versicherungssumme", ExportFormat.sumName(raw));
        case "kind" -> tree.put("art", kindName(raw));
        case "name" -> tree.put("bezeichnung", raw);
        case "sortOrder" -> {
          if (kind == ExportKind.FULL) {
            tree.put("sortierung", Integer.valueOf(raw));
          }
        }
        default -> {
          // other values of a group are not exported
        }
      }
    }
    List<Map<String, Object>> ordered = new ArrayList<>();
    for (Map<String, Object> tree : groups.values()) {
      Map<String, Object> inOrder = new LinkedHashMap<>();
      for (String name : List.of("versicherungssumme", "art", "bezeichnung", "sortierung")) {
        Object value = tree.get(name);
        if (value != null) {
          inOrder.put(name, value);
        }
      }
      ordered.add(inOrder);
    }
    return ordered;
  }

  /**
   * Schema of a group.
   *
   * @param mapper the JSON mapper
   * @param kind the kind of export
   * @return the schema
   */
  static ObjectNode schema(JsonMapper mapper, ExportKind kind) {
    ObjectNode group = mapper.createObjectNode();
    group.put("type", "object").put("additionalProperties", false);
    group.put("description", "Eine Gruppe von Positionen unter einer Versicherungssumme (015)");
    ObjectNode properties = group.putObject("properties");
    ObjectNode sum = properties.putObject("versicherungssumme");
    sum.put("type", "string").put("description", "Name wie in versicherungssummen");
    ArrayNode sums = sum.putArray("enum");
    ExportFormat.sumNames().forEach(sums::add);
    ObjectNode art = properties.putObject("art");
    art.put("type", "string").put("description", "Raumart, Stallart oder GRUPPE");
    ArrayNode kinds = art.putArray("enum");
    KINDS.values().stream().sorted().forEach(kinds::add);
    properties
        .putObject("bezeichnung")
        .put("type", "string")
        .put(
            "description",
            "Bezeichnung, eindeutig je Versicherungssumme; so in positionen[].gruppe");
    if (kind == ExportKind.FULL) {
      properties
          .putObject("sortierung")
          .put("type", "integer")
          .put("minimum", 0)
          .put("description", "Sortierreihenfolge");
    }
    group.putArray("required").add("versicherungssumme").add("art").add("bezeichnung");
    return group;
  }

  /**
   * The kind of a group in the file.
   *
   * @param raw the kind of the mandate module
   * @return the German constant
   */
  private static String kindName(String raw) {
    String converted = KINDS.get(raw);
    if (converted == null) {
      throw new IllegalArgumentException("unknown group kind");
    }
    return converted;
  }
}
