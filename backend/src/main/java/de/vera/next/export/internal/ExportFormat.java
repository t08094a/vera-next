package de.vera.next.export.internal;

import de.vera.next.mandate.ExportKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The format of {@code export.json} (005 contracts/export-format.md; FR-009, FR-010): the field
 * table, the conversion of the internal field paths and the JSON Schema generated from the same
 * table, so file and schema cannot drift apart (SC-004).
 */
final class ExportFormat {

  /** Value of {@code format}. */
  static final String FORMAT = "vera-export";

  /** Value of {@code version}. */
  static final int VERSION = 2;

  /** Pattern of an amount: digits, point, two decimals, no rounding (FR-010). */
  static final String AMOUNT_PATTERN = "^[0-9]+\\.[0-9]{2}$";

  /** Smallest mandate number (001). */
  private static final int FIRST_NUMBER = 10_000;

  /** Largest mandate number (001). */
  private static final int LAST_NUMBER = 99_999;

  /** Pattern of a date. */
  static final String DATE_PATTERN = "^[0-9]{4}-[0-9]{2}-[0-9]{2}$";

  /** Pattern of a time: ISO 8601 in UTC. */
  static final String INSTANT_PATTERN = "^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9:.]+Z$";

  /** Kinds of a value. */
  enum Type {
    /** Text, unchanged. */
    TEXT,
    /** {@code true} or {@code false}. */
    BOOLEAN,
    /** {@code YYYY-MM-DD}. */
    DATE,
    /** Amount as text with two decimals. */
    AMOUNT,
    /** Kind of termination, converted to the German constant. */
    TERMINATION,
    /** Reason of a change of the policyholder, converted to the German constant (042). */
    CHANGE_REASON,
    /** Reason of a transfer to another trusted person. */
    TRANSFER_REASON
  }

  /**
   * A field of a mandate taken from the values of the mandate module.
   *
   * @param name the name in {@code export.json}, groups separated by a point
   * @param source the field path in {@code ExportedMandate.values()}
   * @param type the kind of value
   * @param required whether it is required within its group (or the mandate)
   * @param fullOnly whether it is only part of the full export
   * @param description the meaning, written to {@code schema.json}
   */
  record Field(
      String name,
      String source,
      Type type,
      boolean required,
      boolean fullOnly,
      String description) {}

  /** Prefix of the insured sums in the file. */
  private static final String SUMS = "versicherungssummen.";

  /** Prefix of the change of the policyholder in the history (042). */
  private static final String POLICYHOLDER_CHANGE = "versicherungsnehmerwechsel.";

  /** Groups that are left out entirely when none of their fields is present. */
  private static final Set<String> OPTIONAL_GROUPS = Set.of("bankverbindung", "beendigung");

