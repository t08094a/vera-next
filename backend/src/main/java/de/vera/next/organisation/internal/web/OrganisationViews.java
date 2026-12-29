package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.LetterheadValues;
import de.vera.next.organisation.PublicOrganisation;
import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.internal.OrganisationStore.StoredAcquirerTerminationRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredHandoverRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredLetterhead;
import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.organisation.internal.OrganisationStore.StoredSingleItemRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredSumLimits;
import de.vera.next.organisation.internal.OrganisationStore.StoredSumReviewRules;
import de.vera.next.organisation.internal.OrganisationStore.StoredVatRates;
import de.vera.next.organisation.internal.VatRate;
import de.vera.next.organisation.internal.VatRateKind;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Answers of the endpoints (006 contracts/openapi.yaml: PublicOrganisation, AdminOrganisation). */
final class OrganisationViews {

  /** Utility class. */
  private OrganisationViews() {}

  /**
   * Builds the public answer: name, short name, contact; nothing else (FR-009, plan T-O6).
   *
   * @param organisation the organisation
   * @return the answer
   */
  static Map<String, Object> publicView(PublicOrganisation organisation) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("name", organisation.name());
    view.put("shortName", organisation.shortName());
    AccessContact contact = organisation.accessContact();
    Map<String, Object> contactView = new LinkedHashMap<>();
    contactView.put("label", contact.label());
    if (contact.email() != null) {
      contactView.put("email", contact.email());
    }
    if (contact.phone() != null) {
      contactView.put("phone", contact.phone());
    }
    view.put("accessContact", contactView);
    return view;
  }

  /**
   * Builds the answer for administrators with version and last change.
   *
   * @param organisation the organisation
   * @return the answer
   */
  static Map<String, Object> adminView(StoredOrganisation organisation) {
    Map<String, Object> view = publicView(organisation.details());
    view.put("version", organisation.version());
    view.put("createdAt", organisation.createdAt().toInstant().toString());
    view.put("lastChangedAt", organisation.lastChangedAt().toInstant().toString());
    view.put("lastChangedBy", organisation.lastChangedByName());
    return view;
  }

  /**
   * Builds the answer with the VAT rates of one day (008 contracts/openapi.yaml: VatRates).
   *
   * @param rates the rates that apply on the day
   * @return the answer
   */
  static Map<String, Object> vatRates(List<VatRate> rates) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "rates",
        rates.stream()
            .map(rate -> {
              Map<String, Object> item = new LinkedHashMap<>();
              item.put("rate", rate.rate());
              item.put("label", rate.label());
              if (rate.note() != null) {
                item.put("note", rate.note());
              }
              item.put("preselected", rate.preselected());
              item.put("validFrom", rate.validFrom().toString());
              if (rate.validUntil() != null) {
                item.put("validUntil", rate.validUntil().toString());
              }
              return item;
            })
            .toList());
    return view;
  }

  /**
   * Builds one kind of rates with its periods (AdminVatRates).
   *
   * @param kind the kind
   * @return the view
   */
  private static Map<String, Object> kind(VatRateKind kind) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("label", kind.label());
    if (kind.note() != null) {
      item.put("note", kind.note());
    }
    item.put("preselected", kind.preselected());
    item.put(
        "periods",
        kind.periods().stream()
            .map(period -> {
              Map<String, Object> view = new LinkedHashMap<>();
              view.put("rate", period.rate());
              view.put("validFrom", period.validFrom().toString());
              if (period.validUntil() != null) {
                view.put("validUntil", period.validUntil().toString());
              }
              return view;
            })
            .toList());
    return item;
  }

  /**
   * Builds the answer for administrators: all kinds with their periods, version and last change
   * (AdminVatRates).
   *
   * @param stored the rates
   * @return the answer
   */
  static Map<String, Object> adminVatRates(StoredVatRates stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("kinds", stored.kinds().stream().map(OrganisationViews::kind).toList());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer with the highest share of the clearance costs (SumLimits).
   *
   * @param stored the setting
   * @return the answer
   */
  static Map<String, Object> sumLimits(StoredSumLimits stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("clearanceMaxPercent", stored.clearanceMaxPercent());
    view.put("harvestClearanceMinPercent", stored.harvestClearanceMinPercent());
    view.put("harvestClearanceMaxPercent", stored.harvestClearanceMaxPercent());
    view.put("versionValidFromMonths", stored.versionValidFromMonths());
    view.put("tractorValueLimit", stored.tractorValueLimit());
    view.put("maxPositions", stored.maxPositions());
    view.put("firstMandateNumber", stored.firstMandateNumber());
    return view;
  }

  /**
   * Builds the answer with the letterhead for administrators (AdminLetterhead, 021).
   *
   * @param stored the letterhead
   * @return the answer
   */
  static Map<String, Object> adminLetterhead(StoredLetterhead stored) {
    LetterheadValues values = stored.values();
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("website", values.website());
    view.put("managerName", values.managerName());
    view.put("officeAddress", values.officeAddress());
    view.put("officePhone", values.officePhone());
    view.put("chairman", values.chairman());
    view.put("board", values.board());
    view.put("bankAccountHolder", values.bankAccountHolder());
    view.put("bankIban", values.bankIban());
    view.put("bankName", values.bankName());
    view.put("mutualityText", values.mutualityText());
    view.put("taxNoticeText", values.taxNoticeText());
    view.put("receiptText", values.receiptText());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer for administrators with version and last change (AdminSumLimits).
   *
   * @param stored the setting
   * @return the answer
   */
  static Map<String, Object> adminSumLimits(StoredSumLimits stored) {
    Map<String, Object> view = sumLimits(stored);
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer with one version of the rules for single items (SingleItemRules, 019).
   *
   * @param values the rules
   * @return the answer with amounts in two decimal places and percentages without trailing zeros
   */
  static Map<String, Object> singleItemRules(SingleItemRuleValues values) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("valueLimit", amount(values.valueLimit()));
    view.put("outsideSharePercent", percent(values.outsideSharePercent()));
    view.put("depreciationPercent", percent(values.depreciationPercent()));
    view.put("floor", amount(values.floor()));
    return view;
  }

  /**
   * Builds the answer for administrators with all periods, version and last change
   * (AdminSingleItemRules, 019).
   *
   * @param stored the rules
   * @return the answer
   */
  static Map<String, Object> adminSingleItemRules(StoredSingleItemRules stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "periods",
        stored.periods().stream()
            .map(period -> {
              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("validFrom", period.validFrom().toString());
              if (period.validUntil() != null) {
                entry.put("validUntil", period.validUntil().toString());
              }
              entry.putAll(singleItemRules(period.values()));
              return entry;
            })
            .toList());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer for administrators with all entries of the rule for the handover, version and
   * last change (AdminHandoverRules, 033).
   *
   * @param stored the rule
   * @return the answer
   */
  static Map<String, Object> adminHandoverRules(StoredHandoverRules stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "periods",
        stored.periods().stream()
            .map(period -> {
              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("validFrom", period.validFrom().toString());
              entry.put("days", period.days());
              return entry;
            })
            .toList());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer for administrators with all entries of the rule for the review of the insured
   * sums, version and last change (AdminSumReviewRules, 040).
   *
   * @param stored the rule
   * @return the answer
   */
  static Map<String, Object> adminSumReviewRules(StoredSumReviewRules stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "periods",
        stored.periods().stream()
            .map(period -> {
              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("validFrom", period.validFrom().toString());
              entry.put("years", period.rule().years());
              entry.put("yearsAfterReview", period.rule().yearsAfterReview());
              entry.put("harvestDeviationPercent", period.rule().harvestDeviationPercent());
              return entry;
            })
            .toList());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Builds the answer for administrators with all entries of the period for the termination by the
   * acquirer, version and last change (AdminAcquirerTerminationRules, 042).
   *
   * @param stored the rule
   * @return the answer
   */
  static Map<String, Object> adminAcquirerTerminationRules(StoredAcquirerTerminationRules stored) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "periods",
        stored.periods().stream()
            .map(period -> {
              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("validFrom", period.validFrom().toString());
              entry.put("months", period.months());
              return entry;
            })
            .toList());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }

  /**
   * Formats an amount in euro with two decimal places.
   *
   * @param amount the amount
   * @return for example {@code 50000.00}
   */
  private static String amount(BigDecimal amount) {
    return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }

  /**
   * Formats a percentage without trailing zeros.
   *
   * @param value the value
   * @return for example {@code 7.5} or {@code 10}
   */
  private static String percent(BigDecimal value) {
    return value.stripTrailingZeros().toPlainString();
  }
}
