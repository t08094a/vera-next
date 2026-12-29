package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.mandate.internal.MandateVersionStore.VersionHead;
import de.vera.next.mandate.internal.MandateVersionStore.VersionSnapshot;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * Reads own mandates with the states of their insurance certificate for the search (026 research
 * R2, R4). The only part of the search that knows database and keys.
 *
 * <p>Every query filters by the responsible trusted person and never returns restricted or deleted
 * mandates (FR-007, FR-014). A mandate that cannot be decrypted is reported, not shown; the log
 * names only its ID (FR-013).
 */
@Component
public class SearchMandates {

  /**
   * Mandates read at once. Their versions are loaded and decrypted only when it is their turn, so
   * besides these ten a search holds only the versions of one mandate in memory (024, T037).
   */
  static final int GROUP_SIZE = 10;

  private static final Logger LOG = LoggerFactory.getLogger(SearchMandates.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final MandateRepository mandates;
  private final MandateVersionStore versions;
  private final ContentProtection protection;

  /**
   * Creates the component.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param protection decryption of the content
   */
  SearchMandates(
      MandateRepository mandates, MandateVersionStore versions, ContentProtection protection) {
    this.mandates = mandates;
    this.versions = versions;
    this.protection = protection;
  }

  /**
   * Reads the next own mandates by number and passes them on one after the other.
   *
   * @param scope whose mandates and which states
   * @param afterNumber the last number read, 0 at the start
   * @param visitor takes the mandates and may stop the reading
   * @return the number to go on from, or null after the last mandate or when stopped
   */
  public @Nullable Integer next(Scope scope, int afterNumber, Visitor visitor) {
    List<MandateDocument> found =
        mandates.after(
            scope.owner(),
            scope.includeArchived() ? ListedStatus.ALL : ListedStatus.RUNNING,
            EffectiveStatus.firstDayOfYear(scope.now()),
            afterNumber,
            GROUP_SIZE);
    boolean finished = found.isEmpty() || visitAll(found, scope, visitor);
    return finished && found.size() == GROUP_SIZE ? found.getLast().mandateNumber() : null;
  }

  /**
   * Reads one own mandate.
   *
   * @param scope whose mandate and whether all closed versions are read; an archived one is always
   *     found
   * @param mandateId the mandate
   * @param openedVersion the closed version that is searched; it and all later ones are read. Null
   *     for the state of the mandate page
   * @param visitor takes the mandate and may stop the reading
   * @return false if it is not an own one or does not exist
   * @throws ResourceNotAccessibleException if the mandate lacks the opened version
   */
  public boolean one(
      Scope scope, String mandateId, @Nullable Integer openedVersion, Visitor visitor) {
    Optional<MandateDocument> found = mandates.findOwn(scope.owner(), mandateId);
    if (found.isEmpty()) {
      return false;
    }
    if (openedVersion != null && found.get().isLifted(openedVersion)) {
      // A lifted version of 0,00 € has no positions and is no state of the mandate (045 FR-013).
      return true;
    }
    List<VersionHead> closed = versions.heads(List.of(found.get()));
    if (openedVersion != null
        && closed.stream().noneMatch(head -> head.number() == openedVersion)) {
      throw new ResourceNotAccessibleException();
    }
    if (visitor.proceed()) {
      visit(found.get(), needed(closed, scope, openedVersion), scope.now(), visitor);
    }
    return true;
  }

  /**
   * Decrypts mandates one after the other with the versions the search needs.
   *
   * @param found the stored mandates
   * @param scope which states are needed
   * @param visitor takes the mandates and may stop the reading
   * @return false if the visitor stopped
   */
  private boolean visitAll(List<MandateDocument> found, Scope scope, Visitor visitor) {
    Map<String, List<VersionHead>> closed =
        versions.heads(found).stream().collect(Collectors.groupingBy(VersionHead::mandateId));
    for (MandateDocument mandate : found) {
      if (!visitor.proceed()) {
        return false;
      }
      List<VersionHead> heads = needed(closed.getOrDefault(mandate.id(), List.of()), scope, null);
      if (!visit(mandate, heads, scope.now(), visitor)) {
        return false;
      }
    }
    return true;
  }

  /**
   * Decrypts a mandate and passes it on, or reports it as unreadable.
   *
   * @param mandate the stored mandate
   * @param closed the heads of the needed versions by descending number
   * @param now the current time
   * @param visitor takes the mandate and may stop the reading
   * @return false if the visitor stopped
   */
  private boolean visit(
      MandateDocument mandate, List<VersionHead> closed, Instant now, Visitor visitor) {
    Optional<SearchableMandate> readable;
    try {
      readable = decrypt(mandate, closed, now, visitor);
    } catch (DataAccessException | MongoException databaseFailure) {
      // The database fails for every mandate, so the search ends like any other request.
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      // Any other failure concerns this mandate only: wrong key, damaged or unknown content. Its
      // message could quote content, so only the type is logged.
      LOG.warn(
          "position_search_mandate_unreadable mandate={} cause={}",
          mandate.id(),
          unreadable.getClass().getSimpleName());
      visitor.unreadable();
      return true;
    }
    readable.ifPresent(visitor::visit);
    return readable.isPresent();
  }

  /**
   * The closed versions that a search needs: all, or those from the one valid today and the opened
   * one on. The later ones are needed for the marks of the hits.
   *
   * @param closed the heads by descending number
   * @param scope whether all are needed, and the current time
   * @param openedVersion the opened version, if any
   * @return the needed heads by descending number
   */
  private static List<VersionHead> needed(
      List<VersionHead> closed, Scope scope, @Nullable Integer openedVersion) {
    if (scope.allVersions()) {
      return closed;
    }
    LocalDate today = LocalDate.ofInstant(scope.now(), BERLIN);
    List<VersionHead> result = new ArrayList<>();
    for (VersionHead head : closed) {
      result.add(head);
      boolean opened = openedVersion == null || head.number() <= openedVersion;
      if (opened && !head.validFrom().isAfter(today)) {
        break;
      }
    }
    return result;
  }

  /**
   * Decrypts a mandate and its needed versions.
   *
   * @param mandate the stored mandate
   * @param closed the heads of the needed versions by descending number
   * @param now the current time
   * @param visitor may stop before each version
   * @return the mandate, empty if the visitor stopped
   */
  private Optional<SearchableMandate> decrypt(
      MandateDocument mandate, List<VersionHead> closed, Instant now, Visitor visitor) {
    MandateContent current = protection.decrypt(mandate).content();
    // A mandate without any version cannot occur after the start (020 research R8); it counts as
    // draft, so nothing uninsured looks insured.
    boolean draft = mandate.openVersion() != null || closed.isEmpty();
    List<ClosedVersion> versionsOfMandate = new ArrayList<>();
    List<VersionHead> stored = closed;
    if (!draft) {
      // Without an open version the content of the mandate is the latest closed version (020).
      versionsOfMandate.add(closedVersion(closed.getFirst(), current));
      stored = closed.subList(1, closed.size());
    }
    if (!stored.isEmpty() && !addStored(mandate, stored, versionsOfMandate, visitor)) {
      return Optional.empty();
    }
    return Optional.of(
        new SearchableMandate(
            mandate.id(),
            mandate.mandateNumber(),
            EffectiveStatus.of(mandate, now) == MandateStatus.ARCHIVED,
            mandate.termination(),
            draft ? current : null,
            List.copyOf(versionsOfMandate)));
  }

  /**
   * Decrypts stored versions of a mandate while they are read.
   *
   * @param mandate the stored mandate
   * @param heads the versions by descending number, at least one
   * @param target takes the decrypted versions
   * @param visitor may stop before each version
   * @return false if the visitor stopped
   */
  private boolean addStored(
      MandateDocument mandate,
      List<VersionHead> heads,
      List<ClosedVersion> target,
      Visitor visitor) {
    try (Stream<VersionSnapshot> snapshots =
        versions.snapshots(mandate.id(), heads.stream().map(VersionHead::number).toList())) {
      Iterator<VersionSnapshot> next = snapshots.iterator();
      for (VersionHead head : heads) {
        if (!visitor.proceed()) {
          return false;
        }
        VersionSnapshot snapshot = next.hasNext() ? next.next() : null;
        if (snapshot == null || snapshot.number() != head.number()) {
          throw new IllegalStateException("Version removed meanwhile");
        }
        target.add(
            closedVersion(
                head,
                protection
                    .decryptVersion(
                        snapshot.content().getData(),
                        mandate.dataKey(),
                        mandate.id(),
                        head.number())
                    .content()));
      }
    }
    return true;
  }

  /**
   * A closed version with its content.
   *
   * @param head number and date
   * @param content the content
   * @return the version
   */
  private static ClosedVersion closedVersion(VersionHead head, MandateContent content) {
    return new ClosedVersion(head.number(), head.validFrom(), content);
  }

  /**
   * Whose mandates are read and which of their states.
   *
   * @param owner the trusted person
   * @param includeArchived whether archived mandates are read too
   * @param allVersions whether all closed versions are read; otherwise only those from the one
   *     valid today on
   * @param now the current time
   */
  public record Scope(UserId owner, boolean includeArchived, boolean allVersions, Instant now) {}

  /** Takes the mandates one after the other, so only one is decrypted in memory at a time. */
  public interface Visitor {

    /**
     * Asked before each mandate and each closed version is decrypted.
     *
     * @return false to stop, for example after the time limit
     */
    boolean proceed();

    /**
     * Takes a mandate.
     *
     * @param mandate the decrypted mandate
     */
    void visit(SearchableMandate mandate);

    /** Notes that a mandate could not be read. */
    void unreadable();
  }

  /**
   * A decrypted mandate with the states of its insurance certificate.
   *
   * @param id the ID
   * @param number the mandate number
   * @param archived whether it is effectively archived
   * @param termination the termination, if any
   * @param draft the content of the open version, or null without one
   * @param closed the read closed versions by descending number; without draft the first one is the
   *     state of the mandate page
   */
  public record SearchableMandate(
      String id,
      int number,
      boolean archived,
      @Nullable Termination termination,
      @Nullable MandateContent draft,
      List<ClosedVersion> closed) {

    /**
     * Hides the content.
     *
     * @return the ID only
     */
    @Override
    public String toString() {
      return "SearchableMandate[id=" + id + "]";
    }
  }

  /**
   * A decrypted closed version.
   *
   * @param number the number
   * @param validFrom from when it applies
   * @param content its content
   */
  public record ClosedVersion(int number, LocalDate validFrom, MandateContent content) {

    /**
     * Hides the content.
     *
     * @return the number only
     */
    @Override
    public String toString() {
      return "ClosedVersion[number=" + number + "]";
    }
  }
}
