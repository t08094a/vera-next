package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * What the transfer of mandates needs of them (049 research R1, R4): which there are, and the
 * change of the responsible trusted person. Checks no rights and records nothing; the package
 * {@code transfer} does both.
 */
@Component
public class TransferableMandates {

  /** Mandates read at once. */
  private static final int GROUP_SIZE = 50;

  private static final Logger LOG = LoggerFactory.getLogger(TransferableMandates.class);

  private final MandateRepository mandates;
  private final ContentProtection protection;

  /**
   * Creates the component.
   *
   * @param mandates the mandates
   * @param protection decryption of the content
   */
  TransferableMandates(MandateRepository mandates, ContentProtection protection) {
    this.mandates = mandates;
    this.protection = protection;
  }

  /** Where the insurance of a mandate stands, as in the list of the mandates (001 FR-065). */
  public enum State {
    /** It runs. */
    RUNNING,
    /** It is terminated and still runs this year. */
    TERMINATED,
    /** It ended in a former year. */
    ARCHIVED
  }

  /**
   * A mandate in the selection. {@link #toString()} names no contents.
   *
   * @param id the public ID
   * @param number the number
   * @param policyholderName the name; {@code null} if not asked for or not readable
   * @param state where its insurance stands
   * @param openVersion whether a version of it is open
   */
  public record Candidate(
      String id, int number, @Nullable String policyholderName, State state, boolean openVersion) {

    @Override
    public String toString() {
      return "Candidate[id=" + id + "]";
    }
  }

  /**
   * A mandate about to change hands, without its contents.
   *
   * @param id the public ID
   * @param number the number
   * @param openVersion whether a version of it is open
   * @param dataKey the wrapped data key, for the change log
   */
  public record Head(String id, int number, boolean openVersion, WrappedDataKey dataKey) {}

  /**
   * All mandates of a trusted person by number, neither deleted nor restricted ones.
   *
   * @param owner the trusted person
   * @param withNames whether to decrypt the names; without it no content is decrypted
   * @param now the current time
   * @return the mandates
   */
  public List<Candidate> candidates(UserId owner, boolean withNames, Instant now) {
    List<Candidate> found = new ArrayList<>();
    int last = 0;
    List<MandateDocument> group;
    do {
      group =
          mandates.after(
              owner, ListedStatus.ALL, EffectiveStatus.firstDayOfYear(now), last, GROUP_SIZE);
      for (MandateDocument mandate : group) {
        last = mandate.mandateNumber();
        found.add(
            new Candidate(
                mandate.id(),
                last,
                withNames ? name(mandate) : null,
                state(mandate, now),
                mandate.openVersion() != null));
      }
    } while (group.size() == GROUP_SIZE);
    return List.copyOf(found);
  }

  /**
   * Mandates of a trusted person by ID.
   *
   * @param owner the trusted person
   * @param ids the public IDs
   * @return those that are hers and neither deleted nor restricted, by number
   */
  public List<Head> heads(UserId owner, Collection<String> ids) {
    return mandates.ownedBy(owner, ids).stream()
        .map(mandate ->
            new Head(
                mandate.id(),
                mandate.mandateNumber(),
                mandate.openVersion() != null,
                mandate.dataKey()))
        .toList();
  }

  /**
   * Counts the mandates of a trusted person, neither deleted nor restricted ones.
   *
   * @param owner the trusted person
   * @return the number
   */
  public long count(UserId owner) {
    return mandates.countOf(owner);
  }

  /**
   * Makes another trusted person responsible, in the transaction that read the mandates. Everything
   * else stays: number, contents, versions and files belong to the mandate (049 FR-010).
   *
   * @param move from whom to whom
   * @param ids the mandates
   * @param now the time of the change
   * @throws IllegalStateException if one of them can no longer change hands; the transaction must
   *     roll back
   */
  public void move(Move move, Collection<String> ids, Instant now) {
    long moved = mandates.changeOwner(move, ids, now);
    if (moved != ids.size()) {
      throw new IllegalStateException("Only " + moved + " of " + ids.size() + " mandates moved");
    }
  }

  /**
   * From whom to whom mandates go.
   *
   * @param from the former trusted person
   * @param to the new trusted person
   * @param withOpenVersion whether mandates with an open version may go too (049 FR-015)
   */
  public record Move(UserId from, UserId to, boolean withOpenVersion) {}

  /**
   * Where the insurance of a mandate stands.
   *
   * @param mandate the mandate
   * @param now the current time
   * @return the state
   */
  private static State state(MandateDocument mandate, Instant now) {
    if (EffectiveStatus.of(mandate, now) == MandateStatus.ARCHIVED) {
      return State.ARCHIVED;
    }
    return mandate.termination() == null ? State.RUNNING : State.TERMINATED;
  }

  /**
   * The name of the policyholder. A mandate that cannot be decrypted stays selectable by its
   * number; its failure could quote content, so only its type is logged.
   *
   * @param mandate the mandate
   * @return the name, or {@code null} if unreadable
   */
  private @Nullable String name(MandateDocument mandate) {
    try {
      return protection.decrypt(mandate).content().policyholder().displayName();
    } catch (DataAccessException | MongoException databaseFailure) {
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      LOG.warn(
          "transfer_mandate_unreadable mandate={} cause={}",
          mandate.id(),
          unreadable.getClass().getSimpleName());
      return null;
    }
  }
}