  /** Fields in the order of the file. */
  static final List<Field> FIELDS =
      List.of(
          new Field(
              "versicherungsnehmer.firma",
              "policyholder.company",
              Type.TEXT,
              false,
              false,
              "Firma; fehlt bei einer Person"),
          new Field(
              "versicherungsnehmer.vorname",
              "policyholder.firstName",
              Type.TEXT,
              false,
              false,
              "Vorname, nur zusammen mit einem Nachnamen"),
          new Field(
              "versicherungsnehmer.nachname",
              "policyholder.lastName",
              Type.TEXT,
              false,
              false,
              "Nachname; fehlt nur, wenn eine Firma angegeben ist"),
          full("versicherungsnehmer.telefon", "policyholder.contact.phone", Type.TEXT, "Telefon"),
          full("versicherungsnehmer.mobil", "policyholder.contact.mobile", Type.TEXT, "Mobil"),
          full("versicherungsnehmer.email", "policyholder.contact.email", Type.TEXT, "E-Mail"),
          field("anschrift.strasse", "address.street", "Straße"),
          field("anschrift.hausnummer", "address.houseNumber", "Hausnummer"),
          field("anschrift.postleitzahl", "address.postalCode", "Postleitzahl"),
          field("anschrift.ort", "address.city", "Ort"),
          new Field("gueltigAb", "validFrom", Type.DATE, true, false, "Mandat gültig ab"),
          new Field("lastschrift", "directDebit", Type.BOOLEAN, true, false, "Lastschrift"),
          new Field(
              "gewerblich",
              "commercialOperation",
              Type.BOOLEAN,
              false,
              false,
              "Versicherungsbetrieb ist gewerblich (seit 019); fehlt = nein"),
          field(
              "bankverbindung.kontoinhaber",
              "bankAccount.accountHolder",
              "Kontoinhaber, nur bei Lastschrift"),
          field("bankverbindung.iban", "bankAccount.iban", "IBAN, nur bei Lastschrift"),
          sum("erntewert", "harvestValue", "Erntewert"),
          sum("totesInventar", "deadStock", "Totes Inventar"),
          sum(
              "totesInventarGewerbebetrieb",
              "deadStockCommercial",
              "Totes Inventar Gewerbebetrieb"),
          sum("totesInventarEinzelstuecke", "deadStockSingleItems", "Totes Inventar Einzelstücke"),
          sum("lebendesInventar", "livestock", "Lebendes Inventar"),
          sum("hausrat", "householdContents", "Häusliches Inventar"),
          sum("vorsorgeversicherung", "precautionaryCover", "Vorsorgeversicherung"),
          sum("feuerwehrkosten", "fireBrigadeCosts", "Feuerwehrkosten"),
          sum(
              "aufraeumungsUndRettungskosten",
              "clearanceAndSalvageCosts",
              "Aufräumungs- und Rettungskosten"),
          sum("gesamt", "total", "Gesamte Versicherungssumme"),
          new Field(
              "beendigung.art",
              "termination.kind",
              Type.TERMINATION,
              true,
              false,
              "KUENDIGUNG, KUENDIGUNG_ERWERBER_SOFORT, KUENDIGUNG_ERWERBER_JAHRESENDE oder"
                  + " AUSSCHLUSS"),
          new Field(
              "beendigung.eingangAm",
              "termination.receivedOn",
              Type.DATE,
              false,
              false,
              "Eingang der Kündigung"),
          new Field(
              "beendigung.endetAm",
              "termination.endsOn",
              Type.DATE,
              true,
              false,
              "Vertragsende bzw. Tag des Ausschlusses"),
          full("mitgliedSeit", "memberSince", Type.DATE, "Mitglied seit"),
          full("bemerkungOeffentlich", "publicNote", Type.TEXT, "Öffentliche Bemerkung"),
          full("bemerkungIntern", "internalNote", Type.TEXT, "Interne Bemerkung"),
          full("optierend", "vatDeductible", Type.BOOLEAN, "Optierend (Umsatzsteuer)"),
          full(
              "unterlagenAusgehaendigtAm",
              "documentsHandedOverOn",
              Type.DATE,
              "Unterlagen ausgehändigt am"),
          full(
              "summenUeberprueftAm",
              "sumsReviewedOn",
              Type.DATE,
              "Versicherungssummen zuletzt ohne Änderung überprüft am"));

  /**
   * Fields of the change log that are no column of a mandate but belong to the history (field paths
   * of the mandate module, research R6).
   */
  private static final List<Field> HISTORY_ONLY =
      List.of(
          new Field(
              "versicherungssummen.gesamt",
              "totalSumNew",
              Type.AMOUNT,
              false,
              false,
              "Gesamte Versicherungssumme"),
          new Field(
              "versicherungssummen.gesamtVorher",
              "totalSumPrevious",
              Type.AMOUNT,
              false,
              false,
              "Gesamte Versicherungssumme vor der letzten Änderung"),
          new Field("mandatsnummer", "mandateNumber", Type.TEXT, false, false, "Mandatsnummer"),
          new Field("status", "status", Type.TEXT, false, false, "Status"),
          new Field("beendigung", "termination", Type.TEXT, false, false, "Beendigung"),
          new Field(
              "beendigung.eingangAm",
              "receivedOn",
              Type.DATE,
              false,
              false,
              "Eingang der Kündigung"),
          // Feature 030 (FR-032): the receipt of a revocation; letters are never exported.
          new Field(
              "beendigung.ruecknahmeEingegangenAm",
              "termination.revokedOn",
              Type.DATE,
              false,
              false,
              "Eingang der Rücknahme der Kündigung"),
          // Feature 045 (FR-019): the number of a version that no longer counts, or counts again.
          new Field(
              "version.aufgehoben",
              "versionLifted",
              Type.TEXT,
              false,
              false,
              "Nummer der aufgehobenen Version; als alter Wert, wenn sie wieder gilt"),
          // Feature 039 (FR-013): like the date itself only in the full export.
          new Field(
              "unterlagenAusgehaendigtBegruendung",
              "documentsHandoverReason",
              Type.TEXT,
              false,
              true,
              "Begründung der Berichtigung des Datums der Aushändigung"),
          // Feature 040 (FR-015): the note of a review, like its day only in the full export.
          new Field(
              "summenUeberprueftVermerk",
              "sumsReviewNote",
              Type.TEXT,
              false,
              true,
              "Vermerk zur Überprüfung der Versicherungssummen ohne Änderung"),
          // Feature 049 (FR-018): who was responsible is no part of the file, only why it changed.
          new Field(
              "uebergabe.grund",
              "transferReason",
              Type.TRANSFER_REASON,
              false,
              true,
              "Grund der Übergabe an eine andere Vertrauensperson: WUNSCH_DES_MITGLIEDS,"
                  + " UMZUG_DES_MITGLIEDS, NACHFOLGE, AUSFALL oder ANDERER_GRUND"),
          // Feature 042 (FR-019): the last change of the policyholder; the handover to the new one
          // is only part of the full export, like the first handover.
          new Field(
              POLICYHOLDER_CHANGE + "grund",
              "policyholderChange.reason",
              Type.CHANGE_REASON,
              false,
              false,
              "Grund des Wechsels des Versicherungsnehmers: HOFUEBERGABE oder ERBFALL"),
          new Field(
              POLICYHOLDER_CHANGE + "uebergangAm",
              "policyholderChange.effectiveOn",
              Type.DATE,
              false,
              false,
              "Tag des Übergangs bzw. Todestag"),
          new Field(
              POLICYHOLDER_CHANGE + "kenntnisAm",
              "policyholderChange.knownOn",
              Type.DATE,
              false,
              false,
              "Tag, an dem der Erwerber von der Versicherung erfuhr"),
          new Field(
              POLICYHOLDER_CHANGE + "lastschriftBisheriger",
              "policyholderChange.previousDirectDebit",
              Type.BOOLEAN,
              false,
              false,
              "Lastschrift des bisherigen Versicherungsnehmers"),
          new Field(
              POLICYHOLDER_CHANGE + "unterlagenAusgehaendigtAm",
              "policyholderChange.documentsHandedOverOn",
              Type.DATE,
              false,
              true,
              "Unterlagen an den neuen Versicherungsnehmer ausgehändigt am"));

