package de.vera.next.organisation.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.PublicOrganisation;
import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.SumReviewRule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Reads the organisation document (006 data-model.md: organisation). Every call reads the database,
 * so that a change applies at the next page view (FR-014) and no cache can disagree between
 * instances; it is one document read by its ID.
 */
@Component
public class OrganisationStore implements OrganisationDirectory {

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  OrganisationStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Returns the public details.
   *
   * @return the details, or empty without organisation
   */
  @Override
  public Optional<PublicOrganisation> current() {
    return stored().map(StoredOrganisation::details);
  }

  /**
   * Tells whether the organisation exists.
   *
   * @return {@code true} if created
   */
  boolean present() {
    return mongo.exists(
        Query.query(where("_id").is(OrganisationCollections.ID)),
        OrganisationCollections.ORGANISATION);
  }

  /**
   * Reads the whole stored organisation.
   *
   * @return the organisation, or empty without organisation
   */
  public Optional<StoredOrganisation> stored() {
    Document document =
        mongo.findById(
            OrganisationCollections.ID, Document.class, OrganisationCollections.ORGANISATION);
    return Optional.ofNullable(document).map(OrganisationStore::fromDocument);
  }

  /**
   * Reads the VAT rates with their periods (008 FR-012). Until an administrator stores rates, the
   * legal defaults apply with version 0.
   *
   * @return the rates with version and last change
   */
  public StoredVatRates vatRates() {
    Document document =
        mongo.findById(
            OrganisationCollections.VAT_RATES_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredVatRates(VatRateKind.LEGAL_DEFAULTS, 0L, null, null);
    }
    List<VatRateKind> kinds = new ArrayList<>();
    for (Document kind : document.getList("kinds", Document.class)) {
      List<VatRatePeriod> periods = new ArrayList<>();
      for (Document period : kind.getList("periods", Document.class)) {
        String until = period.getString("validUntil");
        periods.add(
            new VatRatePeriod(
                period.getString("rate"),
                LocalDate.parse(period.getString("validFrom")),
                until == null ? null : LocalDate.parse(until)));
      }
      kinds.add(
          new VatRateKind(
              kind.getString("label"),
              kind.getString("note"),
              kind.getBoolean("preselected", false),
              List.copyOf(periods)));
    }
    return new StoredVatRates(
        List.copyOf(kinds),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the check limits: the highest share of the clearance costs (013 FR-010) and the range of
   * the clearance work in sum 1 (014 FR-012). Until an administrator changes them, the defaults of
   * 15 % and 7.5 to 30 % apply with version 0; documents from before 014 get the default range.
   *
   * @return the share with version and last change
   */
  public StoredSumLimits sumLimits() {
    Document document =
        mongo.findById(
            OrganisationCollections.SUM_LIMITS_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredSumLimits(
          ClearanceLimitValidation.DEFAULT_PERCENT,
          ClearanceLimitValidation.DEFAULT_HARVEST_MIN_PERCENT,
          ClearanceLimitValidation.DEFAULT_HARVEST_MAX_PERCENT,
          ClearanceLimitValidation.DEFAULT_VERSION_VALID_FROM_MONTHS,
          ClearanceLimitValidation.DEFAULT_TRACTOR_VALUE_LIMIT,
          ClearanceLimitValidation.DEFAULT_MAX_POSITIONS,
          ClearanceLimitValidation.DEFAULT_FIRST_MANDATE_NUMBER,
          0L,
          null,
          null);
    }
    String low = document.getString("harvestClearanceMinPercent");
    String high = document.getString("harvestClearanceMaxPercent");
    Number months = document.get("versionValidFromMonths", Number.class);
    String tractor = document.getString("tractorValueLimit");
    Number positions = document.get("maxPositions", Number.class);
    Number first = document.get("firstMandateNumber", Number.class);
    return new StoredSumLimits(
        document.getString("clearanceMaxPercent"),
        low == null ? ClearanceLimitValidation.DEFAULT_HARVEST_MIN_PERCENT : low,
        high == null ? ClearanceLimitValidation.DEFAULT_HARVEST_MAX_PERCENT : high,
        months == null
            ? ClearanceLimitValidation.DEFAULT_VERSION_VALID_FROM_MONTHS
            : months.intValue(),
        tractor == null ? ClearanceLimitValidation.DEFAULT_TRACTOR_VALUE_LIMIT : tractor,
        positions == null ? ClearanceLimitValidation.DEFAULT_MAX_POSITIONS : positions.intValue(),
        first == null ? ClearanceLimitValidation.DEFAULT_FIRST_MANDATE_NUMBER : first.intValue(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the letterhead of the insurance certificate (021 FR-011, FR-018). Until an administrator
   * changes it, the defaults apply with version 0.
   *
   * @return the letterhead with version and last change
   */
  public StoredLetterhead letterhead() {
    Document document =
        mongo.findById(
            OrganisationCollections.LETTERHEAD_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredLetterhead(LetterheadValues.defaults(), 0L, null, null);
    }
    return new StoredLetterhead(
        new LetterheadValues(
            document.getString("website"),
            document.getString("managerName"),
            document.getString("officeAddress"),
            document.getString("officePhone"),
            document.getString("chairman"),
            document.getString("board"),
            document.getString("bankAccountHolder"),
            document.getString("bankIban"),
            document.getString("bankName"),
            document.getString("mutualityText"),
            document.getString("taxNoticeText"),
            document.getString("receiptText")),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads a logo (022 data-model.md: Logo). Without document version 0 applies.
   *
   * @param usage program or certificate
   * @return the logo with version and last change
   */
  public StoredLogo logo(LogoUsage usage) {
    Document document =
        mongo.findById(usage.documentId(), Document.class, OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredLogo(null, 0L, null, null);
    }
    String type = document.getString("type");
    org.bson.types.Binary content = document.get("content", org.bson.types.Binary.class);
    LogoImage image =
        type == null || content == null
            ? null
            : new LogoImage(
                LogoImage.Type.valueOf(type),
                content.getData(),
                document.getInteger("width"),
                document.getInteger("height"),
                document.getString("sha256"));
    return new StoredLogo(
        image,
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads only the checksum of a logo, without its content (022 FR-007; code review 022: the public
   * details and the revalidation must not load up to 2 MB per request).
   *
   * @param usage program or certificate
   * @return the SHA-256, or empty without logo
   */
  public Optional<String> logoChecksum(LogoUsage usage) {
    Query query = Query.query(where("_id").is(usage.documentId()));
    query.fields().include("sha256").include("type");
    Document document = mongo.findOne(query, Document.class, OrganisationCollections.ORGANISATION);
    if (document == null || document.getString("type") == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(document.getString("sha256"));
  }

  /**
   * Reads the maximum size of logos (022 FR-008). Until an administrator changes it, 1,000,000
   * bytes apply with version 0.
   *
   * @return the maximum size with version and last change
   */
  public StoredLogoSettings logoSettings() {
    Document document =
        mongo.findById(
            OrganisationCollections.LOGO_SETTINGS_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredLogoSettings(LogoSettingsValidation.DEFAULT_MAX_BYTES, 0L, null, null);
    }
    return new StoredLogoSettings(
        document.get("maxBytes", Number.class).longValue(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the switch of the import from the old system (024 FR-001). Until an administrator changes
   * it, the import is off with version 0.
   *
   * @return the switch with version and last change
   */
  public StoredLegacyImport legacyImport() {
    Document document =
        mongo.findById(
            OrganisationCollections.LEGACY_IMPORT_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredLegacyImport(false, 0L, null, null);
    }
    return new StoredLegacyImport(
        Boolean.TRUE.equals(document.getBoolean("enabled")),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the rules for single items with their periods (019 FR-014). Until an administrator
   * changes them, the default applies from 01.01.1900 with version 0.
   *
   * @return the rules with version and last change
   */
  public StoredSingleItemRules singleItemRules() {
    Document document =
        mongo.findById(
            OrganisationCollections.SINGLE_ITEM_RULES_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredSingleItemRules(SingleItemRulesPeriod.DEFAULTS, 0L, null, null);
    }
    List<SingleItemRulesPeriod> periods = new ArrayList<>();
    for (Document period : document.getList("periods", Document.class)) {
      String until = period.getString("validUntil");
      periods.add(
          new SingleItemRulesPeriod(
              LocalDate.parse(period.getString("validFrom")),
              until == null ? null : LocalDate.parse(until),
              new SingleItemRuleValues(
                  new BigDecimal(period.getString("valueLimit")),
                  new BigDecimal(period.getString("outsideSharePercent")),
                  new BigDecimal(period.getString("depreciationPercent")),
                  new BigDecimal(period.getString("floor")))));
    }
    return new StoredSingleItemRules(
        List.copyOf(periods),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the rule for the handover with its entries (033 FR-010). Until an administrator changes
   * it, 20 days apply from 01.01.1900 with version 0.
   *
   * @return the rule with version and last change
   */
  public StoredHandoverRules handoverRules() {
    Document document =
        mongo.findById(
            OrganisationCollections.HANDOVER_RULES_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredHandoverRules(HandoverRulesPeriod.DEFAULTS, 0L, null, null);
    }
    return new StoredHandoverRules(
        document.getList("periods", Document.class).stream()
            .map(period ->
                new HandoverRulesPeriod(
                    LocalDate.parse(period.getString("validFrom")), period.getInteger("days")))
            .toList(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the rule for the review of the insured sums with its entries (040 FR-010). Until an
   * administrator changes it, 3 years and 20 percent apply from 01.01.1900 with version 0.
   *
   * @return the rule with version and last change
   */
  public StoredSumReviewRules sumReviewRules() {
    Document document =
        mongo.findById(
            OrganisationCollections.REVIEW_RULES_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredSumReviewRules(SumReviewRulesPeriod.DEFAULTS, 0L, null, null);
    }
    return new StoredSumReviewRules(
        document.getList("periods", Document.class).stream()
            .map(period ->
                new SumReviewRulesPeriod(
                    LocalDate.parse(period.getString("validFrom")),
                    new SumReviewRule(
                        period.getInteger("years"),
                        period.getInteger("yearsAfterReview"),
                        period.getInteger("harvestDeviationPercent"))))
            .toList(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads the period for the termination by the acquirer with its entries (042 FR-018). Until an
   * administrator changes it, 1 month applies from 01.01.1900 with version 0.
   *
   * @return the rule with version and last change
   */
  public StoredAcquirerTerminationRules acquirerTerminationRules() {
    Document document =
        mongo.findById(
            OrganisationCollections.ACQUIRER_TERMINATION_RULES_ID,
            Document.class,
            OrganisationCollections.ORGANISATION);
    if (document == null) {
      return new StoredAcquirerTerminationRules(
          AcquirerTerminationRulesPeriod.DEFAULTS, 0L, null, null);
    }
    return new StoredAcquirerTerminationRules(
        document.getList("periods", Document.class).stream()
            .map(period ->
                new AcquirerTerminationRulesPeriod(
                    LocalDate.parse(period.getString("validFrom")), period.getInteger("months")))
            .toList(),
        document.get("version", Number.class).longValue(),
        document.getDate("lastChangedAt"),
        document.getString("lastChangedByName"));
  }

  /**
   * Maps the stored document.
   *
   * @param document the document
   * @return the organisation
   */
  static StoredOrganisation fromDocument(Document document) {
    Document contact = document.get("accessContact", Document.class);
    return new StoredOrganisation(
        new PublicOrganisation(
            document.getString("name"),
            document.getString("shortName"),
            new AccessContact(
                contact.getString("label"),
                optional(contact, "email"),
                optional(contact, "phone"))),
        document.get("version", Number.class).longValue(),
        document.getDate("createdAt"),
        document.getDate("lastChangedAt"),
        String.valueOf(document.get("lastChangedBy")),
        document.getString("lastChangedByName"));
  }

  /**
   * Reads an optional string.
   *
   * @param document the document
   * @param key the key
   * @return the value, or {@code null}
   */
  private static @Nullable String optional(Document document, String key) {
    return document.getString(key);
  }

  /**
   * The organisation with the details only administrators see (FR-009).
   *
   * @param details public details
   * @param version version for changes (FR-012)
   * @param createdAt time of creation
   * @param lastChangedAt time of the last change, or of creation
   * @param lastChangedBy account ID of the administrator of the last change
   * @param lastChangedByName user name of the administrator of the last change
   */
  public record StoredOrganisation(
      PublicOrganisation details,
      long version,
      Date createdAt,
      Date lastChangedAt,
      String lastChangedBy,
      String lastChangedByName) {}

  /**
   * The highest share of the clearance costs with version and last change (013 FR-010).
   *
   * @param clearanceMaxPercent the share in percent without trailing zeros, for example {@code 15}
   * @param harvestClearanceMinPercent lower bound of the clearance work in sum 1 (014), default 7.5
   * @param harvestClearanceMaxPercent upper bound of the clearance work in sum 1 (014), default 30
   * @param versionValidFromMonths months the valid-from date of a version may lie in the future
   *     (020 FR-019), default 12
   * @param tractorValueLimit limit of the line „Schlepper über …“ with two decimals (021 FR-017),
   *     default 50000.00
   * @param maxPositions most positions of a mandate (024), default 5000
   * @param firstMandateNumber first number of new mandates (024), default 30000
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredSumLimits(
      String clearanceMaxPercent,
      String harvestClearanceMinPercent,
      String harvestClearanceMaxPercent,
      int versionValidFromMonths,
      String tractorValueLimit,
      int maxPositions,
      int firstMandateNumber,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * A logo with version and last change (022 data-model.md: Logo).
   *
   * @param image the logo, or {@code null} before the first storage and after removal
   * @param version version for changes; 0 without document
   * @param lastChangedAt time of the last change, or {@code null} without document
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredLogo(
      @Nullable LogoImage image,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The maximum size of logos with version and last change (022 data-model.md: LogoSettings).
   *
   * @param maxBytes the maximum size in bytes; default 1,000,000
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredLogoSettings(
      long maxBytes,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The switch of the import from the old system with version and last change (024 data-model.md:
   * legacy_import).
   *
   * @param enabled whether an administrator switched the import on; off by default
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredLegacyImport(
      boolean enabled,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The letterhead with version and last change (021 FR-011).
   *
   * @param values the letterhead and texts
   * @param version version for changes; 0 while the defaults apply
   * @param lastChangedAt time of the last change, or {@code null} for the defaults
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredLetterhead(
      LetterheadValues values,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The rules for single items with version and last change (019 FR-014).
   *
   * @param periods the periods by first day, without gap from 01.01.1900, the last open
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredSingleItemRules(
      List<SingleItemRulesPeriod> periods,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The rule for the handover with version and last change (033 FR-010).
   *
   * @param periods the entries by first day, the first from 01.01.1900
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredHandoverRules(
      List<HandoverRulesPeriod> periods,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The rule for the review of the insured sums with version and last change (040 FR-010).
   *
   * @param periods the entries by first day, the first from 01.01.1900
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredSumReviewRules(
      List<SumReviewRulesPeriod> periods,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The period for the termination by the acquirer with version and last change (042 FR-018).
   *
   * @param periods the entries by first day, the first from 01.01.1900
   * @param version version for changes; 0 while the default applies
   * @param lastChangedAt time of the last change, or {@code null} for the default
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredAcquirerTerminationRules(
      List<AcquirerTerminationRulesPeriod> periods,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}

  /**
   * The VAT rates with version and last change (008 FR-012).
   *
   * @param kinds the kinds of rates in the order of the administrator, periods by first day
   * @param version version for changes; 0 while the legal defaults apply
   * @param lastChangedAt time of the last change, or {@code null} for the defaults
   * @param lastChangedByName user name of the administrator of the last change, or {@code null}
   */
  public record StoredVatRates(
      List<VatRateKind> kinds,
      long version,
      @Nullable Date lastChangedAt,
      @Nullable String lastChangedByName) {}
}
