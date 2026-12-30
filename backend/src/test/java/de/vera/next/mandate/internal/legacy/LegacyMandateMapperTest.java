package de.vera.next.mandate.internal.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.PositionTemplates;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.MachineType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.VehicleType;
import de.vera.next.mandate.internal.legacy.LegacyMandate.Message;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.organisation.MandateLimits;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/** Mapping a file of the old system to a mandate (024 FR-006 to FR-009, research R4). */
class LegacyMandateMapperTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-23T10:00:00Z"), ZoneOffset.UTC);

  private final LegacyMandateMapper mapper = mapper(5000);

  /**
   * A mapper with a limit of positions and without a catalog of templates.
   *
   * @param maxPositions the most positions of a mandate
   * @return the mapper
   */
  private static LegacyMandateMapper mapper(int maxPositions) {
    return mapper(maxPositions, new StaticListableBeanFactory());
  }

  /**
   * A mapper with a limit of positions.
   *
   * @param maxPositions the most positions of a mandate
   * @param beans holds the catalog of templates, if any
   * @return the mapper
   */
  private static LegacyMandateMapper mapper(int maxPositions, StaticListableBeanFactory beans) {
    return new LegacyMandateMapper(
        new MandateInputValidator(CLOCK),
        new PositionValidator(CLOCK),
        CLOCK,
        new MandateLimits() {
          @Override
          public int maxPositions() {
            return maxPositions;
          }

          @Override
          public int firstMandateNumber() {
            return 30000;
          }
        },
        beans.getBeanProvider(PositionTemplates.class));
  }

  /**
   * A catalog with templates adopted from the old system that counts how often it is asked.
   *
   * @param templates template IDs by article ID
   * @param asked the article IDs of every question
   */
  private record Catalog(Map<String, String> templates, List<Set<String>> asked)
      implements PositionTemplates {

    @Override
    public boolean exists(String templateId) {
      return templates.containsValue(templateId);
    }

    @Override
    public Map<String, String> idsByLegacyArticle(Set<String> articleIds) {
      asked.add(articleIds);
      Map<String, String> found = new HashMap<>(templates);
      found.keySet().retainAll(articleIds);
      return found;
    }

    @Override
    public Map<String, String> titles(Set<String> templateIds) {
      return Map.of();
    }

    @Override
    public Map<String, String> assigned(Set<String> positionIds) {
      return Map.of();
    }

    @Override
    public boolean proposed(String positionId) {
      return false;
    }
  }

  /** More positions than the check limits allow reject the file (024, Jochen 2026-12-23). */
  @Test
  @DisplayName("mehr Positionen als die Prüfgrenze erlaubt: TOO_MANY_POSITIONS")
  void tooManyPositions() {
    assertThat(mapper(14).map(plain("gueltig-1.vera"), null).errors()).isEmpty();
    assertThat(mapper(13).map(plain("gueltig-1.vera"), null).errors())
        .containsExactly(new Message("TOO_MANY_POSITIONS", "14"));
  }

  /**
   * Decrypts an artificial file.
   *
   * @param name the file name
   * @return the database
   */
  private static byte[] plain(String name) {
    return LegacyTestFiles.decryptor().decrypt(LegacyTestFiles.read(name));
  }

  /**
   * The position with a title.
   *
   * @param content the mandate
   * @param title the title
   * @return the position
   */
  private static Position position(MandateContent content, String title) {
    return content.positions().stream()
        .filter(p -> p.title().equals(title))
        .findFirst()
        .orElseThrow(() -> new AssertionError(title));
  }

  /**
   * An amount with two decimal places.
   *
   * @param value whole euros
   * @return the amount
   */
  private static BigDecimal euros(long value) {
    return BigDecimal.valueOf(value).setScale(2);
  }

  /** Master data, sums 5 to 7, the last print and the total of a typical farm. */
  @Test
  @DisplayName("Stammdaten, Summen, letzter Ausdruck")
  void masterData() {
    LegacyMandate mapped = mapper.map(plain("gueltig-1.vera"), null);

    assertThat(mapped.errors()).isEmpty();
    assertThat(mapped.mandateNumber()).isEqualTo(90001);
    assertThat(mapped.policyholderName()).isEqualTo("Max Hof Testmann");
    assertThat(mapped.content().policyholder().company()).isNull();
    assertThat(mapped.content().policyholder().firstName()).isEqualTo("Max");
    assertThat(mapped.content().policyholder().lastName()).isEqualTo("Hof Testmann");
    assertThat(mapped.notes()).extracting(Message::code).doesNotContain("FIRST_NAME_ONLY");
    assertThat(mapped.printValidFrom()).isEqualTo(LocalDate.of(2026, 7, 8));
    assertThat(mapped.lastPrintTotal()).isEqualByComparingTo("295400");
    MandateContent content = mapped.content();
    assertThat(content).isNotNull();
    assertThat(content.validFrom()).isEqualTo(LocalDate.of(2026, 7, 8));
    assertThat(content.address().street()).isEqualTo("Testweg");
    assertThat(content.address().houseNumber()).isEqualTo("7");
    assertThat(content.address().postalCode()).isEqualTo("91999");
    assertThat(content.policyholder().contact().email()).isEqualTo("max@example.org");
    assertThat(content.directDebit()).isTrue();
    assertThat(content.bankAccount().iban()).isEqualTo("DE12500105170648489890");
    assertThat(content.bankAccount().accountHolder()).isEqualTo("Max Hof Testmann");
    assertThat(content.memberSince()).isEqualTo(LocalDate.of(1998, 1, 1));
    assertThat(content.publicNote()).isEqualTo("Hofhund freundlich");
    assertThat(content.vatDeductible()).isNull();
    MandateContent.InsuredSums sums = content.insuredSums();
    assertThat(sums.harvestValue()).isEqualByComparingTo("145600");
    assertThat(sums.deadStock()).isEqualByComparingTo("57000");
    assertThat(sums.deadStockSingleItems()).isEqualByComparingTo("60000");
    assertThat(sums.livestock()).isEqualByComparingTo("900");
    assertThat(sums.householdContents()).isEqualByComparingTo("1900");
    assertThat(sums.precautionaryCover()).isEqualByComparingTo("15000");
    assertThat(sums.fireBrigadeCosts()).isEqualByComparingTo("5000");
    assertThat(sums.clearanceAndSalvageCosts()).isEqualByComparingTo("10000");
    assertThat(sums.total()).isEqualByComparingTo("295400");
    assertThat(mapped.notes()).extracting(Message::code).doesNotContain("TOTAL_DIFFERS");
    assertThat(mapped.legacyPositions()).isEqualTo(14);
  }

  /** Positions remember the template of their article; the catalog is asked once (037 FR-017). */
  @Test
  @DisplayName("037: Positionen erhalten die Vorlage ihrer Artikelnummer, übrige bleiben ohne")
  void positionsNameTheirTemplate() {
    Catalog catalog =
        new Catalog(
            Map.of("2121002100010", "plough", "2121302130010", "places", "2121102110010", "other"),
            new ArrayList<>());
    StaticListableBeanFactory beans = new StaticListableBeanFactory(Map.of("catalog", catalog));

    LegacyMandate mapped = mapper(5000, beans).map(plain("gueltig-1.vera"), null);
    LegacyMandate without = mapper.map(plain("gueltig-1.vera"), null);

    MandateContent content = mapped.content();
    assertThat(position(content, "Anbaupflug").templateId()).isEqualTo("plough");
    assertThat(position(content, "Steinsammler").templateId()).isNull();
    assertThat(content.positions())
        .extracting(Position::templateId)
        .filteredOn(Objects::nonNull)
        .containsExactlyInAnyOrder("plough", "places", "places");
    assertThat(catalog.asked()).hasSize(1);
    // Without a template nothing changes: same positions, same notes, no error.
    assertThat(mapped.errors()).isEmpty();
    assertThat(mapped.notes()).isEqualTo(without.notes());
    assertThat(without.content().positions()).extracting(Position::templateId).containsOnlyNulls();
    assertThat(without.content().positions())
        .extracting(Position::title)
        .containsExactlyElementsOf(content.positions().stream().map(Position::title).toList());
  }

  /** Fax, phone and name of the trusted person are not taken over (024 FR-006). */
  @Test
  @DisplayName("Fax und Angaben der Vertrauensperson werden nicht übernommen")
  void notTakenOver() {
    MandateContent content = mapper.map(plain("gueltig-1.vera"), null).content();

    assertThat(content.values().values())
        .noneMatch(value -> value.contains("Erika Vertrauen"))
        .noneMatch(value -> value.contains("09123 4568"))
        .noneMatch(value -> value.contains("09123 9999"));
  }

  /** Harvest values are calculated from area, yield and price; others keep their amount. */
  @Test
  @DisplayName("Erntewerte berechnet, Aufräumarbeiten nur Betrag, leere Zeilen weg")
  void harvest() {
    MandateContent content = mapper.map(plain("gueltig-1.vera"), null).content();

    Position grain = position(content, "Getreide");
    assertThat(grain.kind()).isEqualTo(PositionKind.HARVEST);
    assertThat(grain.harvest().cropType()).isEqualTo(CropType.GRAIN);
    assertThat(grain.harvest().area()).isEqualByComparingTo("70");
    assertThat(grain.harvest().yieldPerHectare()).isEqualByComparingTo("80");
    assertThat(grain.harvest().price()).isEqualByComparingTo("20");
    assertThat(grain.amount()).isEqualTo(euros(112_000));
    Position clearance = position(content, "Aufräumarbeiten");
    assertThat(clearance.harvest().cropType()).isEqualTo(CropType.CLEARANCE_WORK);
    assertThat(clearance.amount()).isEqualTo(euros(33_600));
    assertThat(content.positions()).filteredOn(p -> p.title().equals("Getreide 2")).isEmpty();
  }

  /** Machines with make and type, vehicles with plate, other details as remark. */
  @Test
  @DisplayName("Maschinen, Fahrzeuge, „Sonstiges“, Attribute als Bemerkung")
  void machinesAndVehicles() {
    MandateContent content = mapper.map(plain("gueltig-1.vera"), null).content();

    Position plough = position(content, "Anbaupflug");
    assertThat(plough.kind()).isEqualTo(PositionKind.MACHINE);
    assertThat(plough.machine().manufacturer()).isEqualTo("Lemken");
    assertThat(plough.machine().machineType()).isEqualTo(MachineType.SOIL_AND_CROP_CARE);
    assertThat(plough.description()).isEqualTo("4-Schar");
    assertThat(plough.insuredSum()).isEqualTo("deadStock");

    Position other = position(content, "Steinsammler");
    assertThat(other.kind()).isEqualTo(PositionKind.MACHINE);
    assertThat(other.machine().manufacturer()).isEqualTo("Kongskilde");

    Position tractor = position(content, "Schlepper mit Zubehör");
    assertThat(tractor.kind()).isEqualTo(PositionKind.VEHICLE);
    assertThat(tractor.vehicle().registrationPlate()).isEqualTo("AB-CD 123");
    assertThat(tractor.vehicle().manufacturer()).isEqualTo("Fendt");
    assertThat(tractor.vehicle().vehicleType()).isEqualTo(VehicleType.TRACTOR);
    assertThat(tractor.publicNote()).contains("mit Frontlader");

    Position cart = position(content, "Dungkarren");
    assertThat(cart.kind()).isEqualTo(PositionKind.GENERAL);
    assertThat(cart.importReview()).isNull();

    Position protection = position(content, "Pflanzenschutzmittel");
    assertThat(protection.description()).isEqualTo("Spritzmittel");
    assertThat(protection.publicNote()).isEqualTo("Menge: 200");
  }

  /** Every stable instance is its own group, named by its head row or by the catalog. */
  @Test
  @DisplayName("Ställe #1 und #2 als eigene Gruppen, Räume im Wohnhaus")
  void groups() {
    MandateContent content = mapper.map(plain("gueltig-1.vera"), null).content();

    assertThat(content.groups())
        .filteredOn(g -> g.kind() == GroupKind.CATTLE_STABLE)
        .extracting(PositionGroup::name)
        .containsExactlyInAnyOrder("Kuhstall alt", "Rinderstall 2");
    assertThat(content.positions())
        .filteredOn(p -> p.title().equals("Viehstände mit Anbindung"))
        .extracting(Position::groupId)
        .doesNotContainNull()
        .doesNotHaveDuplicates();
    assertThat(position(content, "Viehstände mit Anbindung").publicNote()).startsWith("Anzahl: ");

    PositionGroup living =
        content.groups().stream()
            .filter(g -> g.kind() == GroupKind.LIVING_ROOM)
            .findFirst()
            .orElseThrow();
    assertThat(living.name()).isEqualTo("Stube");
    assertThat(living.buildingId()).isEqualTo(content.buildings().getFirst().id());
    assertThat(content.buildings())
        .singleElement()
        .satisfies(b -> assertThat(b.name()).isEqualTo("Wohnhaus"));
    assertThat(position(content, "Möbel einschl. Polstergarnitur").groupId())
        .isEqualTo(living.id());
    String misc =
        PositionGroup.standardGroupId(
            content.buildings().getFirst().id(), GroupKind.HOUSEHOLD_MISC);
    assertThat(position(content, "Bettzeug").groupId()).isEqualTo(misc);
  }

  /** Single items begin to write off on 1 January after „gültig ab“ and are marked. */
  @Test
  @DisplayName("Einzelstück: Abschreibung ab 1.1. des Folgejahres, gekennzeichnet")
  void singleItem() {
    LegacyMandate mapped = mapper.map(plain("gueltig-1.vera"), null);
    Position item = position(mapped.content(), "Oldtimer-Schlepper");

    assertThat(item.insuredSum()).isEqualTo("deadStockSingleItems");
    assertThat(item.singleItem().firstDepreciationOn()).isEqualTo(LocalDate.of(2027, 1, 1));
    assertThat(item.singleItem().model()).isEqualTo("Lanz Bulldog");
    assertThat(item.singleItem().price()).isEqualByComparingTo("85000");
    assertThat(item.importReview()).isTrue();
    assertThat(mapped.notes()).contains(new Message("SINGLE_ITEM_REVIEW", "Oldtimer-Schlepper"));
  }

  /** An unknown article becomes a general position of its sum, marked (024 FR-008). */
  @Test
  @DisplayName("unbekannter Artikel: allgemeine Position der Summe, gekennzeichnet")
  void unknownArticle() {
    LegacyMandate mapped = mapper.map(plain("gueltig-1.vera"), null);

    Position unknown =
        mapped.content().positions().stream()
            .filter(p -> p.amount().compareTo(euros(2500)) == 0)
            .findFirst()
            .orElseThrow();
    assertThat(unknown.kind()).isEqualTo(PositionKind.GENERAL);
    assertThat(unknown.insuredSum()).isEqualTo("deadStock");
    assertThat(unknown.importReview()).isTrue();
    assertThat(mapped.notes()).extracting(Message::code).contains("UNKNOWN_ARTICLE");
    assertThat(mapped.notes()).contains(new Message("ROWS_WITHOUT_ARTICLE", "1"));
  }

  /** Without print the date entered in the preview applies; the file asks for it. */
  @Test
  @DisplayName("ohne Ausdruck: eingegebenes „gültig ab“")
  void withoutPrint() {
    LegacyMandate mapped = mapper.map(plain("ohne-ausdruck.vera"), LocalDate.of(2026, 5, 1));

    assertThat(mapped.printValidFrom()).isNull();
    assertThat(mapped.lastPrintTotal()).isNull();
    assertThat(mapped.content().validFrom()).isEqualTo(LocalDate.of(2026, 5, 1));
  }

  /** A deviation of the total is named with both amounts and still taken over (024 FR-009). */
  @Test
  @DisplayName("Abweichung der Gesamtsumme wird genannt")
  void deviation() {
    LegacyMandate mapped = mapper.map(plain("abweichung.vera"), null);

    assertThat(mapped.errors()).isEmpty();
    assertThat(mapped.notes()).contains(new Message("TOTAL_DIFFERS", "10000.00 → 12000.00"));
  }

  /** Invalid optional details are left out and named. */
  @Test
  @DisplayName("ungültige freiwillige Angabe wird weggelassen und genannt")
  void optionalOmitted() {
    LegacyMandate mapped = mapper.map(plain("gueltig-3.vera"), null);

    assertThat(mapped.errors()).isEmpty();
    assertThat(mapped.notes())
        .contains(new Message("OPTIONAL_OMITTED", "policyholder.contact.email"));
    assertThat(mapped.content().policyholder().contact().email()).isNull();
  }

  /**
   * Invalid required details, several mandates, too long notes reject the file.
   *
   * @param file the artificial file
   * @param code the expected reason
   */
  @ParameterizedTest
  @CsvSource({
    "ungueltige-felder.vera, INVALID_FIELDS",
    "zwei-mandate.vera, NOT_ONE_MANDATE",
    "lange-notizen.vera, NOTES_TOO_LONG",
  })
  @DisplayName("Ablehnung der Datei")
  void rejected(String file, String code) {
    LegacyMandate mapped = mapper.map(plain(file), null);

    assertThat(mapped.content()).isNull();
    assertThat(mapped.errors()).extracting(Message::code).contains(code);
  }

  /** The invalid fields are named. */
  @Test
  @DisplayName("ungültige Pflichtangaben mit Feldnamen")
  void invalidFieldsNamed() {
    assertThat(mapper.map(plain("ungueltige-felder.vera"), null).errors())
        .contains(
            new Message("INVALID_FIELDS", "address.houseNumber"),
            new Message("INVALID_FIELDS", "address.postalCode"));
  }

  /**
   * An artificial file whose first and last name are blanked; same length, so that the database
   * stays valid.
   *
   * @param file the file name
   * @param names first and last name as stored next to each other
   * @param changed the replacement of the same length
   * @return the database
   */
  private static byte[] renamed(String file, String names, String changed) {
    assertThat(changed).hasSameSizeAs(names);
    String database = new String(plain(file), StandardCharsets.ISO_8859_1);
    assertThat(database).containsOnlyOnce(names);
    return database.replace(names, changed).getBytes(StandardCharsets.ISO_8859_1);
  }

  /** 028 FR-024: without a last name the first name takes its place, with a hint. */
  @Test
  @DisplayName("028: nur Vorname wird Nachname mit Hinweis, mit und ohne Firma")
  void firstNameOnly() {
    LegacyMandate person =
        mapper.map(renamed("gueltig-1.vera", "MaxHof Testmann", "Max            "), null);
    LegacyMandate company =
        mapper.map(renamed("varianten.vera", "MaxHof Varianten", "Max             "), null);

    assertThat(person.errors()).isEmpty();
    assertThat(person.notes()).contains(new Message("FIRST_NAME_ONLY", null));
    assertThat(person.content().policyholder().firstName()).isNull();
    assertThat(person.content().policyholder().lastName()).isEqualTo("Max");
    assertThat(person.content().bankAccount().accountHolder()).isEqualTo("Max");
    assertThat(company.errors()).isEmpty();
    assertThat(company.notes()).contains(new Message("FIRST_NAME_ONLY", null));
    assertThat(company.policyholderName()).isEqualTo("Agrar Test GmbH, Max");
  }

  /** 028 FR-024: a company alone is enough; without any name the file is rejected. */
  @Test
  @DisplayName("028: nur Firma genügt; ohne jeden Namen Ablehnung")
  void companyOnlyOrNoName() {
    LegacyMandate company =
        mapper.map(renamed("varianten.vera", "MaxHof Varianten", " ".repeat(16)), null);
    LegacyMandate none =
        mapper.map(renamed("gueltig-1.vera", "MaxHof Testmann", " ".repeat(15)), null);

    assertThat(company.errors()).isEmpty();
    assertThat(company.policyholderName()).isEqualTo("Agrar Test GmbH");
    assertThat(company.notes()).extracting(Message::code).doesNotContain("FIRST_NAME_ONLY");
    assertThat(none.content()).isNull();
    assertThat(none.policyholderName()).isNull();
    assertThat(none.errors())
        .contains(
            new Message("INVALID_FIELDS", "policyholder.company"),
            new Message("INVALID_FIELDS", "policyholder.lastName"));
  }

  /** 028 FR-024: the account holder stays the company, so direct debits do not change. */
  @Test
  @DisplayName("028: Kontoinhaber bleibt die Firma; Anzeige über 200 Zeichen wird abgelehnt")
  void accountHolderAndLimit() {
    LegacyMandate company = mapper.map(plain("firma-konto.vera"), null);
    LegacyMandate tooLong = mapper.map(plain("langer-name.vera"), null);

    assertThat(company.errors()).isEmpty();
    assertThat(company.policyholderName()).isEqualTo("Agrar Konto GmbH, Max Hof Konto");
    assertThat(company.content().bankAccount().accountHolder()).isEqualTo("Agrar Konto GmbH");
    assertThat(tooLong.content()).isNull();
    assertThat(tooLong.errors())
        .containsExactly(new Message("INVALID_FIELDS", "policyholder.company"));
  }

  /** A file without a valid number asks for one. */
  @Test
  @DisplayName("Mandatsnummer „unbekannt“")
  void withoutNumber() {
    assertThat(mapper.map(plain("ohne-nummer.vera"), null).mandateNumber()).isNull();
    assertThat(LegacyMandateMapper.mandateNumber("13405")).isEqualTo(13405);
    assertThat(LegacyMandateMapper.mandateNumber("unbekannt")).isNull();
    assertThat(LegacyMandateMapper.mandateNumber("9999")).isNull();
    assertThat(LegacyMandateMapper.mandateNumber("u_20261116184554")).isNull();
    assertThat(LegacyMandateMapper.mandateNumber(" 13406 ")).isEqualTo(13406);
  }

  /**
   * Street and house number are split at the last part that begins with a digit.
   *
   * @param text street and house number of the old system
   * @param street the expected street
   * @param number the expected house number, or {@code null}
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "Testweg 7|Testweg|7",
        "Hauptstr. 12a|Hauptstr.|12a",
        "Hauptstr.12|Hauptstr.|12",
        "Am Bach 1-3|Am Bach|1-3",
        "Straße des 17. Juni 5|Straße des 17. Juni|5",
        "Ohne Hausnummer|Ohne Hausnummer|",
      })
  @DisplayName("Hausnummer abtrennen")
  void houseNumber(String text, String street, String number) {
    String[] split = LegacyMandateMapper.splitHouseNumber(text);

    assertThat(split[0]).isEqualTo(street);
    assertThat(split[1]).isEqualTo(number);
  }

  /** Amounts of the old system with dots as thousands separators. */
  @Test
  @DisplayName("Beträge des Altsystems")
  void amounts() {
    assertThat(LegacyMandateMapper.euros("1.234.567")).isEqualByComparingTo("1234567");
    assertThat(LegacyMandateMapper.euros("15000")).isEqualByComparingTo("15000");
    assertThat(LegacyMandateMapper.euros("12,50")).isEqualByComparingTo("12.50");
    assertThat(LegacyMandateMapper.euros("abc")).isNull();
    assertThat(LegacyMandateMapper.euros("-5")).isNull();
    assertThat(LegacyMandateMapper.decimal("70,5")).isEqualTo("70.5");
    assertThat(LegacyMandateMapper.decimal("80")).isEqualTo("80");
    assertThat(LegacyMandateMapper.decimal("x")).isNull();
  }

  /**
   * Variants of the mapping: VAT-deductible farm, amount-only harvest value, rounding, invalid
   * plate, single items, units, names (024 FR-006, FR-008).
   */
  @Test
  @DisplayName("Varianten: optierend, Erntewerte, Kennzeichen, Einzelstücke, Maßeinheit, Namen")
  void variants() {
    LegacyMandate mapped = mapper.map(plain("varianten.vera"), null);

    assertThat(mapped.errors()).isEmpty();
    MandateContent content = mapped.content();
    assertThat(content.policyholder().displayName())
        .isEqualTo("Agrar Test GmbH, Max Hof Varianten");
    assertThat(content.policyholder().company()).isEqualTo("Agrar Test GmbH");
    assertThat(content.vatDeductible()).isTrue();
    assertThat(content.directDebit()).isFalse();
    assertThat(content.memberSince()).isEqualTo(LocalDate.of(1990, 3, 1));
    assertThat(mapped.notes())
        .contains(
            new Message("OPTIONAL_OMITTED", "bankAccount"),
            new Message("HARVEST_NOT_CALCULATED", "Getreide"),
            new Message("HARVEST_AMOUNT_DIFFERS", "Silomais: 3030 → 3050.00"),
            new Message("SINGLE_ITEM_REVIEW", "Anbaupflug"),
            new Message("GROUP_NAME_OMITTED", "Schweinestall"),
            new Message("ZERO_ROWS_IGNORED", "1"))
        .extracting(Message::code)
        .contains("POSITION_DETAIL_OMITTED", "UNKNOWN_ARTICLE");

    Position grain = position(content, "Getreide");
    assertThat(grain.harvest().cropType()).isEqualTo(CropType.OLD_HARVEST_STOCKS);
    assertThat(grain.importReview()).isTrue();
    assertThat(position(content, "Silomais").amount()).isEqualTo(euros(3050));
    assertThat(position(content, "Futter 2").harvest().cropType())
        .isEqualTo(CropType.PURCHASED_FEED);
    assertThat(position(content, "Heu im Lager").amount()).isEqualTo(euros(500));
    assertThat(position(content, "PKW").kind()).isEqualTo(PositionKind.GENERAL);
    Position combine = position(content, "Mähdrescher");
    assertThat(combine.machine().machineType()).isEqualTo(MachineType.COMBINE_HARVESTER);
    assertThat(combine.machine().model()).isEqualTo("Lexion");
    assertThat(combine.machine().serialNumber()).isEqualTo("SN-1");
    assertThat(position(content, "Anbaupflug").singleItem()).isNotNull();
    Position item = position(content, "Traktor alt");
    assertThat(item.singleItem().acquiredOn()).isEqualTo(LocalDate.of(2010, 3, 15));
    assertThat(item.singleItem().price()).isEqualByComparingTo("60000");
    assertThat(item.singleItem().registrationPlate()).isEqualTo("AB-C 1");
    assertThat(item.publicNote()).isEqualTo("Versicherungsbeginn: 01.01.2011");
    Position fertilizer = position(content, "Düngemittel");
    assertThat(fertilizer.measure().value()).isEqualByComparingTo("5.5");
    assertThat(fertilizer.measure().unit().name()).isEqualTo("TONNE");
    assertThat(position(content, "Altgerät aus dem Katalog").importReview()).isTrue();
    assertThat(position(content, "Milchkühe").amount()).isEqualTo(euros(250));
    assertThat(content.groups())
        .filteredOn(g -> g.kind() == GroupKind.PIG_STABLE)
        .extracting(PositionGroup::name)
        .containsExactly("Schweinestall");
    String nonOwner =
        PositionGroup.standardGroupId(
            content.buildings().getFirst().id(), GroupKind.HOUSEHOLD_NON_OWNER);
    assertThat(position(content, "Heizung").groupId()).isEqualTo(nonOwner);
    assertThat(content.insuredSums().precautionaryCover()).isEqualByComparingTo("1000");
  }

  /** Invalid sums, unknown sums and negative amounts reject the file and are named. */
  @Test
  @DisplayName("ungültige Summe 5, unbekannte Summe, negativer Betrag")
  void rejectedRows() {
    LegacyMandate mapped = mapper.map(plain("abgelehnt-zeilen.vera"), null);

    assertThat(mapped.content()).isNull();
    assertThat(mapped.errors())
        .contains(
            new Message("INVALID_FIELDS", "insuredSums.precautionaryCover"),
            new Message("UNKNOWN_SUM", "9999999999999"),
            new Message("INVALID_FIELDS", "positions.amount"));
  }

  /** More than 2000 rows are too large. */
  @Test
  @DisplayName("mehr als 2000 Zeilen: TOO_LARGE")
  void tooManyRows() {
    assertThat(mapper.map(plain("viele-zeilen.vera"), null).errors())
        .containsExactly(new Message("TOO_LARGE", null));
  }

  /** German and ISO dates; dates of the old system that are none. */
  @Test
  @DisplayName("Datumsangaben des Altsystems")
  void dates() {
    assertThat(LegacyMandateMapper.germanDate("08.07.2026")).isEqualTo(LocalDate.of(2026, 7, 8));
    assertThat(LegacyMandateMapper.germanDate("31.02.2026")).isNull();
    assertThat(LegacyMandateMapper.germanDate(" ")).isNull();
    assertThat(LegacyMandateMapper.decimal("-1")).isNull();
    assertThat(LegacyMandateMapper.decimal("123456789")).isNull();
    assertThat(LegacyMandateMapper.decimal("1,005")).isEqualTo("1.01");
    assertThat(LegacyMandateMapper.euros("1234567890")).isNull();
    assertThat(LegacyMandateMapper.euros("12,345")).isNull();
  }
}
