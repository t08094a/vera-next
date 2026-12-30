package de.vera.next.mandate.internal.transfer;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.vera.next.mandate.TransferReason;
import de.vera.next.mandate.internal.TransferableMandates;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * A transfer as the people concerned see it (contracts/openapi.yaml: MandateTransfer and
 * AbsenceTransfer). Never names a member (049 FR-008).
 *
 * @param id the ID
 * @param direction from the view of the logged in trusted person; missing for the staff
 * @param from name of the former trusted person
 * @param to name of the new trusted person
 * @param byStaff whether it was offered after an absence
 * @param reason why
 * @param status where it stands
 * @param offeredAt when it was offered
 * @param decidedAt when it was decided; {@code null} while open
 * @param mandateNumbers all offered mandates
 * @param keptBack what did not change hands although accepted
 */
public record TransferView(
    String id,
    @JsonInclude(JsonInclude.Include.NON_NULL) @Nullable Direction direction,
    String from,
    String to,
    boolean byStaff,
    TransferReason reason,
    TransferStatus status,
    Instant offeredAt,
    @Nullable Instant decidedAt,
    List<Integer> mandateNumbers,
    List<KeptBack> keptBack) {

  /**
   * Copies the lists.
   *
   * @param id the ID
   * @param direction the direction
   * @param from the former trusted person
   * @param to the new trusted person
   * @param byStaff offered after an absence
   * @param reason why
   * @param status where it stands
   * @param offeredAt when offered
   * @param decidedAt when decided
   * @param mandateNumbers the offered mandates
   * @param keptBack what stayed behind
   */
  public TransferView {
    mandateNumbers = List.copyOf(mandateNumbers);
    keptBack = List.copyOf(keptBack);
  }

  @Override
  public String toString() {
    return "TransferView[id=" + id + ", status=" + status + "]";
  }

  /** Whether mandates come or go. */
  public enum Direction {
    /** To the logged in trusted person. */
    INCOMING,
    /** Away from her. */
    OUTGOING
  }

  /**
   * A mandate that did not change hands.
   *
   * @param number the number
   * @param obstacle why
   */
  public record KeptBack(int number, Obstacle obstacle) {}

  /**
   * Somebody who can take over mandates.
   *
   * @param id the account
   * @param name the name
   * @param phone the phone number
   */
  public record Recipient(UUID id, String name, String phone) {

    @Override
    public String toString() {
      return "Recipient[id=" + id + "]";
    }
  }

  /**
   * The selection for an offer (contracts/openapi.yaml: TransferCandidates).
   *
   * @param mandates the mandates by number
   * @param recipients who can take them over, by name
   */
  public record Candidates(List<Candidate> mandates, List<Recipient> recipients) {

    /**
     * Copies the lists.
     *
     * @param mandates the mandates
     * @param recipients the people
     */
    public Candidates {
      mandates = List.copyOf(mandates);
      recipients = List.copyOf(recipients);
    }
  }

  /**
   * A mandate in the selection.
   *
   * @param id the public ID
   * @param number the number
   * @param policyholderName the name; {@code null} if unreadable or not for the reader
   * @param status where its insurance stands
   * @param obstacles why it cannot be offered, or what happens to it
   */
  public record Candidate(
      String id,
      int number,
      @Nullable String policyholderName,
      TransferableMandates.State status,
      List<Obstacle> obstacles) {

    /**
     * Copies the list.
     *
     * @param id the public ID
     * @param number the number
     * @param policyholderName the name
     * @param status the state
     * @param obstacles the obstacles
     */
    public Candidate {
      obstacles = List.copyOf(obstacles);
    }

    @Override
    public String toString() {
      return "Candidate[id=" + id + "]";
    }
  }

  /**
   * A locked account with mandates.
   *
   * @param id the account
   * @param name name or user name
   * @param mandateCount the number of its mandates
   */
  public record AbsentPerson(UUID id, String name, long mandateCount) {

    @Override
    public String toString() {
      return "AbsentPerson[id=" + id + "]";
    }
  }

  /**
   * What Geschäftsführer and administrator see (contracts/openapi.yaml: AbsenceTransfers).
   *
   * @param persons the locked accounts with mandates, by name
   * @param transfers their open transfers and all offered after an absence
   */
  public record Absences(List<AbsentPerson> persons, List<TransferView> transfers) {

    /**
     * Copies the lists.
     *
     * @param persons the locked accounts
     * @param transfers the transfers
     */
    public Absences {
      persons = List.copyOf(persons);
      transfers = List.copyOf(transfers);
    }
  }

  /**
   * Shows a transfer.
   *
   * @param transfer the transfer
   * @param direction the direction, or {@code null} for the staff
   * @param from name of the former trusted person
   * @param to name of the new trusted person
   * @return the view
   */
  static TransferView of(Transfer transfer, @Nullable Direction direction, String from, String to) {
    Transfer.Decision decision = transfer.decision();
    return new TransferView(
        transfer.id(),
        direction,
        from,
        to,
        transfer.offer().byStaff(),
        transfer.offer().reason(),
        transfer.status(),
        transfer.offer().at(),
        decision == null ? null : decision.at(),
        transfer.mandates().stream().map(Transfer.Item::number).toList(),
        decision == null
            ? List.of()
            : decision.keptBack().stream()
                .map(kept -> new KeptBack(kept.number(), kept.obstacle()))
                .toList());
  }
}
