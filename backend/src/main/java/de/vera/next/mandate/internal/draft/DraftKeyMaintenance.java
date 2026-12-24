package de.vera.next.mandate.internal.draft;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Re-encrypts all drafts with new data keys after a compromised key (025 FR-015, research R2), one
 * after the other; a draft saved during the run is skipped and counted for a repetition.
 */
@Component
public class DraftKeyMaintenance {

  private static final Logger LOG = LoggerFactory.getLogger(DraftKeyMaintenance.class);

  private final DraftStore store;
  private final DraftProtection protection;

  /**
   * Creates the component.
   *
   * @param store the stored drafts
   * @param protection encryption of the drafts
   */
  DraftKeyMaintenance(DraftStore store, DraftProtection protection) {
    this.store = store;
    this.protection = protection;
  }

  /**
   * Re-encrypts every draft.
   *
   * @return the numbers of the run
   */
  public Result reencryptAll() {
    int done = 0;
    int skipped = 0;
    for (String id : store.allIds()) {
      try {
        Optional<DraftDocument> found = store.findById(id);
        if (found.isEmpty()) {
          continue;
        }
        DraftDocument before = found.get();
        if (store.replaceUnchanged(before, protection.reencrypt(before))) {
          done++;
        } else {
          LOG.warn("key_maintenance_draft_skipped draft={}", id);
          skipped++;
        }
      } catch (DataAccessException failure) {
        // Like a mandate: one failing draft is skipped and the run repeated (code review).
        LOG.warn(
            "key_maintenance_draft_skipped draft={} cause={}",
            id,
            failure.getClass().getSimpleName());
        skipped++;
      }
    }
    return new Result(done, skipped);
  }

  /**
   * Numbers of a run.
   *
   * @param drafts drafts re-encrypted
   * @param skipped drafts changed during the run and to be repeated
   */
  public record Result(int drafts, int skipped) {}
}
