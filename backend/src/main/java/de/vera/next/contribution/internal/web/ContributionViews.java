package de.vera.next.contribution.internal.web;

import de.vera.next.contribution.internal.CollectionDates;
import de.vera.next.contribution.internal.CollectionResult;
import de.vera.next.contribution.internal.CollectionResult.ListEntry;
import de.vera.next.contribution.internal.CollectionResult.RaisedEntry;
import de.vera.next.contribution.internal.ContributionAmount;
import de.vera.next.contribution.internal.ContributionRuns.Run;
import de.vera.next.contribution.internal.ContributionService.Overview;
import de.vera.next.contribution.internal.ContributionService.Preview;
import de.vera.next.contribution.internal.ContributionService.YearOption;
import de.vera.next.contribution.internal.ContributionSettings;
import de.vera.next.contribution.internal.Creditor;
import de.vera.next.contribution.internal.DatedPeriod;
import de.vera.next.contribution.internal.FiscalYear;
import de.vera.next.contribution.internal.FormatVersion;
import de.vera.next.contribution.internal.PremiumRate;
import de.vera.next.contribution.internal.ReductionCutoff;
import de.vera.next.contribution.internal.StoredSettings;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** JSON views of the contribution module (009, 027; contracts/openapi.yaml). */
final class ContributionViews {

  /** Utility class. */
  private ContributionViews() {}

  /**
   * View of the overview for a holder of the role „Lastschrift“; the IBAN of the creditor is
   * masked.
   *
   * @param overview the overview
   * @param remittanceExample the remittance text of an example mandate
   * @return the view
   */
  static Map<String, Object> overview(Overview overview, String remittanceExample) {
    StoredSettings stored = overview.settings();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("today", overview.today().toString());
    FiscalYear previous = overview.years().getLast().year();
    view.put("earliestReferenceDate", previous.start().toString());
    view.put("suggestedReferenceDate", previous.end().toString());
    view.put("earliestDueDate", CollectionDates.earliest(overview.today()).toString());
    view.put("latestDueDate", CollectionDates.latest(overview.today()).toString());
    Creditor creditor = stored.settings().creditor();
    view.put("creditor", creditor == null ? null : maskedCreditor(creditor));
    view.put("remittanceExample", remittanceExample);
    view.put("creditorNotice", notice(stored, overview.creditorNoticePending()));
    view.put("creditorChecked", overview.creditorChecked());
    List<Map<String, Object>> years = new ArrayList<>();
    for (YearOption option : overview.years()) {
      Map<String, Object> year = year(option.year());
      year.put("premiumRate", option.rate() == null ? null : rate(option.rate()));
      year.put("reductionCutoff", text(option.cutoffDate()));
      year.put("formatVersions", option.versions().stream().map(FormatVersion::code).toList());
      year.put("runs", option.runs().stream().map(ContributionViews::run).toList());
      years.add(year);
    }
    view.put("fiscalYears", years);
    return view;
  }

  /**
   * View of a preview with the list for invoices.
   *
   * @param preview the preview
   * @return the view
   */
  static Map<String, Object> preview(Preview preview) {
    CollectionResult collection = preview.collection();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("fiscalYear", year(preview.choice().year()));
    view.put("referenceDate", collection.referenceDate().toString());
    view.put("reductionCutoff", collection.cutoffDate().toString());
    view.put("premiumRate", rate(collection.rate()));
    view.put("formatVersion", preview.choice().version().code());
    view.put("dueDate", preview.choice().dueDate().toString());
    view.put("creditor", maskedCreditor(preview.creditor()));
    view.put("debitCount", collection.debits().size());
    view.put("debitSum", ContributionAmount.plain(collection.debitCents()));
    view.put("listCount", collection.list().size());
    view.put("listSum", ContributionAmount.plain(collection.listCents()));
    view.put("archivedCount", collection.archivedCount());
    view.put("changedNames", collection.changedNames());
    view.put("list", collection.list().stream().map(ContributionViews::entry).toList());
    view.put("raised", collection.raised().stream().map(ContributionViews::raised).toList());
    view.put("previousRuns", preview.previousRuns().stream().map(ContributionViews::run).toList());
    return view;
  }

  /**
   * Administrator view of the settings, with the full IBAN.
   *
   * @param stored the stored settings
   * @param noticePending whether the notice is open for this administrator
   * @return the view
   */
  static Map<String, Object> settings(StoredSettings stored, boolean noticePending) {
    ContributionSettings settings = stored.settings();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("version", stored.version());
    Creditor creditor = settings.creditor();
    if (creditor == null) {
      view.put("creditor", null);
    } else {
      Map<String, Object> full = new LinkedHashMap<>();
      full.put("id", creditor.id());
      full.put("name", creditor.name());
      full.put("iban", creditor.iban());
      full.put("bic", creditor.bic());
      view.put("creditor", full);
    }
    MonthDay start = settings.fiscalYearStart();
    view.put(
        "fiscalYearStart",
        String.format("%02d-%02d", start.getMonthValue(), start.getDayOfMonth()));
    view.put("remittance", settings.remittance());
    view.put(
        "premiumRates", settings.premiumRates().stream().map(ContributionViews::rate).toList());
    List<Map<String, Object>> formats = new ArrayList<>();
    for (FormatVersion version : FormatVersion.values()) {
      DatedPeriod period = settings.formatValidity().get(version);
      if (period != null) {
        Map<String, Object> format = period(period);
        format.put("code", version.code());
        formats.add(format);
      }
    }
    view.put("formatVersions", formats);
    view.put(
        "reductionCutoffs",
        settings.reductionCutoffs().stream().map(ContributionViews::cutoff).toList());
    view.put(
        "lastChangedAt", stored.lastChangedAt() == null ? null : stored.lastChangedAt().toString());
    view.put("lastChangedBy", stored.lastChangedByName());
    view.put("creditorNotice", notice(stored, noticePending));
    return view;
  }

