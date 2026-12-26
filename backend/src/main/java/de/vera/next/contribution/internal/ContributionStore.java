package de.vera.next.contribution.internal;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads and builds the stored form of the settings (009 research R6). Read on every call, so a
 * change applies at once on all instances.
 */
@ConditionalOnWebApplication
@Component
public class ContributionStore {

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  ContributionStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Reads the settings.
   *
   * @return the stored settings, or the defaults with version 0
   */
  public StoredSettings stored() {
    Document document =
        mongo.findById(
            ContributionCollections.SETTINGS_ID, Document.class, ContributionCollections.SETTINGS);
    if (document == null) {
      return StoredSettings.initial();
    }
    ContributionSettings settings =
        new ContributionSettings(
            creditor(document.get("creditor", Document.class)),
            MonthDay.parse("--" + document.getString("fiscalYearStart")),
            document.getString("remittance"),
            rates(document.getList("premiumRates", Document.class)),
            formats(document.getList("formatVersions", Document.class)),
            cutoffs(document.getList("reductionCutoffs", Document.class)));
    return new StoredSettings(
        settings,
        document.get("version", Number.class).longValue(),
        instant(document.getDate("lastChangedAt")),
        document.getString("lastChangedByName"),
        document.get("creditorVersion", Number.class).longValue(),
        document.getString("creditorChangedBy"),
        document.getString("creditorChangedByName"),
        instant(document.getDate("creditorChangedAt")),
        creditor(document.get("previousCreditor", Document.class)));
  }

  /**
   * Builds the stored form of the settings without version and authors.
   *
   * @param settings the settings
   * @return the document fields
   */
  static Document document(ContributionSettings settings) {
    List<Document> rates = new ArrayList<>();
    for (PremiumRate rate : settings.premiumRates()) {
      Document document = period(rate.period()).append("perMille", rate.perMille());
      if (rate.note() != null) {
        document.append("note", rate.note());
      }
      rates.add(document);
    }
    List<Document> formats = new ArrayList<>();
    for (FormatVersion version : FormatVersion.values()) {
      DatedPeriod period = settings.formatValidity().get(version);
      if (period != null) {
        formats.add(period(period).append("code", version.code()));
      }
    }
    List<Document> cutoffs = new ArrayList<>();
    for (ReductionCutoff cutoff : settings.reductionCutoffs()) {
      Document document = period(cutoff.period()).append("month", cutoff.month());
      if (cutoff.day() != null) {
        document.append("day", cutoff.day());
      }
      if (cutoff.note() != null) {
        document.append("note", cutoff.note());
      }
      cutoffs.add(document);
    }
    MonthDay start = settings.fiscalYearStart();
    return new Document("creditor", creditorDocument(settings.creditor()))
        .append(
            "fiscalYearStart",
            String.format("%02d-%02d", start.getMonthValue(), start.getDayOfMonth()))
        .append("remittance", settings.remittance())
        .append("premiumRates", rates)
        .append("formatVersions", formats)
        .append("reductionCutoffs", cutoffs);
  }

  /**
   * Builds the stored form of a creditor.
   *
   * @param creditor the creditor, or {@code null}
   * @return the document, or {@code null}
   */
  static @Nullable Document creditorDocument(@Nullable Creditor creditor) {
    if (creditor == null) {
      return null;
    }
    Document document =
        new Document("id", creditor.id())
            .append("name", creditor.name())
            .append("iban", creditor.iban());
    if (creditor.bic() != null) {
      document.append("bic", creditor.bic());
    }
    return document;
  }

  /**
   * Builds the stored form of a period.
   *
   * @param period the period
   * @return days as {@code yyyy-MM-dd}, an open end without {@code validUntil}
   */
  private static Document period(DatedPeriod period) {
    Document document = new Document("validFrom", period.validFrom().toString());
    if (period.validUntil() != null) {
      document.append("validUntil", period.validUntil().toString());
    }
    return document;
  }

  /**
   * Reads a creditor.
   *
   * @param document the stored form, or {@code null}
   * @return the creditor, or {@code null}
   */
  private static @Nullable Creditor creditor(@Nullable Document document) {
    if (document == null) {
      return null;
    }
    return new Creditor(
        document.getString("id"),
        document.getString("name"),
        document.getString("iban"),
        document.getString("bic"));
  }

  /**
   * Reads the premium rates.
   *
   * @param documents the stored forms
   * @return the rates
   */
  private static List<PremiumRate> rates(List<Document> documents) {
    List<PremiumRate> rates = new ArrayList<>();
    for (Document document : documents) {
      rates.add(
          new PremiumRate(
              document.getString("perMille"), datedPeriod(document), document.getString("note")));
    }
    return rates;
  }

  /**
   * Reads the cutoffs for reductions; settings stored before 027 have none and keep the shipped one
   * (027 FR-007).
   *
   * @param documents the stored forms, or {@code null}
   * @return the cutoffs
   */
  private static List<ReductionCutoff> cutoffs(@Nullable List<Document> documents) {
    if (documents == null) {
      return List.of(ReductionCutoff.SHIPPED);
    }
    return documents.stream()
        .map(document ->
            new ReductionCutoff(
                document.getInteger("month"),
                document.getInteger("day"),
                datedPeriod(document),
                document.getString("note")))
        .toList();
  }

  /**
   * Reads the validity of the format versions; a version without entry keeps its shipped validity.
   *
   * @param documents the stored forms
   * @return the validity per version
   */
  private static Map<FormatVersion, DatedPeriod> formats(List<Document> documents) {
    Map<FormatVersion, DatedPeriod> validity = new EnumMap<>(FormatVersion.class);
    for (FormatVersion version : FormatVersion.values()) {
      validity.put(version, version.shipped());
    }
    for (Document document : documents) {
      FormatVersion.byCode(document.getString("code"))
          .ifPresent(version -> validity.put(version, datedPeriod(document)));
    }
    return validity;
  }

  /**
   * Reads a period.
   *
   * @param document the stored form
   * @return the period
   */
  private static DatedPeriod datedPeriod(Document document) {
    String until = document.getString("validUntil");
    return new DatedPeriod(
        LocalDate.parse(document.getString("validFrom")),
        until == null ? null : LocalDate.parse(until));
  }

  /**
   * Converts a stored time.
   *
   * @param date the stored time, or {@code null}
   * @return the instant, or {@code null}
   */
  private static java.time.@Nullable Instant instant(@Nullable Date date) {
    return date == null ? null : date.toInstant();
  }
}
