package de.vera.next.mandate.internal.search;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.DisplayOrder;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.SearchMandates;
import de.vera.next.mandate.internal.SearchMandates.ClosedVersion;
import de.vera.next.mandate.internal.SearchMandates.Scope;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import de.vera.next.mandate.internal.SearchMandates.Visitor;
import de.vera.next.mandate.internal.Termination;
import de.vera.next.mandate.internal.search.PositionMatcher.Match;
import de.vera.next.mandate.internal.search.SearchResult.Hit;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Search for positions of the own mandates (026; contracts/api.md). The caller passes the logged in
 * trusted person; only her mandates are ever read (FR-014).
 *
 * <p>The mandates are decrypted one after the other and compared in memory; nothing about them is
 * stored (FR-018). The read is recorded before anything is returned, without the term (FR-015).
 */
@Service
public class PositionSearch {

  /** Longest duration of a search; afterwards the hits found so far are returned (FR-013). */
  static final Duration MAX_DURATION = Duration.ofSeconds(15);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Format of a mandate ID: 128 bits in Base64url without padding. */
  private static final Pattern MANDATE_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

  private final SearchMandates mandates;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mandates reading of the mandates
   * @param limiter usage limits
   * @param events log of security events
   * @param clock time source
   */
  PositionSearch(
      SearchMandates mandates, UsageLimiter limiter, SecurityEventLog events, Clock clock) {
    this.mandates = mandates;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Counts a search towards the limit, before its body is read: refused and unreadable ones count
   * too, so they cannot flood the log (FR-017).
   *
   * @param account the logged in trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 60 searches in 10 minutes
   */
  public void count(UserId account) {
    limiter.consume(account, UsageKind.POSITION_SEARCH);
  }

  /**
   * Searches the positions of the own mandates or of one of them. The search is already counted.
   *
   * @param account the logged in trusted person
   * @param input the unchecked search
   * @return the hits, already recorded as read
   * @throws de.vera.next.shared.ValidationFailedException if the input is not allowed
   * @throws ResourceNotAccessibleException if the mandate is not an own one or lacks the version
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public SearchResult search(UserId account, Input input) {
    SearchRequest request =
        SearchRequest.of(
            input.query(),
            input.mandateId(),
            input.versionNumber(),
            input.includeArchived(),
            input.includeEarlierVersions());
    Instant started = clock.instant();
    Run run = new Run(request, started);
    Scope scope =
        new Scope(account, request.includeArchived(), request.includeEarlierVersions(), started);
    String mandateId = request.mandateId();
    List<String> shown;
    if (mandateId == null) {
      searchAll(scope, run);
      shown = run.hits.stream().map(Hit::mandateId).distinct().toList();
    } else {
      searchOne(scope, mandateId, run);
      shown = List.of(mandateId);
    }
    record(SecurityEventType.POSITION_SEARCHED, account, shown);
    return new SearchResult(run.total, run.complete, List.copyOf(run.hits));
  }

  /**
   * Searches all own mandates until the end or the time limit.
   *
   * @param scope whose mandates and which states
   * @param run the search
   */
  private void searchAll(Scope scope, Run run) {
    Integer after = 0;
    while (after != null) {
      after = mandates.next(scope, after, run);
    }
  }

  /**
   * Searches one own mandate; every other ID is answered and recorded alike (FR-014).
   *
   * @param scope whose mandate and which states
   * @param mandateId the ID as sent
   * @param run the search
   */
  private void searchOne(Scope scope, String mandateId, Run run) {
    boolean wellFormed = MANDATE_ID.matcher(mandateId).matches();
    if (!wellFormed || !mandates.one(scope, mandateId, run.request.versionNumber(), run)) {
      record(
          SecurityEventType.MANDATE_NOT_ACCESSIBLE,
          scope.owner(),
          wellFormed ? List.of(mandateId) : List.of());
      throw new ResourceNotAccessibleException();
    }
  }

  /**
   * Records an event.
   *
   * @param type the type
   * @param account the trusted person
   * @param mandateIds the mandates it names
   */
  private void record(SecurityEventType type, UserId account, List<String> mandateIds) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            type,
            account,
            sourceAddress(),
            CorrelationIds.current(),
            mandateIds,
            null));
  }

  /**
   * The source address of the current request.
   *
   * @return the address, or null outside of a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }

  /**
   * An unchecked search as sent (contracts/openapi.yaml: PositionSearchRequest).
   *
   * @param query the term
   * @param mandateId the mandate, null for all own ones
   * @param versionNumber the opened closed version of the mandate
   * @param includeArchived whether archived mandates are searched too
   * @param includeEarlierVersions whether older closed versions are searched too
   */
  public record Input(
      @Nullable String query,
      @Nullable String mandateId,
      @Nullable Integer versionNumber,
      @Nullable Boolean includeArchived,
      @Nullable Boolean includeEarlierVersions) {

    /**
     * Hides the term.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Input[]";
    }
  }

  /** One running search: collects the hits of the mandates it is given until the time limit. */
  private final class Run implements Visitor {

    private final SearchRequest request;
    private final PositionMatcher matcher;
    private final LocalDate today;
    private final Instant deadline;
    private final List<Hit> hits = new ArrayList<>();
    private int total;
    private boolean complete = true;

    /**
     * Starts a search.
     *
     * @param request the checked search
     * @param started when it starts
     */
    Run(SearchRequest request, Instant started) {
      this.request = request;
      this.matcher = new PositionMatcher(SearchText.words(request.query()));
      this.today = LocalDate.ofInstant(started, BERLIN);
      this.deadline = started.plus(MAX_DURATION);
    }

    /** Stops at the time limit; the hits so far are then incomplete (FR-013). */
    @Override
    public boolean proceed() {
      boolean inTime = clock.instant().isBefore(deadline);
      if (!inTime) {
        complete = false;
      }
      return inTime;
    }

    @Override
    public void unreadable() {
      complete = false;
    }

    /** Searches a mandate; the first state that matches counts for each position (FR-006). */
    @Override
    public void visit(SearchableMandate mandate) {
      Set<String> found = new HashSet<>();
      for (Source source : sources(mandate)) {
        Surroundings surroundings = new Surroundings(source.content());
        for (Position position : surroundings.ordered()) {
          if (found.contains(position.id())) {
            continue;
          }
          Optional<List<Match>> matches =
              matcher.match(position, surroundings.of(position, request.mandateId() == null));
          if (matches.isPresent()) {
            found.add(position.id());
            total++;
            if (hits.size() < SearchResult.MAX_HITS) {
              hits.add(hit(mandate, source, surroundings, position, matches.get()));
            }
          }
        }
      }
    }

    /**
     * The states to search in their order: the opened one, then closed versions, newest first
     * (research R4).
     *
     * @param mandate the mandate
     * @return the states
     * @throws ResourceNotAccessibleException if the opened version does not exist
     */
    private List<Source> sources(SearchableMandate mandate) {
      List<ClosedVersion> closed = mandate.closed();
      Integer opened = request.versionNumber();
      List<Source> sources = new ArrayList<>();
      if (opened != null) {
        ClosedVersion version =
            closed.stream()
                .filter(candidate -> candidate.number() == opened)
                .findFirst()
                .orElseThrow(ResourceNotAccessibleException::new);
        sources.add(new Source(version, version.content(), opened));
      } else if (mandate.draft() != null) {
        sources.add(new Source(null, mandate.draft(), null));
      } else {
        sources.add(new Source(closed.getFirst(), closed.getFirst().content(), null));
      }
      ClosedVersion first = sources.getFirst().version();
      ClosedVersion valid = HitState.validOn(closed.reversed(), today);
      for (ClosedVersion version : closed) {
        int number = version.number();
        if ((first != null && number == first.number()) || (opened != null && number > opened)) {
          continue;
        }
        // In all mandates nothing insured today may be missing (FR-006).
        boolean needed =
            request.mandateId() == null
                && (number == closed.getFirst().number()
                    || (valid != null && number == valid.number()));
        if (needed || request.includeEarlierVersions()) {
          sources.add(new Source(version, version.content(), number));
        }
      }
      return sources;
    }

    /**
     * Builds a hit.
     *
     * @param mandate the mandate
     * @param source the state the position was found in
     * @param surroundings groups and buildings of that state
     * @param position the position
     * @param matches where the term was found
     * @return the hit
     */
    private Hit hit(
        SearchableMandate mandate,
        Source source,
        Surroundings surroundings,
        Position position,
        List<Match> matches) {
      HitState state = HitState.of(mandate, source.version(), position.id(), today);
      Termination termination = mandate.termination();
      return new Hit(
          mandate.id(),
          mandate.number(),
          source.content().policyholder().displayName(),
          mandate.archived(),
          termination == null ? null : termination.kind().name(),
          termination == null ? null : termination.endsOn(),
          source.opens(),
          position.id(),
          position.title(),
          position.amount().toPlainString(),
          Integer.toString(position.quantity()),
          position.insuredSum(),
          surroundings.groupName(position),
          surroundings.shownBuildingName(position),
          matches,
          state.kind(),
          state.version(),
          state.date());
    }
  }

  /**
   * A state of a mandate that is searched.
   *
   * @param version the closed version, or null for the draft
   * @param content its content
   * @param opens the version a hit opens, or null for the mandate page
   */
  private record Source(
      @Nullable ClosedVersion version, MandateContent content, @Nullable Integer opens) {}

  /** Groups, buildings and order of the positions of one state. */
  private static final class Surroundings {

    private final MandateContent content;
    private final Map<String, PositionGroup> groups = new HashMap<>();
    private final Map<String, Integer> groupOrder = new HashMap<>();
    private final Map<String, String> buildings = new HashMap<>();

    /**
     * Reads the names of a state.
     *
     * @param content the state
     */
    Surroundings(MandateContent content) {
      this.content = content;
      for (PositionGroup group : DisplayOrder.sortedGroups(content.groups())) {
        groups.put(group.id(), group);
        groupOrder.put(group.id(), groupOrder.size());
      }
      for (Building building : content.buildings()) {
        buildings.put(building.id(), building.name());
      }
    }

    /**
     * The positions as on the mandate page: by sum, group and their own order; those without group
     * last (FR-008).
     *
     * @return the positions
     */
    List<Position> ordered() {
      return content.positions().stream()
          .sorted(
              Comparator.comparingInt((Position p) -> InsuredSums.FIELDS.indexOf(p.insuredSum()))
                  .thenComparingInt(p ->
                      p.groupId() == null
                          ? Integer.MAX_VALUE
                          : groupOrder.getOrDefault(p.groupId(), Integer.MAX_VALUE))
                  .thenComparing(DisplayOrder.POSITIONS))
          .toList();
    }

    /**
     * The names that narrow a search (FR-002).
     *
     * @param position the position
     * @param withPolicyholder whether the policyholder counts, in a search over all mandates
     * @return the names
     */
    List<String> of(Position position, boolean withPolicyholder) {
      List<String> names = new ArrayList<>();
      String group = groupName(position);
      if (group != null) {
        names.add(group);
      }
      String building = buildingName(position);
      if (building != null) {
        names.add(building);
      }
      if (withPolicyholder) {
        names.add(content.policyholder().displayName());
      }
      return names;
    }

    /**
     * The name of the group.
     *
     * @param position the position
     * @return the name, if it has a group
     */
    @Nullable String groupName(Position position) {
      PositionGroup group = position.groupId() == null ? null : groups.get(position.groupId());
      return group == null ? null : group.name();
    }

    /**
     * The name of the building as the mandate page shows it: only with several buildings (016
     * FR-010).
     *
     * @param position the position
     * @return the name, if shown
     */
    @Nullable String shownBuildingName(Position position) {
      return buildings.size() > 1 ? buildingName(position) : null;
    }

    /**
     * The name of the building.
     *
     * @param position the position
     * @return the name, if its group belongs to one
     */
    private @Nullable String buildingName(Position position) {
      PositionGroup group = position.groupId() == null ? null : groups.get(position.groupId());
      return group == null || group.buildingId() == null ? null : buildings.get(group.buildingId());
    }
  }
}