  /**
   * View of the notice after a change of the creditor details.
   *
   * @param stored the stored settings
   * @param pending whether it is open for the person
   * @return the view, or {@code null} if nothing is open
   */
  private static @Nullable Map<String, Object> notice(StoredSettings stored, boolean pending) {
    if (!pending) {
      return null;
    }
    Map<String, Object> notice = new LinkedHashMap<>();
    notice.put("creditorVersion", stored.creditorVersion());
    notice.put(
        "changedAt",
        stored.creditorChangedAt() == null ? null : stored.creditorChangedAt().toString());
    notice.put("changedBy", stored.creditorChangedByName());
    Creditor before = stored.previousCreditor();
    Creditor after = stored.settings().creditor();
    notice.put("before", before == null ? null : maskedCreditor(before));
    notice.put("after", after == null ? null : maskedCreditor(after));
    return notice;
  }

  /**
   * View of a creditor with masked IBAN.
   *
   * @param creditor the creditor
   * @return the view
   */
  private static Map<String, Object> maskedCreditor(Creditor creditor) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("id", creditor.id());
    view.put("name", creditor.name());
    view.put("iban", creditor.maskedIban());
    view.put("bic", creditor.bic());
    return view;
  }

  /**
   * View of a fiscal year.
   *
   * @param year the fiscal year
   * @return start, end and label
   */
  private static Map<String, Object> year(FiscalYear year) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("start", year.start().toString());
    view.put("end", year.end().toString());
    view.put("label", year.label());
    return view;
  }

  /**
   * View of a premium rate.
   *
   * @param rate the rate
   * @return the view
   */
  private static Map<String, Object> rate(PremiumRate rate) {
    Map<String, Object> view = period(rate.period());
    view.put("perMille", rate.perMille());
    view.put("note", rate.note());
    return view;
  }

  /**
   * View of a period.
   *
   * @param period the period
   * @return first and last day
   */
  private static Map<String, Object> period(DatedPeriod period) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("validFrom", period.validFrom().toString());
    view.put("validUntil", period.validUntil() == null ? null : period.validUntil().toString());
    return view;
  }

  /**
   * View of a created file.
   *
   * @param run the record
   * @return the view without checksum details beyond the value
   */
  private static Map<String, Object> run(Run run) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("createdAt", run.createdAt().toString());
    view.put("createdBy", run.createdByName());
    view.put("formatVersion", run.formatVersion().code());
    view.put("dueDate", run.dueDate().toString());
    view.put("debitCount", run.debitCount());
    view.put("debitSum", ContributionAmount.plain(run.debitCents()));
    view.put("listCount", run.listCount());
    view.put("perMille", run.perMille());
    view.put("sha256", run.sha256());
    view.put("repeatConfirmed", run.repeatConfirmed());
    view.put("referenceDate", text(run.referenceDate()));
    view.put("reductionCutoff", text(run.cutoffDate()));
    view.put("raisedCount", run.raisedCount());
    view.put("archivedCount", run.archivedCount());
    return view;
  }

  /**
   * Writes an optional day.
   *
   * @param day the day, or {@code null}
   * @return the day as ISO date, or {@code null}
   */
  private static @Nullable String text(@Nullable LocalDate day) {
    return day == null ? null : day.toString();
  }

  /**
   * View of a list entry.
   *
   * @param entry the entry
   * @return the view
   */
  private static Map<String, Object> entry(ListEntry entry) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("mandateNumber", entry.mandateNumber());
    view.put("policyholder", entry.policyholder());
    view.put("street", entry.street());
    view.put("houseNumber", entry.houseNumber());
    view.put("postalCode", entry.postalCode());
    view.put("city", entry.city());
    view.put("totalInsuredSum", entry.totalInsuredSum().toPlainString());
    view.put("contributionBasis", entry.contributionBasis().toPlainString());
    view.put("contribution", ContributionAmount.plain(entry.cents()));
    view.put("reason", entry.reason().name());
    return view;
  }

  /**
   * View of a mandate with a higher contribution basis (027 FR-009).
   *
   * @param entry the entry
   * @return the view
   */
  private static Map<String, Object> raised(RaisedEntry entry) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("mandateNumber", entry.mandateNumber());
    view.put("policyholder", entry.policyholder());
    view.put("totalInsuredSum", entry.totalInsuredSum().toPlainString());
    view.put("contributionBasis", entry.contributionBasis().toPlainString());
    view.put("contribution", ContributionAmount.plain(entry.cents()));
    view.put("payment", entry.payment().name());
    return view;
  }

  /**
   * View of a cutoff for reductions (027 FR-006).
   *
   * @param cutoff the cutoff
   * @return the view, with {@code null} as day for the last day of the month
   */
  private static Map<String, Object> cutoff(ReductionCutoff cutoff) {
    Map<String, Object> view = period(cutoff.period());
    view.put("month", cutoff.month());
    view.put("day", cutoff.day());
    view.put("note", cutoff.note());
    return view;
  }
}
