package de.vera.next.contribution.internal;

/** Names of the collections of the contribution module (009 research R6). */
public final class ContributionCollections {

  /** The settings, one document {@value #SETTINGS_ID}. */
  public static final String SETTINGS = "contribution_settings";

  /** ID of the settings document. */
  public static final String SETTINGS_ID = "settings";

  /** Change history of the settings, append only. */
  public static final String HISTORY = "contribution_history";

  /** Per account the confirmed version of the creditor details. */
  public static final String REVIEWS = "contribution_reviews";

  /** Records of the created files, without contents. */
  public static final String RUNS = "contribution_runs";

  /** Constants only. */
  private ContributionCollections() {}
}
