package de.vera.next.export.internal;

import de.vera.next.mandate.ExportKind;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The positions of a mandate in {@code export.json} (010 FR-032): one object per position in the
 * array {@code positionen}, without photos and without the internal note. The export for the tax
 * authority holds only the fields with retention duty (010 FR-031).
 */
final class ExportPositions {

  /** Prefix of the position values in {@code ExportedMandate.values()}. */
  private static final String PREFIX = "positions.";

  /** Kinds of a value of a position. */
  enum Kind {
    /** Text, unchanged. */
    TEXT,
    /** Amount as text with two decimals. */
    AMOUNT,
    /** Whole number. */
    INTEGER,
    /** {@code YYYY-MM-DD}. */
    DATE,
    /** {@code ALLGEMEIN} or {@code KFZ}. */
    POSITION_KIND,
    /** Name of an insured sum as in {@code versicherungssummen}. */
    SUM,
    /** Kind of vehicle as a German constant. */
    VEHICLE_TYPE
  }

  /**
   * A field of a position.
   *
   * @param name the name within the position, groups separated by a point
   * @param source the field within {@code positions.<id>.}
   * @param kind the kind of value
   * @param required whether every position has it
   * @param fullOnly whether it is only part of the full export
   * @param description the meaning, written to {@code schema.json}
   */
  record Field(
      String name,
      String source,
      Kind kind,
      boolean required,
      boolean fullOnly,
      String description) {}

  /** Fields in the order of the file. */
  static final List<Field> FIELDS =
      List.of(
          new Field("art", "kind", Kind.POSITION_KIND, true, false, "ALLGEMEIN oder KFZ"),
          new Field(
              "versicherungssumme",
              "insuredSum",
              Kind.SUM,
              true,
              false,
              "Versicherungssumme der Position, Name wie in versicherungssummen"),
          new Field("titel", "title", Kind.TEXT, true, false, "Titel"),
          new Field("betrag", "amount", Kind.AMOUNT, true, false, "Betrag je Stück"),
          new Field("anzahl", "quantity", Kind.INTEGER, true, false, "Anzahl"),
          new Field("sortierung", "sortOrder", Kind.INTEGER, false, true, "Sortierreihenfolge"),
          new Field("beschreibung", "description", Kind.TEXT, false, true, "Beschreibung"),
          new Field(
              "bemerkungExtern",
              "publicNote",
              Kind.TEXT,
              false,
              true,
              "Bemerkung für den Versicherungsnehmer"),
          new Field(
              "fahrzeug.kennzeichen",
              "vehicle.registrationPlate",
              Kind.TEXT,
              false,
              false,
              "Amtliches Kennzeichen"),
          new Field(
              "fahrzeug.fin",
              "vehicle.vin",
              Kind.TEXT,
              false,
              false,
              "Fahrzeug-Identifizierungsnummer"),
          new Field(
              "fahrzeug.hersteller", "vehicle.manufacturer", Kind.TEXT, false, false, "Hersteller"),
          new Field("fahrzeug.modell", "vehicle.model", Kind.TEXT, false, false, "Typ / Modell"),
          new Field(
              "fahrzeug.art",
              "vehicle.vehicleType",
              Kind.VEHICLE_TYPE,
              false,
              false,
              "Fahrzeugart"),
          new Field(
              "fahrzeug.erstzulassung",
              "vehicle.firstRegistration",
              Kind.DATE,
              false,
              false,
              "Erstzulassung"));

  /** Kinds of a position in the file. */
  private static final Map<String, String> KINDS = Map.of("GENERAL", "ALLGEMEIN", "VEHICLE", "KFZ");

  /** Kinds of a vehicle in the file. */
  private static final Map<String, String> VEHICLE_TYPES =
      Map.of(
          "CAR", "PKW",
          "TRUCK", "LKW",
          "TRACTOR", "ZUGMASCHINE",
          "TRAILER", "ANHAENGER",
          "SELF_PROPELLED_MACHINE", "ARBEITSMASCHINE",
          "MOTORCYCLE", "KRAFTRAD",
          "OTHER", "SONSTIGES");

  /** Not instantiated. */
  private ExportPositions() {}

  /**
   * The positions of a mandate for the file. Values that are not in the field table, such as the
   * internal note and the photo, are left out.
   *
   * @param values the values of the mandate
   * @param kind the kind of export
   * @return one tree per position in the order of the mandate
   */
  static List<Map<String, Object>> of(Map<String, String> values, ExportKind kind) {
    Map<String, Map<String, Object>> positions = new LinkedHashMap<>();
    for (Map.Entry<String, String> entry : values.entrySet()) {
      String path = entry.getKey();
      if (!path.startsWith(PREFIX)) {
        continue;
      }
      int point = path.indexOf('.', PREFIX.length());
      if (point < 0) {
        continue;
      }
      Field field = field(path.substring(point + 1), kind);
      if (field != null) {
        Map<String, Object> tree =
            positions.computeIfAbsent(
                path.substring(PREFIX.length(), point), id -> new LinkedHashMap<>());
        put(tree, field.name(), converted(field.kind(), entry.getValue()));
      }
    }
    List<Map<String, Object>> ordered = new ArrayList<>();
    for (Map<String, Object> tree : positions.values()) {
      ordered.add(inFieldOrder(tree));
    }
    return ordered;
  }

