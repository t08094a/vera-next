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
 *     the field paths of the mandate (e.g. {@code policyholder.company}, {@code
 *     insuredSums.livestock}), plus {@code insuredSums.total} (total insured sum), {@code
 *     termination.kind}, {@code termination.endsOn}, {@code termination.receivedOn} and, only for a
 *     full export, {@code documentsHandedOverOn} and {@code positions.<id>.template}, the title of
 *     the template of a position (037)
 * @param owner the responsible trusted person, only for {@link ExportKind#FULL}
 * @param history the changes, oldest first, only fields of the kind
 * @param draft whether the values are the draft of a version 1 that was never closed; only in a
 *     full export (020 FR-015)
 * @param versions the closed versions of the insurance certificate, oldest first (020 FR-015)
 */
public record ExportedMandate(
    int mandateNumber,
    String status,
    boolean restricted,
    boolean reduced,
    Map<String, String> values,
    @Nullable UserId owner,
    List<ExportedChange> history,
    boolean draft,
    List<ExportedVersion> versions) {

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
    versions = List.copyOf(versions);
  }

  /**
   * Creates an exported mandate without versions.
   *
   * @param mandateNumber the mandate number
   * @param status the status
   * @param restricted whether restricted
   * @param reduced whether reduced
   * @param values the values
   * @param owner the trusted person
   * @param history the changes
   */
  public ExportedMandate(
      int mandateNumber,
      String status,
      boolean restricted,
      boolean reduced,
      Map<String, String> values,
      @Nullable UserId owner,
      List<ExportedChange> history) {
    this(mandateNumber, status, restricted, reduced, values, owner, history, false, List.of());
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
