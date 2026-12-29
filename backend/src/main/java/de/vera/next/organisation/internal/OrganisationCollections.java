package de.vera.next.organisation.internal;

/** Names of the collections and the fixed document ID of the module (006 data-model.md). */
public final class OrganisationCollections {

  /** The one organisation document. */
  public static final String ORGANISATION = "organisation";

  /** Append-only change history with TTL. */
  public static final String HISTORY = "organisation_history";

  /** Fixed ID of the organisation document; enforces at most one organisation (FR-001). */
  public static final String ID = "organisation";

  /**
   * Fixed ID of the document with the VAT rates in the collection {@link #ORGANISATION} (008
   * research R9); kept there so that the database role needs no new collection.
   */
  public static final String VAT_RATES_ID = "vat_rates";

  /**
   * Fixed ID of the document with the highest share of the clearance costs in the collection {@link
   * #ORGANISATION} (013 research R3).
   */
  public static final String SUM_LIMITS_ID = "sum_limits";

  /** ID of the letterhead of the insurance certificate in {@link #ORGANISATION} (021 FR-011). */
  public static final String LETTERHEAD_ID = "letterhead";

  /** ID of the document with the rules for single items (019 FR-014), absent until a change. */
  public static final String SINGLE_ITEM_RULES_ID = "single_item_rules";

  /** ID of the document with the rule for the handover (033 FR-010), absent until a change. */
  public static final String HANDOVER_RULES_ID = "handover_rules";

  /** ID of the document with the rule for the review of the insured sums (040 FR-010). */
  public static final String REVIEW_RULES_ID = "review_rules";

  /**
   * ID of the document with the period for the termination by the acquirer (042 FR-018), absent
   * until a change.
   */
  public static final String ACQUIRER_TERMINATION_RULES_ID = "acquirer_termination_rules";

  /** ID of the document with the frequently asked questions (038), absent until a change. */
  public static final String FAQ_ID = "faq";

  /** ID of the document with the licence number (043 FR-020), absent until a change. */
  public static final String LICENCE_ID = "licence";

  /** ID of the document with the maximum size of logos (022 FR-008), absent until a change. */
  public static final String LOGO_SETTINGS_ID = "logo_settings";

  /** ID of the switch of the import from the old system (024 FR-001), absent until a change. */
  public static final String LEGACY_IMPORT_ID = "legacy_import";

  /** Which version of the organisation each administrator has reviewed (plan R-19). */
  public static final String REVIEWS = "organisation_reviews";

  /** Utility class. */
  private OrganisationCollections() {}
}
