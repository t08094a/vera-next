package de.vera.next.organisation.internal;

/** Names of the collections and the fixed document ID of the module (006 data-model.md). */
public final class OrganisationCollections {

  /** The one organisation document. */
  public static final String ORGANISATION = "organisation";

  /** Append-only change history with TTL. */
  public static final String HISTORY = "organisation_history";

  /** Fixed ID of the organisation document; enforces at most one organisation (FR-001). */
  public static final String ID = "organisation";

  /** Which version of the organisation each administrator has reviewed (plan R-19). */
  public static final String REVIEWS = "organisation_reviews";

  /** Utility class. */
  private OrganisationCollections() {}
}
