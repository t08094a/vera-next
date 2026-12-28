package de.vera.next.mandate.internal.legacy;

import de.vera.next.mandate.PositionTemplates;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.HarvestCalculation;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MeasureUnit;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionDraft;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.legacy.LegacyArticleMapping.Article;
import de.vera.next.mandate.internal.legacy.LegacyArticleMapping.ArticleId;
import de.vera.next.mandate.internal.legacy.LegacyMandate.Message;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.ContactInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.HarvestInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.SingleItemInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import de.vera.next.organisation.MandateLimits;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Maps a decrypted database of the old system to a checked mandate (024 FR-006 to FR-009, research
 * R4). All values pass the same checks as an entered mandate and its positions; invalid optional
 * details are left out and named, invalid required ones reject the file.
 *
 * <p>Nothing is stored and nothing is logged: the result lives only in memory and goes to the
 * preview of the trusted person or to the creation of the mandate.
 */
@Component
public class LegacyMandateMapper {

  /** Most rows of the table {@code data} (024 data-model.md: LegacyFile.rows). */
  static final int MAX_ROWS = 2000;

  /** Most prints (024 data-model.md: LegacyFile.prints). */
  static final int MAX_PRINTS = 200;

  private static final int FIRST_NUMBER = 10_000;
  private static final int LAST_NUMBER = 99_999;
  private static final int TITLE = 200;
  private static final int NOTE = 2000;
  private static final int GROUP_NAME = 100;
  private static final int ID_BYTES = 16;
  private static final int ATTEMPTS = 8;
  private static final int ATTRIBUTES = 8;
  private static final int FIRST_SUM_FROM_SUMS = 5;
  private static final int LAST_SUM_FROM_SUMS = 7;
  private static final int NUMBER_DIGITS = 5;
  private static final int YEAR_DIGITS = 4;
  private static final int HOUSE_NUMBER = 20;
  private static final int EURO_DIGITS = 9;
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
  private static final DateTimeFormatter GERMAN_DATE =
      DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);

  /** Fields of the mandate that are left out when invalid (024 FR-006). */
  private static final Set<String> OPTIONAL =
      Set.of(
          "policyholder.contact.phone",
          "policyholder.contact.mobile",
          "policyholder.contact.email",
          "memberSince",
          "bankAccount",
          "bankAccount.iban",
          "bankAccount.accountHolder");

  private static final String SINGLE_ITEMS = "deadStockSingleItems";

  /** Labels of attributes that become text of the public remark. */
  private static final Map<String, String> LABELS =
      Map.ofEntries(
          Map.entry("20", "Länge in Meter"),
          Map.entry("30", "Anzahl"),
          Map.entry("35", "Ausführung"),
          Map.entry("45", "Anzahl der Personen"),
          Map.entry("55", "Menge"),
          Map.entry("100", "to"),
          Map.entry("105", "cbm"),
          Map.entry("110", "kg"),
          Map.entry("115", "Liter"),
          Map.entry("120", "Meter"),
          Map.entry("125", "KW"),
          Map.entry("130", "dt"),
          Map.entry("135", "ha"),
          Map.entry("140", "qm"),
          Map.entry("425", "Versicherungsbeginn"));

  private final MandateInputValidator mandates;
  private final PositionValidator positions;
  private final Clock clock;
  private final MandateLimits limits;
  private final ObjectProvider<PositionTemplates> templates;
  private final LegacyArticleMapping mapping = LegacyArticleMapping.standard();
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the mapper.
   *
   * @param mandates the check of an entered mandate
   * @param positions the check of an entered position
   * @param clock the clock
   * @param limits the most positions of a mandate from the check limits (024)
   * @param templates the catalog of templates (037); only the web application has one
   */
  public LegacyMandateMapper(
      MandateInputValidator mandates,
      PositionValidator positions,
      Clock clock,
      MandateLimits limits,
      ObjectProvider<PositionTemplates> templates) {
    this.mandates = mandates;
    this.positions = positions;
    this.clock = clock;
    this.limits = limits;
    this.templates = templates;
  }

  /**
   * Maps a database.
   *
   * @param database the decrypted database, only in memory
   * @param enteredValidFrom „gültig ab“ entered in the preview, for a file without print
   * @return the mapped mandate with notes, or the reasons why it cannot be taken over
   * @throws LegacyFileUnreadableException if the database cannot be read
   */
  public LegacyMandate map(byte[] database, @Nullable LocalDate enteredValidFrom) {
    SqliteReader reader = new SqliteReader(database);
    List<SqliteReader.Row> clients = reader.table("client");
    if (clients.size() != 1) {
      return LegacyMandate.rejected("NOT_ONE_MANDATE");
    }
    List<SqliteReader.Row> rows = reader.table("data");
    List<SqliteReader.Row> prints = reader.table("print");
    if (rows.size() > MAX_ROWS || prints.size() > MAX_PRINTS) {
      return LegacyMandate.rejected("TOO_LARGE");
    }
    List<SqliteReader.Row> sums = reader.table("sums");
    Map<String, String> catalog = catalog(reader);
    return new Run(clients.getFirst(), rows, prints, sums, catalog, enteredValidFrom).map();
  }

  /**
   * The names of the articles in the catalog of the file, for articles not in the table of VERA
   * next (024 FR-008).
   *
   * @param reader the database
   * @return names by article ID; empty without catalog
   */
  private static Map<String, String> catalog(SqliteReader reader) {
    Map<String, String> names = new HashMap<>();
    try {
      for (SqliteReader.Row row : reader.table("article_template")) {
        String id = row.text("articleID");
        String name = row.text("name");
        if (id != null && name != null && !name.isBlank()) {
          names.put(id.strip(), name.strip());
        }
      }
    } catch (LegacyFileUnreadableException missing) {
      // A file without catalog keeps the names of the table of VERA next.
    }
    return names;
  }

  /**
   * The templates adopted from the articles of a file (037 FR-017). Only the file knows the article
   * IDs, so this is the only moment to remember them.
   *
   * @param rows the rows of {@code data}
   * @return template IDs by article ID; articles without a template are missing
   */
  private Map<String, String> templateIds(List<SqliteReader.Row> rows) {
    PositionTemplates known = templates.getIfAvailable();
    if (known == null) {
      return Map.of();
    }
    return known.idsByLegacyArticle(
        rows.stream()
            .map(row -> ArticleId.parse(row.text("articleID")))
            .flatMap(Optional::stream)
            .map(ArticleId::article)
            .collect(Collectors.toUnmodifiableSet()));
  }

  /**
   * The name of the member in the old system.
   *
   * @param company company
   * @param firstName first name
   * @param lastName last name
   */
  private record Member(
      @Nullable String company, @Nullable String firstName, @Nullable String lastName) {

    /**
     * The name for the preview.
     *
     * @return the name, or {@code null} without any
     */
    @Nullable String displayName() {
      return blankToNull(MandateContent.Policyholder.displayName(company, firstName, lastName));
    }

    /**
     * The account holder, unchanged by the separate fields so that direct debits stay the same (028
     * FR-024): the company, otherwise first and last name.
     *
     * @return the account holder, or {@code null} without any
     */
    @Nullable String accountHolder() {
      return company != null
          ? company
          : blankToNull(MandateContent.Policyholder.displayName(null, firstName, lastName));
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Member[redacted]";
    }
  }

  /** One mapping of one file. */
  private final class Run {

    private final SqliteReader.Row client;
    private final List<SqliteReader.Row> rows;
    private final List<SqliteReader.Row> prints;
    private final List<SqliteReader.Row> sums;
    private final Map<String, String> catalog;
    private final @Nullable LocalDate enteredValidFrom;
    private final Map<String, String> templateIds;
    private final List<Message> notes = new ArrayList<>();
    private final List<Message> errors = new ArrayList<>();
    private final Instant now = clock.instant();

    /**
     * Prepares the mapping of one file.
     *
     * @param client the row of {@code client}
     * @param rows the rows of {@code data}
     * @param prints the prints of the file
     * @param sums the rows of {@code sums}
     * @param catalog names of the articles in the catalog of the file
     * @param enteredValidFrom „gültig ab“ entered in the preview, or {@code null}
     */
    Run(
        SqliteReader.Row client,
        List<SqliteReader.Row> rows,
        List<SqliteReader.Row> prints,
        List<SqliteReader.Row> sums,
        Map<String, String> catalog,
        @Nullable LocalDate enteredValidFrom) {
      this.client = client;
      this.rows = rows;
      this.prints = prints;
      this.sums = sums;
      this.catalog = catalog;
      this.enteredValidFrom = enteredValidFrom;
      this.templateIds = templateIds(rows);
    }

    /**
     * Maps the file.
     *
     * @return the mapped mandate with notes, or the reasons why it cannot be taken over
     */
    LegacyMandate map() {
      Integer number = mandateNumber(client.text("mandatnr"));
      Member member = member();
      String name = member.displayName();
      SqliteReader.Row last = lastPrint();
      LocalDate printValidFrom = last == null ? null : germanDate(last.text("GueltigAb"));
      BigDecimal lastTotal = last == null ? null : euros(last.text("Gesamt"));
      LocalDate validFrom =
          printValidFrom != null
              ? printValidFrom
              : enteredValidFrom != null ? enteredValidFrom : LocalDate.ofInstant(now, BERLIN);
      if (sums.size() != 1) {
        errors.add(new Message("INVALID_FIELDS", "sums"));
      }
      MandateContent master = sums.size() == 1 ? master(member, validFrom) : null;
      boolean vatDeductible = master != null && Boolean.TRUE.equals(master.vatDeductible());
      Positions mapped = positions(validFrom, vatDeductible);
      if (!errors.isEmpty() || master == null) {
        return new LegacyMandate(
            number, name, printValidFrom, lastTotal, mapped.count(), notes, errors, null);
      }
      MandateContent content;
      try {
        content = master.withGroups(mapped.groups(), mapped.positions());
      } catch (IllegalArgumentException invalid) {
        return new LegacyMandate(
            number,
            name,
            printValidFrom,
            lastTotal,
            mapped.count(),
            notes,
            List.of(new Message("INVALID_FIELDS", "groups")),
            null);
      }
      BigDecimal total = content.insuredSums().total();
      if (lastTotal != null && lastTotal.compareTo(total) != 0) {
        notes.add(new Message("TOTAL_DIFFERS", plain(lastTotal) + " → " + plain(total)));
      }
      return new LegacyMandate(
          number, name, printValidFrom, lastTotal, mapped.count(), notes, errors, content);
    }

    /**
     * The name of the member, field by field (024 FR-006, 028 FR-024). Without a last name the
     * first name takes its place, with a hint.
     *
     * @return the name
     */
    private Member member() {
      String company = blankToNull(client.text("firma"));
      String first = blankToNull(client.text("vorname"));
      String last = blankToNull(client.text("nachname"));
      if (last == null && first != null) {
        notes.add(new Message("FIRST_NAME_ONLY", null));
        return new Member(company, null, first);
      }
      return new Member(company, first, last);
    }

    /**
     * The last print by its date with a readable „gültig ab“ (024 FR-007).
     *
     * @return the print, or {@code null}
     */
    private SqliteReader.@Nullable Row lastPrint() {
      SqliteReader.Row last = null;
      String lastDate = "";
      for (SqliteReader.Row print : prints) {
        String date = print.text("Datum");
        if (date == null || germanDate(print.text("GueltigAb")) == null) {
          continue;
        }
        if (last == null || date.compareTo(lastDate) >= 0) {
          last = print;
          lastDate = date;
        }
      }
      return last;
    }

    /**
     * Checks the master data like an entered mandate; invalid optional fields are left out and
     * named, invalid required fields reject the file.
     *
     * @param member the name of the member
     * @param validFrom „gültig ab“
     * @return the checked mandate without positions, or {@code null} with errors
     */
    private @Nullable MandateContent master(Member member, LocalDate validFrom) {
      String notesText = blankToNull(client.text("notizen"));
      if (notesText != null && notesText.length() > NOTE) {
        errors.add(new Message("NOTES_TOO_LONG", null));
        return null;
      }
      SqliteReader.Row sumsRow = sums.getFirst();
      String precaution = sumValue(sumsRow, "sumVorsorgeBis15Prozent", "precautionaryCover");
      String fireBrigade = sumValue(sumsRow, "sumFeuerwehrkosten", "fireBrigadeCosts");
      String clearance = sumValue(sumsRow, "sumAufraeumRettungskosten", "clearanceAndSalvageCosts");
      if (!errors.isEmpty()) {
        return null;
      }
      Set<String> omitted = new HashSet<>();
      for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
        MandateInput input =
            masterInput(member, validFrom, notesText, precaution, fireBrigade, clearance, omitted);
        try {
          return mandates.validate(input);
        } catch (ValidationFailedException invalid) {
          boolean required = false;
          for (FieldError error : invalid.errors()) {
            String field = error.field();
            if (OPTIONAL.contains(field)) {
              String dropped = field.startsWith("bankAccount") ? "bankAccount" : field;
              if (omitted.add(dropped)) {
                notes.add(new Message("OPTIONAL_OMITTED", dropped));
              }
            } else {
              required = true;
              errors.add(new Message("INVALID_FIELDS", field));
            }
          }
          if (required) {
            return null;
          }
        }
      }
      errors.add(new Message("INVALID_FIELDS", "mandate"));
      return null;
    }

    /**
     * The master data of the file as input of the mandate form.
     *
     * @param member the name of the member
     * @param validFrom „gültig ab“
     * @param notesText the notes of the old system
     * @param precaution sum 5
     * @param fireBrigade sum 6
     * @param clearance sum 7
     * @param omitted invalid optional fields left out
     * @return the input
     */
    @SuppressWarnings("TooManyParameters") // the parts of the master data
    private MandateInput masterInput(
        Member member,
        LocalDate validFrom,
        @Nullable String notesText,
        String precaution,
        String fireBrigade,
        String clearance,
        Set<String> omitted) {
      String iban = blankToNull(client.text("iban"));
      if (iban != null) {
        iban = iban.replace(" ", "").toUpperCase(Locale.ROOT);
      }
      boolean directDebit = iban != null && !omitted.contains("bankAccount");
      @Nullable String[] street = splitHouseNumber(blankToNull(client.text("strasse")));
      return new MandateInput(
          new PolicyholderInput(
              member.company(),
              member.firstName(),
              member.lastName(),
              new ContactInput(
                  optional(omitted, "policyholder.contact.phone", client.text("telefon")),
                  optional(omitted, "policyholder.contact.mobile", client.text("mobil")),
                  optional(omitted, "policyholder.contact.email", client.text("email")))),
          new AddressInput(
              street[0],
              street[1],
              blankToNull(client.text("plz")),
              blankToNull(client.text("ort"))),
          directDebit,
          directDebit ? new BankAccountInput(member.accountHolder(), iban) : null,
          validFrom.toString(),
          omitted.contains("memberSince") ? null : memberSince(client.text("mitgliedseit")),
          notesText,
          null,
          truthy(client.text("netto")) ? Boolean.TRUE : null,
          new InsuredSumsInput("0", "0", "0", "0", "0", "0", precaution, fireBrigade, clearance),
          null);
    }

    /**
     * A sum 5 to 7 from the table {@code sums} (Clarification 2026-12-23).
     *
     * @param row the row of {@code sums}
     * @param column the column of the old system
     * @param field the field of VERA next, named in an error
     * @return the amount as text
     */
    private String sumValue(SqliteReader.Row row, String column, String field) {
      String text = row.text(column);
      if (blankToNull(text) == null) {
        return "0";
      }
      BigDecimal amount = euros(text);
      if (amount == null) {
        errors.add(new Message("INVALID_FIELDS", "insuredSums." + field));
        return "0";
      }
      return amount.toPlainString();
    }

    /**
     * Maps the rows of the table {@code data} to groups and positions (024 FR-008).
     *
     * @param validFrom „gültig ab“, for the start of the write-off of single items
     * @param vatDeductible whether the mandate is VAT deductible, for harvest values
     * @return groups and positions
     */
    private Positions positions(LocalDate validFrom, boolean vatDeductible) {
      Map<String, String> headerNames = new HashMap<>();
      for (SqliteReader.Row row : rows) {
        Optional<ArticleId> id = ArticleId.parse(row.text("articleID"));
        if (id.isPresent() && id.get().header()) {
          String groupName = blankToNull(row.text("attribut1"));
          if (groupName != null) {
            headerNames.put(groupKey(id.get()), groupName);
          }
        }
      }
      Map<String, PositionGroup> groups = new LinkedHashMap<>();
      groups.put(
          "MISC", PositionGroup.standard(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC));
      groups.put(
          "NON_OWNER",
          PositionGroup.standard(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_NON_OWNER));
      List<Position> result = new ArrayList<>();
      int withoutId = 0;
      int zero = 0;
      for (SqliteReader.Row row : rows) {
        Optional<ArticleId> parsed = ArticleId.parse(row.text("articleID"));
        if (parsed.isEmpty()) {
          withoutId++;
          continue;
        }
        ArticleId id = parsed.get();
        if (id.header() || (id.sum() >= FIRST_SUM_FROM_SUMS && id.sum() <= LAST_SUM_FROM_SUMS)) {
          continue;
        }
        Long value = row.integer("value");
        @Nullable String[] attributes = attributes(row);
        if (value == null || value == 0) {
          if (hasContent(attributes)) {
            zero++;
          }
          continue;
        }
        if (value < 0) {
          errors.add(new Message("INVALID_FIELDS", "positions.amount"));
          continue;
        }
        Optional<Article> article = mapping.find(id.article());
        if (article.isEmpty()) {
          errors.add(new Message("UNKNOWN_SUM", id.article()));
          continue;
        }
        String groupId = groupId(id, article.get(), headerNames, groups);
        Position position =
            position(id, article.get(), value, attributes, groupId, validFrom, vatDeductible);
        if (position != null) {
          result.add(position.withTemplate(templateIds.get(id.article())));
        }
      }
      if (withoutId > 0) {
        notes.add(new Message("ROWS_WITHOUT_ARTICLE", Integer.toString(withoutId)));
      }
      if (zero > 0) {
        notes.add(new Message("ZERO_ROWS_IGNORED", Integer.toString(zero)));
      }
      if (result.size() > limits.maxPositions()) {
        errors.add(new Message("TOO_MANY_POSITIONS", Integer.toString(result.size())));
      }
      if (groups.size() - 2 > PositionGroup.MAX_GROUPS) {
        errors.add(new Message("TOO_MANY_GROUPS", Integer.toString(groups.size() - 2)));
      }
      return new Positions(List.copyOf(groups.values()), result, result.size());
    }

    /**
     * The group of a position: a stable or room per group instance, a standard group of the
     * household, or none.
     *
     * @param id the article ID of the row
     * @param article its mapping
     * @param headerNames names of stables and rooms from their head rows
     * @param groups the groups so far by key
     * @return the group ID, or {@code null} for a position without group
     */
    private @Nullable String groupId(
        ArticleId id,
        Article article,
        Map<String, String> headerNames,
        Map<String, PositionGroup> groups) {
      GroupKind kind = article.group();
      if (kind == null) {
        return null;
      }
      if (kind == GroupKind.HOUSEHOLD_MISC) {
        return Objects.requireNonNull(groups.get("MISC")).id();
      }
      if (kind == GroupKind.HOUSEHOLD_NON_OWNER) {
        return Objects.requireNonNull(groups.get("NON_OWNER")).id();
      }
      String key = groupKey(id);
      PositionGroup existing = groups.get(key);
      if (existing != null) {
        return existing.id();
      }
      String fallback = mapping.groupTitle(id.group()).orElse(article.title());
      if (!id.instance().isEmpty() && !"1".equals(id.instance())) {
        fallback = fallback + " " + id.instance();
      }
      String name = headerNames.getOrDefault(key, fallback);
      boolean household = "householdContents".equals(article.insuredSum());
      String building = household ? Building.FIRST_BUILDING_ID : null;
      try {
        positions.validateGroup(
            new PositionGroupInput(article.insuredSum(), kind.name(), name, null, building));
      } catch (ValidationFailedException invalid) {
        notes.add(new Message("GROUP_NAME_OMITTED", fallback));
        name = cut(fallback, GROUP_NAME);
      }
      PositionGroup group =
          new PositionGroup(newId(), article.insuredSum(), kind, name, null, now, building);
      groups.put(key, group);
      return group.id();
    }

    /**
     * Maps one row to a position, with the same checks as an entered position. Details that do not
     * pass are left out and named; the kind falls back from vehicle to machine to general.
     *
     * @param id the article ID of the row
     * @param article its mapping
     * @param value the amount of the row
     * @param attributes the attributes 1 to 8
     * @param groupId the group, or {@code null}
     * @param validFrom „gültig ab“, for single items
     * @param vatDeductible whether the mandate is VAT deductible
     * @return the checked position, or {@code null} with an error
     */
    @SuppressWarnings("TooManyParameters") // the parts of a row
    private @Nullable Position position(
        ArticleId id,
        Article article,
        long value,
        @Nullable String[] attributes,
        @Nullable String groupId,
        LocalDate validFrom,
        boolean vatDeductible) {
      Draft draft = new Draft(article, value, groupId);
      String catalogName = catalog.get(id.article());
      draft.title =
          article.known() ? article.title() : catalogName != null ? catalogName : article.title();
      draft.review = !article.known();
      if (!article.known()) {
        notes.add(new Message("UNKNOWN_ARTICLE", draft.title + " (" + id.article() + ")"));
      }
      List<String> extra = new ArrayList<>();
      for (int i = 0; i < attributes.length; i++) {
        String text = attributes[i];
        String code = i < article.attributes().size() ? article.attributes().get(i) : "";
        if (text == null) {
          continue;
        }
        draft.apply(code, text, extra);
      }
      if (!extra.isEmpty()) {
        String joined = String.join("\n", extra);
        draft.publicNote = draft.publicNote == null ? joined : draft.publicNote + "\n" + joined;
      }
      if (SINGLE_ITEMS.equals(article.insuredSum())) {
        draft.singleItem = true;
        draft.firstDepreciationOn = LocalDate.of(validFrom.getYear() + 1, 1, 1);
      }
      if (article.kind() == PositionKind.HARVEST) {
        draft.harvest(article.cropType(), attributes);
      }
      for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
        try {
          PositionDraft checked = positions.validate(draft.input());
          Position position = checked.toPosition(newId(), null, now);
          HarvestDetails harvest = position.harvest();
          if (harvest != null && harvest.cropType().calculated()) {
            BigDecimal amount = HarvestCalculation.amount(harvest, vatDeductible);
            position = position.withHarvest(harvest, amount);
            if (amount.compareTo(BigDecimal.valueOf(value)) != 0) {
              notes.add(
                  new Message(
                      "HARVEST_AMOUNT_DIFFERS",
                      draft.title + ": " + value + " → " + plain(amount)));
            }
          }
          if (draft.singleItem) {
            notes.add(new Message("SINGLE_ITEM_REVIEW", draft.title));
            draft.review = true;
          }
          return draft.review ? position.markedForReview() : position;
        } catch (ValidationFailedException invalid) {
          if (!draft.repair(invalid.errors())) {
            errors.add(
                new Message("INVALID_FIELDS", "positions." + invalid.errors().getFirst().field()));
            return null;
          }
        }
      }
      errors.add(new Message("INVALID_FIELDS", "positions"));
      return null;
    }

    /** Inputs of one position, changed step by step until they pass the checks. */
    private final class Draft {

      private final Article article;
      private final long value;
      private final @Nullable String groupId;
      private PositionKind kind;
      private String title = "";
      private @Nullable String description;
      private @Nullable String publicNote;
      private @Nullable String manufacturer;
      private @Nullable String model;
      private @Nullable String serialNumber;
      private @Nullable String plate;
      private @Nullable String year;
      private @Nullable String measureValue;
      private @Nullable String measureUnit;
      private @Nullable HarvestInput harvestInput;
      private boolean singleItem;
      private @Nullable LocalDate firstDepreciationOn;
      private @Nullable String acquiredOn;
      private @Nullable String price;
      private boolean review;

      /**
       * Starts with the kind of the article.
       *
       * @param article the mapping of the article
       * @param value the amount of the row
       * @param groupId the group, or {@code null}
       */
      Draft(Article article, long value, @Nullable String groupId) {
        this.article = article;
        this.value = value;
        this.groupId = groupId;
        this.kind = article.kind();
      }

      /**
       * Puts an attribute into its field.
       *
       * @param code the code of the attribute in the catalog
       * @param text the value
       * @param extra lines for the public remark
       */
      void apply(String code, String text, List<String> extra) {
        switch (code) {
          case "998" -> title = cut(text, TITLE);
          case "10" -> manufacturer = text;
          case "5", "405" -> model = text;
          case "15" -> serialNumber = text;
          case "25" -> plate = text;
          case "410" -> {
            if (plate == null) {
              plate = text;
            } else {
              serialNumber = text;
            }
          }
          case "50" -> year = text;
          case "40" -> description = description == null ? text : description + "\n" + text;
          case "999" -> publicNote = publicNote == null ? text : publicNote + "\n" + text;
          case "415" -> acquiredOn = isoDate(text);
          case "420" -> {
            BigDecimal amount = euros(text);
            price = amount == null ? null : amount.toPlainString();
          }
          default -> {
            MeasureUnit unit = LegacyArticleMapping.UNITS.get(code);
            if (unit != null && measureValue == null && decimal(text) != null) {
              measureValue = decimal(text);
              measureUnit = unit.name();
            } else if (!code.isEmpty() || article.kind() != PositionKind.HARVEST) {
              extra.add(LABELS.getOrDefault(code, "Angabe") + ": " + text);
            }
          }
        }
      }

      /**
       * Prepares the inputs of a harvest value from the attributes 1 to 3 (research R4).
       *
       * @param crop the crop of the article
       * @param attributes the attributes of the row
       */
      void harvest(@Nullable CropType crop, @Nullable String[] attributes) {
        String first = decimal(attributes[0]);
        String second = decimal(attributes[1]);
        String third = decimal(attributes[2]);
        if (crop == null) {
          harvestAmountOnly();
          return;
        }
        switch (crop) {
          case GRAIN, FORAGE, ROOT_CROPS -> {
            if (first == null || second == null || third == null) {
              harvestAmountOnly();
            } else {
              harvestInput = new HarvestInput(crop.name(), first, second, null, null, third);
            }
          }
          case SILAGE_MAIZE -> {
            if (first == null || third == null) {
              harvestAmountOnly();
            } else {
              harvestInput = new HarvestInput(crop.name(), null, null, null, first, third);
            }
          }
          case PURCHASED_FEED -> {
            if (second == null || third == null) {
              harvestAmountOnly();
            } else {
              harvestInput = new HarvestInput(crop.name(), null, null, null, second, third);
            }
          }
          default -> harvestInput = new HarvestInput(crop.name(), null, null, null, null, null);
        }
      }

      /** A harvest value that cannot be calculated: amount only, marked for review. */
      private void harvestAmountOnly() {
        harvestInput =
            new HarvestInput(CropType.OLD_HARVEST_STOCKS.name(), null, null, null, null, null);
        review = true;
        notes.add(new Message("HARVEST_NOT_CALCULATED", title));
      }

      /**
       * The inputs as an entered position.
       *
       * @return the input
       */
      PositionInput input() {
        VehicleInput vehicle =
            kind == PositionKind.VEHICLE
                ? new VehicleInput(
                    plate,
                    manufacturer,
                    model,
                    article.vehicleType() == null ? null : article.vehicleType().name(),
                    null,
                    serialNumber)
                : null;
        MachineInput machine =
            kind == PositionKind.MACHINE
                ? new MachineInput(
                    manufacturer,
                    model,
                    serialNumber,
                    year,
                    null,
                    article.machineType() == null ? null : article.machineType().name())
                : null;
        MeasureInput measure =
            measureValue != null && kind != PositionKind.VEHICLE && kind != PositionKind.HARVEST
                ? new MeasureInput(measureValue, measureUnit)
                : null;
        boolean general = kind == PositionKind.GENERAL;
        SingleItemInput single =
            singleItem
                ? new SingleItemInput(
                    false,
                    false,
                    SINGLE_ITEMS.equals(article.insuredSum()) && firstDepreciationOn != null
                        ? firstDepreciationOn.toString()
                        : null,
                    acquiredOn,
                    price,
                    general ? model : null,
                    general ? year : null,
                    general ? plate : null,
                    general ? serialNumber : null)
                : null;
        String amount =
            kind == PositionKind.HARVEST && calculatedHarvest() ? null : Long.toString(value);
        return new PositionInput(
            kind.name(),
            article.insuredSum(),
            title.isBlank() ? null : title,
            amount,
            null,
            null,
            description == null ? null : cut(description, NOTE),
            null,
            publicNote == null ? null : cut(publicNote, NOTE),
            vehicle,
            machine,
            measure,
            kind == PositionKind.HARVEST ? harvestInput : null,
            groupId,
            single);
      }

      /**
       * Whether the harvest value is calculated from its inputs.
       *
       * @return {@code true} for a calculated crop
       */
      private boolean calculatedHarvest() {
        if (harvestInput == null) {
          return false;
        }
        for (CropType crop : CropType.values()) {
          if (crop.name().equals(harvestInput.cropType())) {
            return crop.calculated();
          }
        }
        return false;
      }

      /**
       * Changes the inputs after failed checks: leaves out invalid details, falls back to a simpler
       * kind or adds single item details.
       *
       * @param failures the field errors of the check
       * @return {@code false} if nothing can be changed any more
       */
      boolean repair(List<FieldError> failures) {
        boolean changed = false;
        for (FieldError failure : failures) {
          String field = failure.field();
          if (field.equals("vehicle.registrationPlate")
              && "PLATE_OR_VIN_REQUIRED".equals(failure.code())) {
            kind = manufacturer != null ? PositionKind.MACHINE : PositionKind.GENERAL;
            changed = true;
          } else if (field.equals("machine.manufacturer")) {
            kind = PositionKind.GENERAL;
            changed = true;
          } else if (field.equals("singleItem") && "REQUIRED".equals(failure.code())) {
            changed |= !singleItem;
            singleItem = true;
          } else if (field.startsWith("harvest")
              || (field.equals("amount") && kind == PositionKind.HARVEST)) {
            if (harvestInput != null
                && !CropType.OLD_HARVEST_STOCKS.name().equals(harvestInput.cropType())) {
              harvestAmountOnly();
              changed = true;
            }
          } else {
            changed |= omit(field);
          }
        }
        return changed;
      }

      /**
       * Leaves out one invalid detail.
       *
       * @param field the field of the error
       * @return whether something was left out
       */
      private boolean omit(String field) {
        String detail = field.substring(field.lastIndexOf('.') + 1);
        boolean changed = false;
        switch (detail) {
          case "registrationPlate" -> {
            changed = plate != null;
            plate = null;
          }
          case "vin", "serialNumber" -> {
            changed = serialNumber != null;
            serialNumber = null;
          }
          case "manufacturer" -> {
            changed = manufacturer != null;
            manufacturer = null;
          }
          case "model" -> {
            changed = model != null;
            model = null;
          }
          case "yearOfManufacture" -> {
            changed = year != null;
            year = null;
          }
          case "acquiredOn" -> {
            changed = acquiredOn != null;
            acquiredOn = null;
          }
          case "price" -> {
            changed = price != null;
            price = null;
          }
          case "measure", "value", "unit" -> {
            changed = measureValue != null;
            measureValue = null;
            measureUnit = null;
          }
          case "title" -> {
            String replaced = title.isBlank() ? article.title() : cut(title, TITLE);
            changed = !replaced.equals(title);
            title = replaced;
          }
          default -> changed = false;
        }
        if (changed) {
          notes.add(new Message("POSITION_DETAIL_OMITTED", title + ": " + field));
        }
        return changed;
      }
    }
  }

  /**
   * Groups and positions of a file.
   *
   * @param groups the groups, with the standard groups of the first building
   * @param positions the positions
   * @param count number of positions
   */
  private record Positions(List<PositionGroup> groups, List<Position> positions, int count) {}

  /**
   * The key of a group instance, such as {@code 2121302#2}.
   *
   * @param id the article ID
   * @return the key
   */
  private static String groupKey(ArticleId id) {
    return id.group() + "#" + id.instance();
  }

  /**
   * The attributes 1 to 8 of a row; empty values and „0“ become {@code null}.
   *
   * @param row the row of {@code data}
   * @return the attributes
   */
  private static @Nullable String[] attributes(SqliteReader.Row row) {
    @Nullable String[] values = new String[ATTRIBUTES];
    for (int i = 0; i < ATTRIBUTES; i++) {
      String text = blankToNull(row.text("attribut" + (i + 1)));
      values[i] = text == null || "0".equals(text) ? null : text;
    }
    return values;
  }

  /**
   * Whether any attribute is filled.
   *
   * @param attributes the attributes
   * @return {@code true} if one is filled
   */
  private static boolean hasContent(@Nullable String[] attributes) {
    for (String attribute : attributes) {
      if (attribute != null) {
        return true;
      }
    }
    return false;
  }

  /**
   * A mandate number of the file: five digits from 10000 to 99999 (024 FR-003).
   *
   * @param text the value of the column {@code mandatnr}
   * @return the number, or {@code null} if it has no valid one
   */
  static @Nullable Integer mandateNumber(@Nullable String text) {
    String value = blankToNull(text);
    if (value == null
        || value.length() != NUMBER_DIGITS
        || !value.chars().allMatch(Character::isDigit)) {
      return null;
    }
    int number = Integer.parseInt(value);
    return number >= FIRST_NUMBER && number <= LAST_NUMBER ? number : null;
  }

  /**
   * Splits street and house number: the house number is the last part that begins with a digit
   * after a space or dot (024 FR-006).
   *
   * @param text street and house number of the old system
   * @return street and house number; the house number is {@code null} if there is none
   */
  static @Nullable String[] splitHouseNumber(@Nullable String text) {
    if (text == null) {
      return new String[] {null, null};
    }
    for (int i = 1; i < text.length(); i++) {
      char before = text.charAt(i - 1);
      if (Character.isDigit(text.charAt(i))
          && (before == ' ' || before == '.')
          && houseNumber(text.substring(i))) {
        String street = text.substring(0, i).strip();
        return new String[] {street.isEmpty() ? null : street, text.substring(i).strip()};
      }
    }
    return new String[] {text, null};
  }

  /**
   * Whether a text can be a house number.
   *
   * @param text the text
   * @return {@code true} for at most 20 letters, digits, spaces, hyphens and slashes
   */
  private static boolean houseNumber(String text) {
    return text.length() <= HOUSE_NUMBER
        && text.chars()
            .allMatch(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '/');
  }

  /**
   * „Mitglied seit“ of the old system: a year becomes the 1st of January, a German date is read.
   *
   * @param text the value of the column {@code mitgliedseit}
   * @return the date as ISO text, or the text itself so that the check names it
   */
  private static @Nullable String memberSince(@Nullable String text) {
    String value = blankToNull(text);
    if (value == null) {
      return null;
    }
    if (value.length() == YEAR_DIGITS && value.chars().allMatch(Character::isDigit)) {
      return value + "-01-01";
    }
    String date = isoDate(value);
    return date == null ? value : date;
  }

  /**
   * A German date such as {@code 08.07.2026}.
   *
   * @param text the text
   * @return the date, or {@code null}
   */
  static @Nullable LocalDate germanDate(@Nullable String text) {
    String value = blankToNull(text);
    if (value == null) {
      return null;
    }
    try {
      return LocalDate.parse(value, GERMAN_DATE);
    } catch (DateTimeException e) {
      return null;
    }
  }

  /**
   * A German or ISO date as ISO text.
   *
   * @param text the text
   * @return the date, or {@code null}
   */
  private static @Nullable String isoDate(String text) {
    LocalDate german = germanDate(text);
    if (german != null) {
      return german.toString();
    }
    try {
      return LocalDate.parse(text.strip()).toString();
    } catch (DateTimeException e) {
      return null;
    }
  }

  /**
   * Whole euros of the old system, with dots as thousands separators, for example {@code
   * 1.234.567}.
   *
   * @param text the text
   * @return the amount, or {@code null} if it is none
   */
  static @Nullable BigDecimal euros(@Nullable String text) {
    String value = blankToNull(text);
    if (value == null) {
      return null;
    }
    String digits = value.replace(".", "").replace(" ", "").replace("€", "");
    int comma = digits.indexOf(',');
    String whole = comma < 0 ? digits : digits.substring(0, comma);
    String cents = comma < 0 ? "" : digits.substring(comma + 1);
    if (whole.isEmpty()
        || whole.length() > EURO_DIGITS
        || !whole.chars().allMatch(Character::isDigit)
        || cents.length() > 2
        || !cents.chars().allMatch(Character::isDigit)) {
      return null;
    }
    BigDecimal amount = new BigDecimal(cents.isEmpty() ? whole : whole + "." + cents);
    return amount.setScale(2, RoundingMode.UNNECESSARY);
  }

  /**
   * A decimal of an attribute for VERA next: point as separator, at most two places.
   *
   * @param text the text, with point or comma
   * @return the decimal as text, or {@code null}
   */
  static @Nullable String decimal(@Nullable String text) {
    String value = blankToNull(text);
    if (value == null) {
      return null;
    }
    String normal = value.replace(',', '.');
    try {
      BigDecimal number = new BigDecimal(normal);
      if (number.signum() < 0 || number.compareTo(new BigDecimal("99999999.99")) > 0) {
        return null;
      }
      return number
          .setScale(
              Math.min(2, Math.max(0, number.stripTrailingZeros().scale())), RoundingMode.HALF_UP)
          .toPlainString();
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * Whether a value of the old system means yes.
   *
   * @param text the value
   * @return {@code true} for 1 or true
   */
  private static boolean truthy(@Nullable String text) {
    String value = blankToNull(text);
    return value != null && ("1".equals(value) || "true".equalsIgnoreCase(value));
  }

  /**
   * An optional value unless it was left out.
   *
   * @param omitted fields left out
   * @param field the field
   * @param value the value
   * @return the value, or {@code null}
   */
  private static @Nullable String optional(
      Set<String> omitted, String field, @Nullable String value) {
    return omitted.contains(field) ? null : blankToNull(value);
  }

  /**
   * A trimmed text, {@code null} if empty.
   *
   * @param text the text
   * @return the text, or {@code null}
   */
  private static @Nullable String blankToNull(@Nullable String text) {
    if (text == null) {
      return null;
    }
    String stripped = text.strip();
    return stripped.isEmpty() ? null : stripped;
  }

  /**
   * A text cut to a length.
   *
   * @param text the text
   * @param length the most characters
   * @return the text
   */
  private static String cut(String text, int length) {
    return text.length() <= length ? text : text.substring(0, length);
  }

  /**
   * An amount with two decimal places.
   *
   * @param amount the amount
   * @return the text
   */
  private static String plain(BigDecimal amount) {
    return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /**
   * Creates a new ID of a position or group.
   *
   * @return 128 random bits in Base64url without padding
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
