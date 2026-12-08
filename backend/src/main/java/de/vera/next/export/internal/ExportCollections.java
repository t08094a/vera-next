package de.vera.next.export.internal;

/** Names and states of the collection of the export module (005 data-model.md: exports). */
final class ExportCollections {

  /** Export jobs. */
  static final String EXPORTS = "exports";

  /** Status of a job being created; at most one in the instance. */
  static final String RUNNING = "RUNNING";

  /** Status of a job whose file can be downloaded. */
  static final String READY = "READY";

  /** Status of a job that failed. */
  static final String FAILED = "FAILED";

  /** Status of a job whose file is gone. */
  static final String EXPIRED = "EXPIRED";

  /** Not instantiable. */
  private ExportCollections() {}
}
