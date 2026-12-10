package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.AccessContact;
import de.vera.next.organisation.PublicOrganisation;
import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.organisation.internal.OrganisationStore.StoredVatRates;
import de.vera.next.organisation.internal.VatRate;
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
   * Builds the answer with the VAT rates (008 contracts/openapi.yaml: VatRates).
   *
   * @param rates the rates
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
              return item;
            })
            .toList());
    return view;
  }

  /**
   * Builds the answer for administrators with version and last change (AdminVatRates).
   *
   * @param stored the rates
   * @return the answer
   */
  static Map<String, Object> adminVatRates(StoredVatRates stored) {
    Map<String, Object> view = vatRates(stored.rates());
    view.put("version", stored.version());
    if (stored.lastChangedAt() != null) {
      view.put("lastChangedAt", stored.lastChangedAt().toInstant().toString());
      view.put("lastChangedBy", stored.lastChangedByName());
    }
    return view;
  }
}
