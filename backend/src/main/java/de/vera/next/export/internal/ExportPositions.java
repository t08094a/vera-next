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

  /** Source of the group of a position; exported as the name of the group (015 FR-009). */
  private static final String GROUP_SOURCE = "groupId";

  /**
   * Pseudo source of the building of a position, derived from its group (016 research R9); no value
   * of a mandate has this path.
   */
  private static final String BUILDING_SOURCE = "groupId.building";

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
    /** Positive decimal number as text with at most three decimals. */
    MEASURE,
    /** {@code ALLGEMEIN}, {@code KFZ}, {@code MASCHINE} or {@code ERNTEWERT}. */
    POSITION_KIND,
    /** Name of an insured sum as in {@code versicherungssummen}. */
    SUM,
    /** Kind of vehicle as a German constant. */
    VEHICLE_TYPE,
    /** Kind of machine as a German constant. */
    MACHINE_TYPE,
    /** Unit of a measure as a constant. */
    UNIT,
    /** Number of a harvest value, at most two decimals (014). */
    HARVEST_DECIMAL,
    /** Crop type of a harvest value (014). */
    CROP_TYPE,
    /** Unit of the yield of a Sonderkultur (014). */
    HARVEST_UNIT,
    /** {@code true} or {@code false} (019). */
    BOOLEAN
  }

  /**
   * A field of a position.
   *
   * @param name the name within the position, groups separated by a point
   * @param source the field within {@code positions.<id>.}
   * @param kind the kind of value
   * @param required whether every position has it, or within a group every group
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
          new Field(
              "art",
              "kind",
              Kind.POSITION_KIND,
              true,
              false,
              "ALLGEMEIN, KFZ, MASCHINE oder ERNTEWERT"),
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
          new Field(
              "gruppe",
              GROUP_SOURCE,
              Kind.TEXT,
              false,
              false,
              "Bezeichnung der Gruppe, etwa Raum oder Stall, zu der die Position gehört (seit 015)"),
          new Field(
              "gebaeude",
              BUILDING_SOURCE,
              Kind.TEXT,
              false,
              false,
              "Bezeichnung des Gebäudes der Gruppe; nur bei hausrat (seit 016)"),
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
              "vorlage",
              "template",
              Kind.TEXT,
              false,
              true,
              "Heutiger Titel der Positionsvorlage, aus der die Position entstand (seit 037)"),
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
              "Erstzulassung"),
          new Field(
              "maschine.fabrikat", "machine.manufacturer", Kind.TEXT, true, false, "Fabrikat"),
          new Field("maschine.typ", "machine.model", Kind.TEXT, false, false, "Typ"),
          new Field(
              "maschine.seriennummer",
              "machine.serialNumber",
              Kind.TEXT,
              false,
              false,
              "Fahrgestell- oder Seriennummer"),
          new Field(
              "maschine.baujahr",
              "machine.yearOfManufacture",
              Kind.INTEGER,
              false,
              false,
              "Baujahr"),
          new Field(
              "maschine.ausfuehrung", "machine.variant", Kind.TEXT, false, false, "Ausführung"),
          new Field(
              "maschine.art",
              "machine.machineType",
              Kind.MACHINE_TYPE,
              false,
              false,
              "Maschinenart"),
          new Field("menge.wert", "measure.value", Kind.MEASURE, true, false, "Menge"),
          new Field("menge.einheit", "measure.unit", Kind.UNIT, true, false, "Einheit der Menge"),
          new Field(
              "erntewert.fruchtart", "harvest.cropType", Kind.CROP_TYPE, true, false, "Fruchtart"),
          new Field(
              "erntewert.flaeche",
              "harvest.area",
              Kind.HARVEST_DECIMAL,
              false,
              false,
              "Fläche in ha"),
          new Field(
              "erntewert.ertragJeHa",
              "harvest.yieldPerHectare",
              Kind.HARVEST_DECIMAL,
              false,
              false,
              "Ertrag je ha, in dt oder bei SONDERKULTUR in ertragseinheit"),
          new Field(
              "erntewert.ertragseinheit",
              "harvest.yieldUnit",
              Kind.HARVEST_UNIT,
              false,
              false,
              "Einheit des Ertrags, nur bei SONDERKULTUR"),
          new Field(
              "erntewert.menge",
              "harvest.quantity",
              Kind.HARVEST_DECIMAL,
              false,
              false,
              "Menge in dt (FUTTERZUKAUF) oder m³ (SILOMAIS)"),
          new Field(
              "erntewert.preis",
              "harvest.price",
              Kind.HARVEST_DECIMAL,
              false,
              false,
              "Preis in € je Einheit"),
          new Field(
              "einzelstueck.ueberwiegendAusserhalb",
              "singleItem.mostlyUsedOutside",
              Kind.BOOLEAN,
              true,
              false,
              "Mehr als der Anteil der Regeln außerhalb des Versicherungsbetriebs eingesetzt"),
          new Field(
              "einzelstueck.fremdarbeitendeBruchteilsgemeinschaft",
              "singleItem.contractingCommunity",
              Kind.BOOLEAN,
              true,
              false,
              "Gehört zu einer fremdarbeitenden Bruchteilsgemeinschaft"),
          new Field(
              "einzelstueck.ersteAbschreibungZum",
              "singleItem.firstDepreciationOn",
              Kind.DATE,
              false,
              false,
              "1. Januar der ersten Abschreibung, nur unter totesInventarEinzelstuecke"),
          new Field(
              "einzelstueck.anschaffungAm",
              "singleItem.acquiredOn",
              Kind.DATE,
              false,
              false,
              "Anschaffungsdatum"),
          new Field(
              "einzelstueck.preis",
              "singleItem.price",
              Kind.AMOUNT,
              false,
              false,
              "Preis; bei optierenden Mandaten ohne Umsatzsteuer"),
          new Field(
              "einzelstueck.bauart", "singleItem.model", Kind.TEXT, false, false, "Bauart/Typ"),
          new Field(
              "einzelstueck.baujahr",
              "singleItem.yearOfManufacture",
              Kind.INTEGER,
              false,
              false,
              "Baujahr"),
          new Field(
              "einzelstueck.kennzeichen",
              "singleItem.registrationPlate",
              Kind.TEXT,
              false,
              false,
              "Polizeiliches Kennzeichen"),
          new Field(
              "einzelstueck.nummer",
              "singleItem.serialNumber",
              Kind.TEXT,
              false,
              false,
              "Maschinen- bzw. Fahrgestellnummer"));

  /** Groups of a position in the file, with their meaning. */
  private static final Map<String, String> GROUPS =
      Map.of(
          "fahrzeug", "Fahrzeugangaben, nur bei KFZ",
          "maschine", "Maschinenangaben, nur bei MASCHINE",
          "menge", "Menge mit Einheit, nur bei ALLGEMEIN und MASCHINE",
          "erntewert", "Angaben zur Berechnung, nur bei ERNTEWERT",
          "einzelstueck",
              "Einzelstück über der Wertgrenze im Toten Inventar (seit 019); ohne"
                  + " Abschreibungsplan und ohne Werte zu einem Stichtag");

  /** Pattern of a measure. */
  static final String MEASURE_PATTERN = "^(0|[1-9][0-9]{0,8})(\\.[0-9]{1,3})?$";

  /** Kinds of a position in the file. */
  static final String HARVEST_DECIMAL_PATTERN = "^(0|[1-9][0-9]{0,7})(\\.[0-9]{1,2})?$";

  private static final Map<String, String> KINDS =
      Map.of(
          "GENERAL", "ALLGEMEIN", "VEHICLE", "KFZ", "MACHINE", "MASCHINE", "HARVEST", "ERNTEWERT");

  private static final Map<String, String> CROP_TYPES =
      Map.of(
          "GRAIN", "GETREIDE",
          "STRAW", "STROH",
          "FORAGE", "FUTTER",
          "ROOT_CROPS", "HACKFRUECHTE",
          "SPECIAL_CROP", "SONDERKULTUR",
          "PURCHASED_FEED", "FUTTERZUKAUF",
          "SILAGE_MAIZE", "SILOMAIS",
          "OLD_HARVEST_STOCKS", "VORRAETE_ALTE_ERNTE",
          "CLEARANCE_WORK", "AUFRAEUMARBEITEN");

  private static final Map<String, String> HARVEST_UNITS =
      Map.of(
          "QUINTAL", "DT",
          "KILOGRAM", "KG",
          "TONNE", "T",
          "LITRE", "L",
          "PIECE", "STUECK");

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

  /** Kinds of a machine in the file. */
  private static final Map<String, String> MACHINE_TYPES =
      Map.of(
          "SOIL_AND_CROP_CARE", "BODENBEARBEITUNG_SAAT_PFLEGE",
          "HARVESTER", "ERNTEMASCHINE",
          "COMBINE_HARVESTER", "MAEHDRESCHER",
          "LOADING_AND_TRANSPORT", "LADE_TRANSPORTGERAET",
          "INDOOR_AND_INSTALLATIONS", "INNENWIRTSCHAFT_ANLAGEN",
          "WORKSHOP", "WERKSTATT",
          "OTHER", "SONSTIGES");

  /** Units of a measure in the file. */
  private static final Map<String, String> UNITS =
      Map.of(
          "TONNE", "T",
          "QUINTAL", "DT",
          "KILOGRAM", "KG",
          "CUBIC_METRE", "M3",
          "LITRE", "L",
          "SQUARE_METRE", "M2",
          "METRE", "M",
          "KILOWATT", "KW");

  /** Not instantiated. */
  private ExportPositions() {}

  /**
   * The positions of a mandate for the file. Values that are not in the field table, such as the
   * internal note and the photo, are left out. The group of a position appears as its name.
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
        String raw =
            GROUP_SOURCE.equals(field.source())
                ? values.get("groups." + entry.getValue() + ".name")
                : entry.getValue();
        if (raw != null) {
          put(tree, field.name(), converted(field.kind(), raw));
        }
        if (GROUP_SOURCE.equals(field.source())) {
          String buildingId = values.get("groups." + entry.getValue() + ".buildingId");
          String building =
              buildingId == null ? null : ExportGroups.buildingName(values, buildingId);
          if (building != null) {
            put(tree, "gebaeude", building);
          }
        }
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
    ArrayNode required = position.putArray("required");
    Map<String, ObjectNode> groups = new LinkedHashMap<>();
    for (Field field : FIELDS) {
      if (field.fullOnly() && kind != ExportKind.FULL) {
        continue;
      }
      int point = field.name().indexOf('.');
      if (point < 0) {
        value(properties, field.name(), field);
        if (field.required()) {
          required.add(field.name());
        }
        continue;
      }
      String name = field.name().substring(0, point);
      ObjectNode group = groups.computeIfAbsent(name, g -> object(mapper, groupDescription(g)));
      value((ObjectNode) group.get("properties"), field.name().substring(point + 1), field);
      if (field.required()) {
        ArrayNode groupRequired =
            group.has("required") ? (ArrayNode) group.get("required") : group.putArray("required");
        groupRequired.add(field.name().substring(point + 1));
      }
    }
    groups.forEach(properties::set);
    return position;
  }

  /**
   * The meaning of a group.
   *
   * @param name the name of the group
   * @return the description
   */
  private static String groupDescription(String name) {
    String description = GROUPS.get(name);
    if (description == null) {
      throw new IllegalStateException("group without description");
    }
    return description;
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
      case TEXT, DATE, MEASURE, HARVEST_DECIMAL -> raw;
      case AMOUNT -> new BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
      case INTEGER -> Integer.valueOf(raw);
      case POSITION_KIND -> constant(KINDS, raw);
      case SUM -> ExportFormat.sumName(raw);
      case VEHICLE_TYPE -> constant(VEHICLE_TYPES, raw);
      case MACHINE_TYPE -> constant(MACHINE_TYPES, raw);
      case UNIT -> constant(UNITS, raw);
      case CROP_TYPE -> constant(CROP_TYPES, raw);
      case HARVEST_UNIT -> constant(HARVEST_UNITS, raw);
      case BOOLEAN -> Boolean.valueOf(raw);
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
    value.put(
        "type",
        switch (field.kind()) {
          case INTEGER -> "integer";
          case BOOLEAN -> "boolean";
          default -> "string";
        });
    List<String> constants =
        switch (field.kind()) {
          case POSITION_KIND -> KINDS.values().stream().sorted().toList();
          case VEHICLE_TYPE -> VEHICLE_TYPES.values().stream().sorted().toList();
          case MACHINE_TYPE -> MACHINE_TYPES.values().stream().sorted().toList();
          case UNIT -> UNITS.values().stream().sorted().toList();
          case CROP_TYPE -> CROP_TYPES.values().stream().sorted().toList();
          case HARVEST_UNIT -> HARVEST_UNITS.values().stream().sorted().toList();
          case SUM -> ExportFormat.sumNames();
          case TEXT, AMOUNT, INTEGER, DATE, MEASURE, HARVEST_DECIMAL, BOOLEAN -> List.of();
        };
    if (!constants.isEmpty()) {
      ArrayNode values = value.putArray("enum");
      constants.forEach(values::add);
    }
    switch (field.kind()) {
      case AMOUNT -> value.put("pattern", ExportFormat.AMOUNT_PATTERN);
      case MEASURE -> value.put("pattern", MEASURE_PATTERN);
      case HARVEST_DECIMAL -> value.put("pattern", HARVEST_DECIMAL_PATTERN);
      case DATE -> value.put("pattern", ExportFormat.DATE_PATTERN);
      case INTEGER -> value.put("minimum", 0);
      default -> {
        // text and constants: no further restriction
      }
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
