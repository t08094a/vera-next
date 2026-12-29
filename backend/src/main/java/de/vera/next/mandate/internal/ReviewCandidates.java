package de.vera.next.mandate.internal;

import com.mongodb.MongoException;
import de.vera.next.mandate.internal.MandateVersionStore.VersionClosing;
import de.vera.next.mandate.internal.MandateVersionStore.VersionSnapshot;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.util.function.SingletonSupplier;

/**
 * Reads own mandates for the review of the insured sums and stores a review without a change (040
 * research R5, R6). The only part of the review that knows database and keys.
 *
 * <p>Every query filters by the responsible trusted person and never returns restricted or deleted
 * mandates (FR-011). A mandate that cannot be decrypted is counted, not hidden; the log names only
 * its ID.
 */
@Component
public class ReviewCandidates {

  /** Mandates read at once. */
  static final int GROUP_SIZE = 50;

  private static final Logger LOG = LoggerFactory.getLogger(ReviewCandidates.class);

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final MandateRepository mandates;
  private final MandateVersionStore versions;
  private final ContentProtection protection;
  private final MandateService service;

  /**
   * Creates the component.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param protection decryption of the content
   * @param service recorded reads and changes of one mandate
   */
  ReviewCandidates(
      MandateRepository mandates,
      MandateVersionStore versions,
      ContentProtection protection,
      MandateService service) {
    this.mandates = mandates;
    this.versions = versions;
    this.protection = protection;
    this.service = service;
  }

  /**
   * Checks all own mandates that are not archived, by ascending number.
   *
   * @param <T> what the check returns
   * @param owner the trusted person
   * @param now the current time
   * @param check returns a value for the mandates to be selected
   * @return the values and the number of mandates that cannot be read
   */
  public <T> Selection<T> select(
      UserId owner, Instant now, Function<ReviewCandidate, Optional<T>> check) {
    LocalDate firstDayOfYear = EffectiveStatus.firstDayOfYear(now);
    List<T> selected = new ArrayList<>();
    int unreadable = 0;
    int last = 0;
    List<MandateDocument> group;
    do {
      group = mandates.after(owner, ListedStatus.RUNNING, firstDayOfYear, last, GROUP_SIZE);
      Map<String, VersionClosing> closings =
          versions.lastClosings(group.stream().map(MandateDocument::id).toList());
      for (MandateDocument mandate : group) {
        last = mandate.mandateNumber();
        ReviewCandidate candidate = candidate(mandate, closings.get(mandate.id()), now);
        if (!add(candidate, check, selected)) {
          unreadable++;
        }
      }
    } while (group.size() == GROUP_SIZE);
    return new Selection<>(List.copyOf(selected), unreadable);
  }

  /**
   * Opens one own mandate; counted and recorded like the page of the mandate (FR-012, FR-013).
   *
   * @param id the public ID
   * @return the mandate
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   */
  public ReviewCandidate open(String id) {
    MandateView view = service.readOwn(id);
    return candidate(view.document(), view.asOf());
  }

  /**
   * Stores a review without a change today (FR-007, FR-008).
   *
   * @param id the public ID
   * @param version the version the review is based on
   * @param check returns the checked note for the stored mandate, or throws
   * @return the mandate with the day of the review
   * @throws de.vera.next.shared.ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or
   *     from the check
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView confirm(String id, long version, Function<ReviewCandidate, String> check) {
    return service.confirmReview(
        id, version, (current, now) -> check.apply(candidate(current, now)));
  }

  /**
   * Checks a mandate and adds the value, if any.
   *
   * @param <T> what the check returns
   * @param candidate the mandate
   * @param check returns a value for a mandate to be selected
   * @param selected takes the value
   * @return false if the mandate cannot be read
   */
  private static <T> boolean add(
      ReviewCandidate candidate, Function<ReviewCandidate, Optional<T>> check, List<T> selected) {
    try {
      check.apply(candidate).ifPresent(selected::add);
      return true;
    } catch (DataAccessException | MongoException databaseFailure) {
      // The database fails for every mandate, so the request ends like any other.
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      // Any other failure concerns this mandate only: wrong key, damaged or unknown content. Its
      // message could quote content, so only the type is logged.
      LOG.warn(
          "sum_review_mandate_unreadable mandate={} cause={}",
          candidate.id(),
          unreadable.getClass().getSimpleName());
      return false;
    }
  }

  /**
   * Builds the candidate of one stored mandate.
   *
   * @param mandate the stored mandate
   * @param now the current time
   * @return the candidate
   */
  private ReviewCandidate candidate(MandateDocument mandate, Instant now) {
    return candidate(mandate, versions.lastClosings(List.of(mandate.id())).get(mandate.id()), now);
  }

  /**
   * Builds the candidate of a stored mandate; decrypts nothing yet.
   *
   * @param mandate the stored mandate
   * @param closing the closing of its last version, null without one
   * @param now the current time
   * @return the candidate
   */
  private ReviewCandidate candidate(
      MandateDocument mandate, @Nullable VersionClosing closing, Instant now) {
    OpenVersion open = mandate.openVersion();
    SingletonSupplier<MandateContent> current =
        SingletonSupplier.of(() -> protection.decrypt(mandate).content());
    return new ReviewCandidate(
        mandate.id(),
        mandate.mandateNumber(),
        EffectiveStatus.of(mandate, now) == MandateStatus.ACTIVE && mandate.termination() == null,
        closing == null ? null : LocalDate.ofInstant(closing.closedAt(), BERLIN),
        mandate.sumsReviewedOn(),
        open == null ? null : open.number(),
        current::obtain,
        // Without an open version the content of the mandate is the last closed version (020).
        () ->
            open == null || closing == null
                ? current.obtain()
                : snapshot(mandate, closing.number()));
  }

  /**
   * Decrypts the snapshot of a closed version.
   *
   * @param mandate the stored mandate
   * @param number the number of the version
   * @return its content
   */
  private MandateContent snapshot(MandateDocument mandate, int number) {
    try (Stream<VersionSnapshot> snapshots = versions.snapshots(mandate.id(), List.of(number))) {
      VersionSnapshot snapshot =
          snapshots
              .findFirst()
              .orElseThrow(() -> new IllegalStateException("Version removed meanwhile"));
      return protection
          .decryptVersion(snapshot.content().getData(), mandate.dataKey(), mandate.id(), number)
          .content();
    }
  }

  /**
   * The selected values.
   *
   * @param <T> what the check returned
   * @param selected the values by ascending mandate number
   * @param unreadable the number of mandates that cannot be read
   */
  public record Selection<T>(List<T> selected, int unreadable) {}
}