  /** Actions of the change log to the constant of the file. */
  private static final Map<String, String> ACTIONS =
      Map.ofEntries(
          Map.entry("CREATED", "ANGELEGT"),
          Map.entry("UPDATED", "GEAENDERT"),
          Map.entry("TERMINATED", "GEKUENDIGT"),
          Map.entry("TERMINATION_REVOKED", "KUENDIGUNG_ZURUECKGENOMMEN"),
          // Feature 030: corrections of a termination or a revocation recorded by mistake.
          Map.entry("TERMINATION_RECORDED_IN_ERROR", "KUENDIGUNG_IRRTUEMLICH_ERFASST"),
          Map.entry("REVOCATION_RECORDED_IN_ERROR", "RUECKNAHME_IRRTUEMLICH_ERFASST"),
          Map.entry("HANDOVER_CORRECTED", "AUSHAENDIGUNG_BERICHTIGT"),
          Map.entry("SUMS_REVIEWED", "SUMMEN_UEBERPRUEFT"),
          // Feature 042: change of the policyholder.
          Map.entry("POLICYHOLDER_CHANGED", "VERSICHERUNGSNEHMER_GEWECHSELT"),
          Map.entry("POLICYHOLDER_CHANGE_WITHDRAWN", "WECHSEL_ZURUECKGENOMMEN"),
          Map.entry("ARCHIVED", "ARCHIVIERT"),
          Map.entry("DELETED", "GELOESCHT"),
          Map.entry("OBJECTED", "WIDERSPROCHEN"),
          // Feature 020: steps of the versioning of the insurance certificate.
          Map.entry("VERSION_OPENED", "VERSION_GEOEFFNET"),
          Map.entry("VERSION_CLOSED", "VERSION_ABGESCHLOSSEN"),
          Map.entry("VERSION_DISCARDED", "VERSION_VERWORFEN"),
          Map.entry("VERSION_ITEM_RESET", "ZURUECKGESETZT"),
          // Feature 045: a terminated mandate set to 0,00 €.
          Map.entry("MANDATE_ZEROED", "AUF_NULL_GESETZT"),
          // Feature 049: another trusted person became responsible.
          Map.entry("TRANSFERRED", "UEBERGEBEN"),
          // Feature 024: a mandate created from a file of the old system.
          Map.entry("IMPORTED", "UEBERNOMMEN"));

  /** Kind of a version to the constant of the file (020 FR-009). */
  private static final Map<String, String> VERSION_KINDS =
      Map.of(
          "NEW", "NEUAUFNAHME",
          "INCREASE", "ERHOEHUNG",
          "DECREASE", "REDUZIERUNG",
          "DATA_CHANGE", "DATENAENDERUNG");

  /** Why a version was lifted to the constant of the file (045 FR-019). */
  private static final Map<String, String> LIFTED_REASONS =
      Map.of("REVOKED", "RUECKNAHME", "RECORDED_IN_ERROR", "IRRTUEMLICH_ERFASST");

  /** Element of a summary to the constant of the file (020 FR-011). */
  private static final Map<String, String> VERSION_ELEMENTS =
      Map.of("POSITION", "POSITION", "GROUP", "GRUPPE", "BUILDING", "GEBAEUDE", "VALUE", "ANGABE");

