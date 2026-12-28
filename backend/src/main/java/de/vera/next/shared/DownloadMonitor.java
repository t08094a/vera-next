package de.vera.next.shared;

/**
 * Receives the result of every scheduled download, so operators see a source that no longer answers
 * (035 FR-002). The downloads end without an error in that case; only the result tells.
 *
 * <p>Implemented by module {@code monitoring}. Carries fixed names only, never content.
 */
public interface DownloadMonitor {

  /** What is downloaded. */
  enum Source {
    /** Bank sort code directory of the Bundesbank (007). */
    BANK_DIRECTORY,
    /** Yields from Destatis GENESIS-Online (014). */
    REFERENCE_YIELDS,
    /** Prices from the LfL-Preistelegramm (014). */
    REFERENCE_PRICES
  }

  /** How an attempt ended. */
  enum Outcome {
    /** New values were stored. */
    ADOPTED,
    /** The source answered and offers nothing new. */
    UNCHANGED,
    /** The source offered something that failed the checks. */
    REJECTED,
    /** The source did not answer. */
    UNREACHABLE,
    /** The attempt broke off for another reason, for example the database. */
    FAILED,
    /** The download is switched on, but its access token is missing. */
    NOT_CONFIGURED
  }

  /**
   * Counts a finished attempt; never throws.
   *
   * @param source what was downloaded
   * @param outcome how the attempt ended
   */
  void finished(Source source, Outcome outcome);
}
