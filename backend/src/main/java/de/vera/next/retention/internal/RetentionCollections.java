package de.vera.next.retention.internal;

/** Names of the collections of the retention module (data-model.md 004). */
public final class RetentionCollections {

  /** Deletion holds; {@code _id} is the scope (data-model.md: deletion_holds). */
  public static final String HOLDS = "deletion_holds";

  /** Guard and state shared by web application and run (data-model.md: retention_state). */
  public static final String STATE = "retention_state";

  /** Observations of the run only; the web application has no access (retention_observations). */
  public static final String OBSERVATIONS = "retention_observations";

  /** Approvals of retention runs (data-model.md: retention_approvals). */
  public static final String APPROVALS = "retention_approvals";

  /** Records of the runs (data-model.md: retention_runs). */
  public static final String RUNS = "retention_runs";

  /** Deletion records (data-model.md: deletion_records). */
  public static final String RECORDS = "deletion_records";

  /** ID of the guard document in {@link #STATE}. */
  public static final String GUARD = "guard";

  /** ID of the hold for the whole instance. */
  public static final String INSTANCE_HOLD = "INSTANCE";

  /** Not instantiable. */
  private RetentionCollections() {}

  /**
   * Returns the ID of the hold for one mandate number.
   *
   * @param mandateNumber the mandate number
   * @return {@code M-} followed by the number
   */
  public static String mandateHold(int mandateNumber) {
    return "M-" + mandateNumber;
  }
}
