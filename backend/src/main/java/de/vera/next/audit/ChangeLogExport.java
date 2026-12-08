package de.vera.next.audit;

import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.List;

/**
 * Reading of the change log with values for an export, only for the module {@code mandate} (005
 * contracts/modules.md). The caller hands in the data key of the mandate.
 */
public interface ChangeLogExport {

  /**
   * Returns the entries of a subject up to a time, oldest first, with decrypted values.
   *
   * @param subjectId the mandate ID
   * @param key the data key of the mandate
   * @param until the last time to include
   * @return the entries
   */
  List<ChangeLogEntryValues> entries(String subjectId, WrappedDataKey key, Instant until);
}