  /** Change of a summary to the constant of the file (020 FR-011). */
  private static final Map<String, String> VERSION_CHANGES =
      Map.of(
          "ADDED", "HINZUGEKOMMEN",
          "CHANGED", "GEAENDERT",
          "RENAMED", "UMBENANNT",
          "REMOVED", "ENTFERNT");

  /** Status of the mandate module to the constant of the file. */
  private static final Map<String, String> STATUS =
      Map.of("ACTIVE", "AKTIV", "TERMINATED", "GEKUENDIGT", "ARCHIVED", "ARCHIVIERT");

  /** Kind of termination to the constant of the file. */
  private static final Map<String, String> TERMINATION =
      Map.of(
          "ORDINARY", "KUENDIGUNG",
          "ACQUIRER_IMMEDIATE", "KUENDIGUNG_ERWERBER_SOFORT",
          "ACQUIRER_YEAR_END", "KUENDIGUNG_ERWERBER_JAHRESENDE",
          // Only in the change log; it had no legal basis and counts as ordinary (042 FR-012).
          "DEATH", "KUENDIGUNG",
          "NON_PAYMENT", "AUSSCHLUSS");

  /** Not instantiable. */
  private ExportFormat() {}

  /**
   * The fields of a kind of export.
   *
   * @param kind the kind
   * @return the fields in the order of the file
   */
  static List<Field> fields(ExportKind kind) {
    return FIELDS.stream().filter(f -> kind == ExportKind.FULL || !f.fullOnly()).toList();
  }

  /**
   * The field of the history for a field path of the change log.
   *
   * @param source the field path in the mandate module
   * @param kind the kind of export
   * @return the field, or {@code null} for a field that is not part of the kind
   */
  static @Nullable Field historyField(String source, ExportKind kind) {
    return historyFields(kind)
        .filter(field -> field.source().equals(source))
        .findFirst()
        .orElse(null);
  }

  /**
   * The fields that can appear in the history of a kind: those of the mandate, then those of the
   * history only.
   *
   * @param kind the kind
   * @return the fields
   */
  private static Stream<Field> historyFields(ExportKind kind) {
    return Stream.concat(
        fields(kind).stream(),
        HISTORY_ONLY.stream().filter(f -> kind == ExportKind.FULL || !f.fullOnly()));
  }

  /**
   * The names of the fields that can appear in the history of a kind.
   *
   * @param kind the kind
   * @return the names without repetition
   */
  static List<String> historyNames(ExportKind kind) {
    return historyFields(kind).map(Field::name).distinct().toList();
  }

  /**
   * Converts the kind of a version (020 FR-009).
   *
   * @param kind {@code NEW}, {@code INCREASE}, {@code DECREASE} or {@code DATA_CHANGE}
   * @return the constant of the file
   */
  static String versionKind(String kind) {
    return VERSION_KINDS.getOrDefault(kind, kind);
  }

  /**
   * Converts why a version was lifted (045 FR-019).
   *
   * @param reason {@code REVOKED} or {@code RECORDED_IN_ERROR}
   * @return the constant of the file
   */
  static String liftedReason(String reason) {
    return LIFTED_REASONS.getOrDefault(reason, reason);
  }

  /**
   * Converts the element of a summary entry (020 FR-011).
   *
   * @param element {@code POSITION}, {@code GROUP}, {@code BUILDING} or {@code VALUE}
   * @return the constant of the file
   */
  static String versionElement(String element) {
    return VERSION_ELEMENTS.getOrDefault(element, element);
  }

  /**
   * Converts the change of a summary entry (020 FR-011).
   *
   * @param change {@code ADDED}, {@code CHANGED}, {@code RENAMED} or {@code REMOVED}
   * @return the constant of the file
   */
  static String versionChange(String change) {
    return VERSION_CHANGES.getOrDefault(change, change);
  }

  /**
   * Converts an action of the change log.
   *
   * @param action the action, e.g. {@code UPDATED}
   * @return the constant of the file, e.g. {@code GEAENDERT}
   */
  static String action(String action) {
    return ACTIONS.getOrDefault(action, action);
  }

  /**
   * Converts the status of the mandate module.
   *
   * @param status {@code ACTIVE}, {@code TERMINATED} or {@code ARCHIVED}
   * @return the constant of the file
   */
  static String status(String status) {
    String converted = STATUS.get(status);
    if (converted == null) {
      throw new IllegalArgumentException("unknown status");
    }
    return converted;
  }

  /**
   * Converts a kind of termination.
   *
   * @param kind {@code ORDINARY}, {@code ACQUIRER_IMMEDIATE}, {@code ACQUIRER_YEAR_END} or {@code
   *     NON_PAYMENT}
   * @return the constant of the file
   */
  static String termination(String kind) {
    String converted = TERMINATION.get(kind);
    if (converted == null) {
      throw new IllegalArgumentException("unknown termination");
    }
    return converted;
  }