  /**
   * Schema of a position.
   *
   * @param mapper the JSON mapper
   * @param kind the kind of export
   * @return the schema
   */
  static ObjectNode schema(JsonMapper mapper, ExportKind kind) {
    ObjectNode position = object(mapper, "Eine Position (Einzelstück) einer Versicherungssumme");
    ObjectNode properties = (ObjectNode) position.get("properties");
    ObjectNode vehicle = object(mapper, "Fahrzeugangaben, nur bei KFZ");
    ArrayNode required = position.putArray("required");
    for (Field field : FIELDS) {
      if (field.fullOnly() && kind != ExportKind.FULL) {
        continue;
      }
      if (field.name().startsWith("fahrzeug.")) {
        value(
            (ObjectNode) vehicle.get("properties"),
            field.name().substring("fahrzeug.".length()),
            field);
      } else {
        value(properties, field.name(), field);
        if (field.required()) {
          required.add(field.name());
        }
      }
    }
    properties.set("fahrzeug", vehicle);
    return position;
  }

  /**
   * The field of a position value.
   *
   * @param source the field within the position
   * @param kind the kind of export
   * @return the field, or {@code null} if it is not exported
   */
  private static @Nullable Field field(String source, ExportKind kind) {
    for (Field field : FIELDS) {
      if (field.source().equals(source) && (kind == ExportKind.FULL || !field.fullOnly())) {
        return field;
      }
    }
    return null;
  }

  /**
   * Converts a value.
   *
   * @param kind the kind of value
   * @param raw the value as text
   * @return text or number
   */
  private static Object converted(Kind kind, String raw) {
    return switch (kind) {
      case TEXT, DATE -> raw;
      case AMOUNT -> new BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
      case INTEGER -> Integer.valueOf(raw);
      case POSITION_KIND -> constant(KINDS, raw);
      case SUM -> ExportFormat.sumName(raw);
      case VEHICLE_TYPE -> constant(VEHICLE_TYPES, raw);
    };
  }

  /**
   * A German constant.
   *
   * @param constants the constants
   * @param raw the constant of the mandate module
   * @return the constant of the file
   */
  private static String constant(Map<String, String> constants, String raw) {
    String converted = constants.get(raw);
    if (converted == null) {
      throw new IllegalArgumentException("unknown constant");
    }
    return converted;
  }

  /**
   * Orders the entries of a position as the field table.
   *
   * @param tree the position
   * @return the ordered position
   */
  private static Map<String, Object> inFieldOrder(Map<String, Object> tree) {
    Map<String, Object> ordered = new LinkedHashMap<>();
    for (Field field : FIELDS) {
      String top = field.name().split("\\.", 2)[0];
      Object value = tree.get(top);
      if (value != null && !ordered.containsKey(top)) {
        ordered.put(top, value);
      }
    }
    return ordered;
  }

  /**
   * Puts a value under a name with at most one group.
   *
   * @param tree the position
   * @param name the name
   * @param value the value
   */
  @SuppressWarnings("unchecked") // the tree holds maps for groups only
  private static void put(Map<String, Object> tree, String name, Object value) {
    int point = name.indexOf('.');
    if (point < 0) {
      tree.put(name, value);
      return;
    }
    Map<String, Object> group =
        (Map<String, Object>)
            tree.computeIfAbsent(
                name.substring(0, point), g -> new LinkedHashMap<String, Object>());
    group.put(name.substring(point + 1), value);
  }

  /**
   * Adds the schema of a value.
   *
   * @param properties the properties of the object
   * @param name the name within the object
   * @param field the field
   */
  private static void value(ObjectNode properties, String name, Field field) {
    ObjectNode value = properties.putObject(name);
    value.put("type", field.kind() == Kind.INTEGER ? "integer" : "string");
    List<String> constants =
        switch (field.kind()) {
          case POSITION_KIND -> KINDS.values().stream().sorted().toList();
          case VEHICLE_TYPE -> VEHICLE_TYPES.values().stream().sorted().toList();
          case SUM -> ExportFormat.sumNames();
          case TEXT, AMOUNT, INTEGER, DATE -> List.of();
        };
    if (!constants.isEmpty()) {
      ArrayNode values = value.putArray("enum");
      constants.forEach(values::add);
    }
    if (field.kind() == Kind.AMOUNT) {
      value.put("pattern", ExportFormat.AMOUNT_PATTERN);
    } else if (field.kind() == Kind.DATE) {
      value.put("pattern", ExportFormat.DATE_PATTERN);
    } else if (field.kind() == Kind.INTEGER) {
      value.put("minimum", 0);
    }
    value.put("description", field.description());
  }

  /**
   * An object schema without further properties.
   *
   * @param mapper the JSON mapper
   * @param description the meaning
   * @return the schema with empty properties
   */
  private static ObjectNode object(JsonMapper mapper, String description) {
    ObjectNode object = mapper.createObjectNode();
    object.put("type", "object").put("additionalProperties", false);
    object.put("description", description);
    object.putObject("properties");
    return object;
  }
}
