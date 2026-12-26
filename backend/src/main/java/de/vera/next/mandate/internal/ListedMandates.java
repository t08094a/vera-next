package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Reads the own mandates for the list (028 research R1, R2). The only part of the list that knows
 * database and keys.
 *
 * <p>Every query filters by the responsible trusted person and never returns restricted or deleted
 * mandates (FR-015). Each mandate is decrypted, reduced to the values of the list and released.
 */
@Component
public class ListedMandates {

  /** Mandates read at once. */
  static final int GROUP_SIZE = 50;

  private static final Logger LOG = LoggerFactory.getLogger(ListedMandates.class);

  private final MandateRepository mandates;
  private final ContentProtection protection;

  /**
   * Creates the component.
   *
   * @param mandates the mandates
   * @param protection decryption of the content
   */
  ListedMandates(MandateRepository mandates, ContentProtection protection) {
    this.mandates = mandates;
    this.protection = protection;
  }

  /**
   * Reads all own mandates of a status by ascending number.
   *
   * @param owner the trusted person
   * @param status which mandates are read
   * @param now the current time
   * @return the readable mandates and the number of the others
   */
  public Result read(UserId owner, ListedStatus status, Instant now) {
    LocalDate firstDayOfYear = EffectiveStatus.firstDayOfYear(now);
    List<ListEntry> entries = new ArrayList<>();
    int unreadable = 0;
    int last = 0;
    List<MandateDocument> group;
    do {
      group = mandates.after(owner, status, firstDayOfYear, last, GROUP_SIZE);
      for (MandateDocument mandate : group) {
        last = mandate.mandateNumber();
        if (!add(mandate, now, entries)) {
          unreadable++;
        }
      }
    } while (group.size() == GROUP_SIZE);
    return new Result(List.copyOf(entries), unreadable);
  }

  /**
   * Decrypts a mandate and adds its entry.
   *
   * @param mandate the stored mandate
   * @param now the current time
   * @param entries takes the entry
   * @return false if the mandate cannot be read
   */
  private boolean add(MandateDocument mandate, Instant now, List<ListEntry> entries) {
    try {
      entries.add(ListEntry.of(mandate, protection.decrypt(mandate), now));
      return true;
    } catch (DataAccessException | MongoException databaseFailure) {
      // The database fails for every mandate, so the request ends like any other (FR-014).
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      // Any other failure concerns this mandate only: wrong key, damaged or unknown content. Its
      // message could quote content, so only the type is logged.
      LOG.warn(
          "mandate_list_mandate_unreadable mandate={} cause={}",
          mandate.id(),
          unreadable.getClass().getSimpleName());
      return false;
    }
  }

  /**
   * The read mandates.
   *
   * @param entries the readable ones by ascending number
   * @param unreadable the number of mandates that cannot be read
   */
  public record Result(List<ListEntry> entries, int unreadable) {}
}
