package de.vera.next.mandate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Retention of mandates for the retention run only (spec 004; contracts/modules.md; research R3 to
 * R7). Never offered over HTTP; the changing methods run with the database role {@code
 * veraRetention} and inside the transaction of the caller.
 */
public interface MandateRetention {

  /**
   * Lists the mandates due today, without contents. A mandate due for complete deletion is not
   * listed for {@link DueRule#REDUCE} or {@link DueRule#RESTRICT}.
   *
   * @param today today in Europe/Berlin
   * @param restrictionEnabled whether restrictions are executed (FR-010a)
   * @return the due mandates, ordered by mandate number
   */
  List<DueMandate> findDue(LocalDate today, boolean restrictionEnabled);

  /**
   * Deletes the values without retention duty of an archived mandate from its content and from the
   * values of its change log (FR-003; research R5): the content is encrypted again with the same
   * data key, the handover date goes and the mark {@code retention.reducedAt} is set. Writes no
   * entry to the change log (FR-019). Runs inside the transaction of the caller.
   *
   * @param mandateId the mandate
   * @param version the version read by {@link #findDue}
   * @param now the time of the run
   * @return {@code false} if the mandate changed, is no longer archived or is already reduced
   */
  boolean reduce(String mandateId, long version, Instant now);

  /**
   * Restricts an archived mandate: from now on it counts as not existing for trusted persons
   * (FR-010; research R14). Only with the export of feature data (FR-010a). Runs inside the
   * transaction of the caller.
   *
   * @param mandateId the mandate
   * @param version the version read by {@link #findDue}
   * @param now the time of the run
   * @return {@code false} if the mandate changed, is no longer archived or is already restricted
   */
  boolean restrict(String mandateId, long version, Instant now);

  /**
   * Deletes an archived mandate completely: its content, data key and responsible person go, all
   * entries of its change log are removed, and a tombstone keeps only the mandate number with the
   * mark "deleted" (FR-006, FR-007; research R6). Runs inside the transaction of the caller.
   *
   * @param mandateId the mandate
   * @param version the version read by {@link #findDue}
   * @param now the time of the run
   * @return {@code false} if the mandate changed or is no longer archived; nothing is changed then
   */
  boolean erase(String mandateId, long version, Instant now);

  /**
   * Removes the change log left by an erroneous or objected mandate and reduces it to a tombstone
   * (FR-012; research R7). Runs inside the transaction of the caller.
   *
   * @param mandateId the mandate
   * @param version the version read by {@link #findDue}
   * @param now the time of the run
   * @return {@code false} if the mandate changed or is no residue any more
   */
  boolean eraseResidue(String mandateId, long version, Instant now);
}
