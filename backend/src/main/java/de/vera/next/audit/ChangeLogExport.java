package de.vera.next.audit;

import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Reading of the change log with values: for an export, only for the module {@code mandate} (005
 * contracts/modules.md), and since 023 the history of the own details for the module {@code
 * trustedperson} (023 FR-009, FR-011). The caller hands in the data key of the subject. Without
 * values and key, the module {@code mandate} also asks which subjects have an entry of a kind
 * (033).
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

  /**
   * Returns the newest entries of a subject before a time, newest first, with decrypted values, for
   * a history read page by page (023 contracts/api.md).
   *
   * @param subjectId the subject ID
   * @param key the data key of the subject
   * @param before only entries strictly before this time, or {@code null} for the newest
   * @param limit the maximum number of entries
   * @return the entries
   */
  List<ChangeLogEntryValues> newest(
      String subjectId, WrappedDataKey key, @Nullable Instant before, int limit);

  /**
   * Tells which subjects have at least one entry with an action (033 FR-013); reads no values.
   *
   * @param action the action
   * @param subjectIds the subjects in question
   * @return those of them with such an entry
   */
  Set<String> subjectsWith(ChangeAction action, Collection<String> subjectIds);
}