  /**
   * Converts the reason of a change of the policyholder (042 FR-019).
   *
   * @param reason {@code FARM_TRANSFER} or {@code INHERITANCE}
   * @return the constant of the file
   */
  static String changeReason(String reason) {
    return switch (reason) {
      case "FARM_TRANSFER" -> "HOFUEBERGABE";
      case "INHERITANCE" -> "ERBFALL";
      default -> throw new IllegalArgumentException("unknown reason");
    };
  }

  /**
   * The constant of a reason of a transfer (049 FR-003).
   *
   * @param reason the reason in the change log
   * @return the constant of the file
   */
  static String transferReason(String reason) {
    return switch (reason) {
      case "MEMBER_REQUEST" -> "WUNSCH_DES_MITGLIEDS";
      case "MEMBER_MOVED" -> "UMZUG_DES_MITGLIEDS";
      case "SUCCESSION" -> "NACHFOLGE";
      case "ABSENCE" -> "AUSFALL";
      case "OTHER" -> "ANDERER_GRUND";
      default -> throw new IllegalArgumentException("unknown reason");
    };
  }

  /**
   * The name of an insured sum in the file.
   *
   * @param source the name within {@code insuredSums}, for example {@code harvestValue}
   * @return the name within {@code versicherungssummen}, for example {@code erntewert}
   */
  static String sumName(String source) {
    for (Field field : FIELDS) {
      if (field.source().equals("insuredSums." + source)) {
        return field.name().substring(SUMS.length());
      }
    }
    throw new IllegalArgumentException("unknown insured sum");
  }

  /**
   * The names of the nine insured sums in the file, without the total.
   *
   * @return the names in the order of the file
   */
  static List<String> sumNames() {
    return FIELDS.stream()
        .filter(f -> f.name().startsWith(SUMS) && !f.source().equals("insuredSums.total"))
        .map(f -> f.name().substring(SUMS.length()))
        .toList();
  }

  /**
   * Names the kind of export in the file.
   *
   * @param kind the kind
   * @return {@code FINANZBEHOERDE} or {@code VOLLEXPORT}
   */
  static String kindName(ExportKind kind) {
    return kind == ExportKind.FULL ? "VOLLEXPORT" : "FINANZBEHOERDE";
  }

  /**
   * Generates {@code schema.json} for a kind of export (JSON Schema Draft 2020-12).
   *
   * @param mapper the JSON mapper
   * @param kind the kind
   * @return the schema
   */
  static ObjectNode schema(JsonMapper mapper, ExportKind kind) {
    ObjectNode schema = mapper.createObjectNode();
    schema.put("$schema", "https://json-schema.org/draft/2020-12/schema");
    schema.put("title", "VERA Export (" + kindName(kind) + ")");
    schema.put(
        "description",
        "Export der Mandatsdaten aus VERA, Version "
            + VERSION
            + "; Aufbau nach LIESMICH.txt. Beträge als Text mit zwei Nachkommastellen, Daten als"
            + " JJJJ-MM-TT, Zeitpunkte nach ISO 8601 in UTC.");
    schema.put("type", "object");
    schema.put("additionalProperties", false);
    ObjectNode properties = schema.putObject("properties");
    properties.putObject("format").put("const", FORMAT).put("description", "Kennung des Formats");
    properties.putObject("version").put("const", VERSION).put("description", "Version des Formats");
    properties
        .putObject("art")
        .put("const", kindName(kind))
        .put("description", "FINANZBEHOERDE (§ 147 Abs. 6 AO) oder VOLLEXPORT (Systemwechsel)");
    pattern(properties, "erzeugtAm", INSTANT_PATTERN, "Zeitpunkt der Erzeugung (UTC)");
    properties.set("umfang", scope(mapper));
    properties.set("kontrollsummen", checksums(mapper));
    array(properties, "mandate", "#/$defs/mandat", "Mandate nach Mandatsnummer");
    array(properties, "verlauf", "#/$defs/verlaufseintrag", "Verlauf nach Mandatsnummer und Zeit");
    required(schema, "format", "version", "art", "erzeugtAm", "umfang", "kontrollsummen");
    ((ArrayNode) schema.get("required")).add("mandate").add("verlauf");
    ObjectNode defs = schema.putObject("$defs");
    defs.set("mandat", mandate(mapper, kind));
    defs.set("verlaufseintrag", history(mapper, kind));
    defs.set("position", ExportPositions.schema(mapper, kind));
    defs.set("gruppe", ExportGroups.schema(mapper, kind));
    defs.set("gebaeude", ExportGroups.buildingSchema(mapper));
    defs.set("version", version(mapper));
    return schema;
  }

