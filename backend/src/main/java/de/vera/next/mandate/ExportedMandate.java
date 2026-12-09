package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * An exported mandate, already reduced to the fields of the kind of export (005 FR-003 to FR-006,
 * FR-021, FR-022; contracts/modules.md).
 *
 * @param mandateNumber the mandate number
 * @param status {@code ACTIVE}, {@code TERMINATED} or {@code ARCHIVED} (effective status)
 * @param restricted whether restricted after 004 FR-010
 * @param reduced whether the fields without retention duty are deleted after 004 FR-003
 * @param values field path to value as text (amounts with two decimals, dates {@code YYYY-MM-DD},
 *     booleans {@code true}/{@code false}); only fields of the kind, never deleted ones. Keys are
 *     the field paths of the mandate (e.g. {@code policyholder.name}, {@code
 *     insuredSums.livestock}), plus {@code insuredSums.total} (total insured sum), {@code
 *     termination.kind}, {@code termination.endsOn}, {@code termination.receivedOn} and, only for a
 *     full export, {@code documentsHandedOverOn}
 * @param owner the responsible trusted person, only for {@link ExportKind#FULL}
 * @param history the changes, oldest first, only fields of the kind
 */
public record ExportedMandate(
    int mandateNumber,
    String status,
    boolean restricted,
    boolean reduced,
    Map<String, String> values,
    @Nullable UserId owner,
    List<ExportedChange> history) {

  /**
   * Copies the collections.
   *
   * @param mandateNumber the mandate number
   * @param status the status
   * @param restricted whether restricted
   * @param reduced whether reduced
   * @param values the values
   * @param owner the trusted person
   * @param history the changes
   */
  public ExportedMandate {
    values = Map.copyOf(values);
    history = List.copyOf(history);
  }

  /**
   * Hides the values.
   *
   * @return the mandate number and the counts only
   */
  @Override
  public String toString() {
    return "ExportedMandate["
        + mandateNumber
        + ", "
        + values.size()
        + " values, "
        + history.size()
        + " changes]";
  }
}