  /**
   * Schema of the scope.
   *
   * @param mapper the JSON mapper
   * @return the schema
   */
  private static ObjectNode scope(JsonMapper mapper) {
    ObjectNode scope = object(mapper, "Gewählter Umfang des Exports");
    ObjectNode properties = (ObjectNode) scope.get("properties");
    ObjectNode type = properties.putObject("typ");
    type.put("type", "string").put("description", "ALLE, VERTRAUENSPERSON oder ZEITRAUM");
    type.putArray("enum").add("ALLE").add("VERTRAUENSPERSON").add("ZEITRAUM");
    properties
        .putObject("vertrauensperson")
        .put("type", "string")
        .put("description", "Benutzerkennung der Vertrauensperson, nur bei VERTRAUENSPERSON");
    pattern(properties, "von", DATE_PATTERN, "Erster Tag des Zeitraums, nur bei ZEITRAUM");
    pattern(properties, "bis", DATE_PATTERN, "Letzter Tag des Zeitraums, nur bei ZEITRAUM");
    required(scope, "typ");
    return scope;
  }

  /**
   * Schema of the checksums (FR-008).
   *
   * @param mapper the JSON mapper
   * @return the schema
   */
  private static ObjectNode checksums(JsonMapper mapper) {
    ObjectNode sums = object(mapper, "Kontrollsummen zur Prüfung der Vollständigkeit");
    ObjectNode properties = (ObjectNode) sums.get("properties");
    integer(properties, "mandate", "Zahl der Einträge in mandate");
    integer(properties, "verlauf", "Zahl der Einträge in verlauf");
    pattern(
        properties,
        "summeVersicherungssummen",
        AMOUNT_PATTERN,
        "Summe von versicherungssummen.gesamt über alle Mandate");
    required(sums, "mandate", "verlauf", "summeVersicherungssummen");
    return sums;
  }

  /**
   * Schema of a mandate, built from {@link #FIELDS}.
   *
   * @param mapper the JSON mapper
   * @param kind the kind of export
   * @return the schema
   */
  private static ObjectNode mandate(JsonMapper mapper, ExportKind kind) {
    ObjectNode mandate = object(mapper, "Ein Mandat (Versicherungsschein)");
    ObjectNode properties = (ObjectNode) mandate.get("properties");
    ObjectNode number = properties.putObject("mandatsnummer");
    number.put("type", "integer").put("minimum", FIRST_NUMBER).put("maximum", LAST_NUMBER);
    number.put("description", "Mandatsnummer (Versicherungsscheinnummer)");
    ObjectNode status = properties.putObject("status");
    status.put("type", "string");
    status.put("description", "AKTIV, GEKUENDIGT (aktiv mit Beendigung) oder ARCHIVIERT");
    status.putArray("enum").add("AKTIV").add("GEKUENDIGT").add("ARCHIVIERT");
    bool(properties, "eingeschraenkt", "Verarbeitung nach Ablauf der Frist eingeschränkt");
    bool(
        properties,
        "nichtPflichtigeAngabenGeloescht",
        "Nicht aufbewahrungspflichtige Angaben nach Ablauf der Frist gelöscht");
    List<String> required = new ArrayList<>(List.of("mandatsnummer", "status", "eingeschraenkt"));
    required.add("nichtPflichtigeAngabenGeloescht");
    if (kind == ExportKind.FULL) {
      properties
          .putObject("zustaendig")
          .put("type", "string")
          .put("description", "Benutzerkennung der zuständigen Vertrauensperson");
    }
    Map<String, ObjectNode> groups = new LinkedHashMap<>();
    for (Field field : fields(kind)) {
      int point = field.name().indexOf('.');
      ObjectNode target = properties;
      String name = field.name();
      if (point > 0) {
        String group = name.substring(0, point);
        name = name.substring(point + 1);
        ObjectNode groupSchema = groups.computeIfAbsent(group, g -> object(mapper, "Angaben " + g));
        target = (ObjectNode) groupSchema.get("properties");
        if (field.required()) {
          required(groupSchema, name);
        }
        if (!properties.has(group)) {
          properties.set(group, groupSchema);
          if (!OPTIONAL_GROUPS.contains(group)) {
            required.add(group);
          }
        }
      } else if (field.required()) {
        required.add(name);
      }
      value(target, name, field);
    }
    array(properties, "positionen", "#/$defs/position", "Positionen (010), ohne Fotos");
    array(
        properties,
        "gruppen",
        "#/$defs/gruppe",
        "Räume, Ställe und Gruppen der Positionen (015), auch ohne Positionen");
    array(
        properties,
        "gebaeude",
        "#/$defs/gebaeude",
        "Gebäude im häuslichen Inventar in ihrer Reihenfolge (016)");
    array(
        properties,
        "versionen",
        "#/$defs/version",
        "Abgeschlossene Versionen des Versicherungsscheins, älteste zuerst (020); die Angaben des"
            + " Mandats sind die der am Tag des Exports geltenden Version");
    if (kind == ExportKind.FULL) {
      bool(
          properties,
          "entwurf",
          "Nur Vollexport: Version 1 wurde nie abgeschlossen, die Angaben sind ein Entwurf (020)");
    }
    required(mandate, required.toArray(String[]::new));
    return mandate;
  }

  /**
   * Schema of a closed version of the insurance certificate (020 FR-015).
   *
   * @param mapper the JSON mapper
   * @return the schema
   */
  private static ObjectNode version(JsonMapper mapper) {
    ObjectNode version =
        object(mapper, "Eine abgeschlossene Version des Versicherungsscheins (020)");
    ObjectNode properties = (ObjectNode) version.get("properties");
    integer(properties, "nummer", "Nummer der Version, ab 1 lückenlos je Mandat");
    pattern(properties, "gueltigAb", DATE_PATTERN, "Ab wann die Version gilt");
    pattern(properties, "abgeschlossenAm", INSTANT_PATTERN, "Zeitpunkt des Abschlusses (UTC)");
    ObjectNode kind = properties.putObject("art");
    kind.put("type", "string")
        .put("description", "Art der Version, aus der Gesamtsumme abgeleitet");
    kind.putArray("enum")
        .add("NEUAUFNAHME")
        .add("ERHOEHUNG")
        .add("REDUZIERUNG")
        .add("DATENAENDERUNG");
    pattern(properties, "gesamtsummeNeu", AMOUNT_PATTERN, "Gesamtsumme dieser Version");
    pattern(properties, "gesamtsummeAlt", AMOUNT_PATTERN, "Gesamtsumme der Vorversion");
    pattern(
        properties,
        "aufgehobenAm",
        INSTANT_PATTERN,
        "Zeitpunkt der Aufhebung (UTC); die Version zählt nicht mehr (045)");
    ObjectNode reason = properties.putObject("aufhebungsgrund");
    reason.put("type", "string").put("description", "Warum die Version nicht mehr zählt (045)");
    reason.putArray("enum").add("RUECKNAHME").add("IRRTUEMLICH_ERFASST");
    ObjectNode entry = object(mapper, "Ein Eintrag der Zusammenfassung");
    ObjectNode entryProperties = (ObjectNode) entry.get("properties");
    ObjectNode element = entryProperties.putObject("element");
    element.put("type", "string").put("description", "Art des Elements");
    element.putArray("enum").add("POSITION").add("GRUPPE").add("GEBAEUDE").add("ANGABE");
    entryProperties.putObject("id").put("type", "string").put("description", "ID des Elements");
    ObjectNode change = entryProperties.putObject("aenderung");
    change.put("type", "string").put("description", "Art der Änderung");
    change.putArray("enum").add("HINZUGEKOMMEN").add("GEAENDERT").add("UMBENANNT").add("ENTFERNT");
    entryProperties
        .putObject("bezeichnung")
        .put("type", "string")
        .put("description", "Titel oder Bezeichnung des Elements");
    entryProperties
        .putObject("feld")
        .put("type", "string")
        .put("description", "Geändertes Feld; beim Export für die Finanzbehörde nur pflichtige");
    entryProperties.putObject("alterWert").put("type", "string").put("description", "Alter Wert");
    entryProperties.putObject("neuerWert").put("type", "string").put("description", "Neuer Wert");
    required(entry, "element", "aenderung");
    ObjectNode summary = properties.putObject("zusammenfassung");
    summary.put("type", "array").put("description", "Netto-Änderungen gegen die Vorversion");
    summary.set("items", entry);
    required(
        version,
        "nummer",
        "gueltigAb",
        "abgeschlossenAm",
        "art",
        "gesamtsummeNeu",
        "gesamtsummeAlt",
        "zusammenfassung");
    return version;
  }

  /**
   * Schema of an entry of the history.
   *
   * @param mapper the JSON mapper
   * @param kind the kind of export
   * @return the schema
   */
  private static ObjectNode history(JsonMapper mapper, ExportKind kind) {
    ObjectNode entry = object(mapper, "Eine Änderung eines Feldes, aus dem Änderungsprotokoll");
    ObjectNode properties = (ObjectNode) entry.get("properties");
    integer(properties, "mandatsnummer", "Mandatsnummer");
    pattern(properties, "zeitpunkt", INSTANT_PATTERN, "Zeitpunkt der Änderung (UTC)");
    properties
        .putObject("vorgang")
        .put("type", "string")
        .put(
            "description",
            "ANGELEGT, GEAENDERT, GEKUENDIGT, KUENDIGUNG_ZURUECKGENOMMEN,"
                + " KUENDIGUNG_IRRTUEMLICH_ERFASST, RUECKNAHME_IRRTUEMLICH_ERFASST,"
                + " AUSHAENDIGUNG_BERICHTIGT, SUMMEN_UEBERPRUEFT, VERSICHERUNGSNEHMER_GEWECHSELT,"
                + " WECHSEL_ZURUECKGENOMMEN, AUF_NULL_GESETZT, UEBERGEBEN, ARCHIVIERT, GELOESCHT"
                + " oder WIDERSPROCHEN");
    ObjectNode name = properties.putObject("feld");
    name.put("type", "string").put("description", "Feldname wie in mandate (Punktschreibweise)");
    ArrayNode names = name.putArray("enum");
    historyNames(kind).forEach(names::add);
    properties.putObject("alterWert").put("type", "string").put("description", "Wert vorher");
    properties.putObject("neuerWert").put("type", "string").put("description", "Wert nachher");
    required(entry, "mandatsnummer", "zeitpunkt", "vorgang", "feld");
    return entry;
  }

  /**
   * Adds the schema of a value of the field table.
   *
   * @param properties the properties of the object
   * @param name the name within the object
   * @param field the field
   */
  private static void value(ObjectNode properties, String name, Field field) {
    ObjectNode value = properties.putObject(name);
    value.put("type", field.type() == Type.BOOLEAN ? "boolean" : "string");
    String pattern =
        switch (field.type()) {
          case DATE -> DATE_PATTERN;
          case AMOUNT -> AMOUNT_PATTERN;
          case TEXT, BOOLEAN, TERMINATION, CHANGE_REASON, TRANSFER_REASON -> null;
        };
    if (pattern != null) {
      value.put("pattern", pattern);
    }
    if (field.type() == Type.TERMINATION) {
      value
          .putArray("enum")
          .add("KUENDIGUNG")
          .add("KUENDIGUNG_ERWERBER_SOFORT")
          .add("KUENDIGUNG_ERWERBER_JAHRESENDE")
          .add("AUSSCHLUSS");
    }
    value.put("description", field.description());
  }

  /**
   * A required text field in the file.
   *
   * @param name the name in the file
   * @param source the field path in the mandate module
   * @param description the meaning
   * @return the field
   */
  private static Field field(String name, String source, String description) {
    boolean required = !name.startsWith("bankverbindung.");
    return new Field(name, source, Type.TEXT, required, false, description);
  }

  /**
   * An insured sum.
   *
   * @param name the name within {@code versicherungssummen}
   * @param source the name within {@code insuredSums}
   * @param description the meaning
   * @return the field
   */
  private static Field sum(String name, String source, String description) {
    return new Field(
        SUMS + name,
        "insuredSums." + source,
        Type.AMOUNT,
        true,
        false,
        "Versicherungssumme " + description);
  }

  /**
   * A field of the full export only.
   *
   * @param name the name in the file
   * @param source the field path in the mandate module
   * @param type the kind of value
   * @param description the meaning
   * @return the field
   */
  private static Field full(String name, String source, Type type, String description) {
    return new Field(name, source, type, false, true, description);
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

  /**
   * Adds a text property with a pattern.
   *
   * @param properties the properties
   * @param name the name
   * @param pattern the pattern
   * @param description the meaning
   */
  private static void pattern(
      ObjectNode properties, String name, String pattern, String description) {
    properties
        .putObject(name)
        .put("type", "string")
        .put("pattern", pattern)
        .put("description", description);
  }

  /**
   * Adds an integer property.
   *
   * @param properties the properties
   * @param name the name
   * @param description the meaning
   */
  private static void integer(ObjectNode properties, String name, String description) {
    properties
        .putObject(name)
        .put("type", "integer")
        .put("minimum", 0)
        .put("description", description);
  }

  /**
   * Adds a boolean property.
   *
   * @param properties the properties
   * @param name the name
   * @param description the meaning
   */
  private static void bool(ObjectNode properties, String name, String description) {
    properties.putObject(name).put("type", "boolean").put("description", description);
  }

  /**
   * Adds an array property.
   *
   * @param properties the properties
   * @param name the name
   * @param ref the schema of the items
   * @param description the meaning
   */
  private static void array(ObjectNode properties, String name, String ref, String description) {
    ObjectNode array = properties.putObject(name);
    array.put("type", "array").put("description", description);
    array.putObject("items").put("$ref", ref);
  }

  /**
   * Adds required names to a schema.
   *
   * @param schema the schema
   * @param names the names
   */
  private static void required(ObjectNode schema, String... names) {
    @Nullable ArrayNode required = (ArrayNode) schema.get("required");
    if (required == null) {
      required = schema.putArray("required");
    }
    for (String name : names) {
      required.add(name);
    }
  }
}
