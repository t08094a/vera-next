package de.vera.next.catalog.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.catalog.internal.TemplateHistory.Action;
import de.vera.next.identity.AccountDirectory;
import de.vera.next.mandate.FreePositions;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.RandomIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/**
 * Decides on proposals (048 US2, FR-005 to FR-012).
 *
 * <p>Security assumptions: the filter chain lets only Geschäftsführer and administrators with both
 * factors call these operations; {@link Author#decider()} checks it once more. A decision, its
 * template, the assignment of the position, the history entry and the security event are stored
 * together or not at all; the first of two decisions counts (FR-010).
 */
@Service
@ConditionalOnWebApplication
public class ProposalDecisions {

  /** Conflict code for a proposal that is not open any more. */
  static final String PROPOSAL_DECIDED = "PROPOSAL_DECIDED";

  /** Proposals per page. */
  static final int PAGE_SIZE = 50;

  /** Highest page number; a technical limit. */
  private static final int MAX_PAGE = 100_000;

  /** Longest reason of a rejection (FR-008). */
  private static final int MAX_REASON = 500;

  /** Character types that are invisible, change the direction of writing or break lines. */
  private static final Set<Integer> INVISIBLE =
      Set.of(
          (int) Character.CONTROL,
          (int) Character.FORMAT,
          (int) Character.LINE_SEPARATOR,
          (int) Character.PARAGRAPH_SEPARATOR,
          (int) Character.SURROGATE,
          (int) Character.PRIVATE_USE,
          (int) Character.UNASSIGNED);

  private final ProposalStore proposals;
  private final AssignmentStore assignments;
  private final TemplateStore templates;
  private final NewTemplates additions;
  private final TemplateHistory history;
  private final TemplateRules rules;
  private final CatalogTransactions transactions;
  private final FreePositions positions;
  private final AccountDirectory accounts;
  private final TrustedPersonContact contacts;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param proposals the proposals
   * @param assignments the assigned positions
   * @param templates the templates
   * @param additions adds templates
   * @param history the history of the catalog
   * @param rules the rules for templates
   * @param transactions the transaction with daily limit and security event
   * @param positions tells whether the position still exists
   * @param accounts user names of accounts
   * @param contacts names of trusted persons
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // the parts of one decision
  ProposalDecisions(
      ProposalStore proposals,
      AssignmentStore assignments,
      TemplateStore templates,
      NewTemplates additions,
      TemplateHistory history,
      TemplateRules rules,
      CatalogTransactions transactions,
      FreePositions positions,
      AccountDirectory accounts,
      TrustedPersonContact contacts,
      Clock clock) {
    this.proposals = proposals;
    this.assignments = assignments;
    this.templates = templates;
    this.additions = additions;
    this.history = history;
    this.rules = rules;
    this.transactions = transactions;
    this.positions = positions;
    this.accounts = accounts;
    this.contacts = contacts;
    this.clock = clock;
  }

  /** Which proposals to list. */
  public enum Filter {
    /** Those that wait for a decision, oldest first. */
    OPEN,
    /** Those decided, newest first. */
    DECIDED
  }

  /**
   * A page of proposals.
   *
   * @param items the proposals
   * @param page the page, from 0
   * @param pageSize the size of a page
   * @param totalItems the number of all
   */
  public record Page(List<Map<String, Object>> items, int page, int pageSize, long totalItems) {}

  /**
   * Lists proposals of everybody with the names of those who proposed.
   *
   * @param filter which
   * @param page the page, from 0; one after the last shows the last
   * @return the page
   * @throws ValidationFailedException {@code OUT_OF_RANGE} at {@code page}
   */
  public Page list(Filter filter, int page) {
    Author.decider();
    if (page < 0 || page > MAX_PAGE) {
      throw invalid("page", "OUT_OF_RANGE");
    }
    boolean open = filter == Filter.OPEN;
    long total = proposals.count(open);
    int shown = (int) Math.min(page, Math.max(0, total - 1) / PAGE_SIZE);
    return new Page(views(proposals.page(open, shown, PAGE_SIZE)), shown, PAGE_SIZE, total);
  }

  /**
   * Counts the open proposals for the menu.
   *
   * @return the number
   */
  public long countOpen() {
    Author.decider();
    return proposals.count(true);
  }

  /**
   * Lists the templates a proposal or position can be assigned to.
   *
   * @return the valid templates by sum, group and title
   */
  public List<StoredTemplate> assignableTemplates() {
    Author.decider();
    return templates.all().stream().filter(StoredTemplate::active).toList();
  }

  /**
   * Accepts a proposal: creates a template and assigns the position to it (FR-006, FR-009).
   *
   * @param id the proposal
   * @param input the unchecked properties, changed or not
   * @return the decided proposal
   * @throws ResourceNotAccessibleException if there is no such proposal
   * @throws StateConflictException {@code PROPOSAL_DECIDED}
   * @throws ValidationFailedException with every field error, {@code DUPLICATE} at {@code title} or
   *     {@code TOO_MANY} at {@code templates}
   */
  public Map<String, Object> accept(String id, TemplateProperties input) {
    Author author = Author.decider();
    TemplateProperties properties = rules.check(input);
    Proposal proposal = open(id);
    Instant now = clock.instant();
    StoredTemplate created = NewTemplates.of(properties, null, now);
    transactions.run(
        author,
        now,
        details(Action.PROPOSAL_ACCEPTED),
        () -> {
          additions.add(List.of(created));
          decide(proposal, ProposalStatus.ACCEPTED, author, now, created, null);
          return history.write(author, now, Action.PROPOSAL_ACCEPTED, null, created);
        });
    return view(id);
  }

  /**
   * Answers a proposal with a template that exists already (FR-007, FR-009).
   *
   * @param id the proposal
   * @param templateId the template
   * @return the decided proposal
   * @throws ResourceNotAccessibleException if there is no such proposal
   * @throws StateConflictException {@code PROPOSAL_DECIDED}
   * @throws ValidationFailedException at {@code templateId}: {@code REQUIRED}, {@code UNKNOWN},
   *     also for a withdrawn one, or {@code SUM_MISMATCH}
   */
  public Map<String, Object> merge(String id, @Nullable String templateId) {
    Author author = Author.decider();
    // The input comes first as everywhere; the transaction reads the template again.
    templates.assignable(templateId);
    Proposal proposal = open(id);
    Instant now = clock.instant();
    transactions.run(
        author,
        now,
        details(Action.PROPOSAL_MERGED),
        () -> {
          StoredTemplate template = templates.assignable(templateId);
          if (!Objects.equals(
              template.properties().insuredSum(), proposal.properties().insuredSum())) {
            throw invalid("templateId", "SUM_MISMATCH");
          }
          decide(proposal, ProposalStatus.MERGED, author, now, template, null);
          return history.write(
              author, now, Action.PROPOSAL_MERGED, template.properties().title(), null);
        });
    return view(id);
  }

  /**
   * Refuses a proposal (FR-008).
   *
   * @param id the proposal
   * @param reason the reason, which the trusted person reads
   * @return the decided proposal
   * @throws ResourceNotAccessibleException if there is no such proposal
   * @throws StateConflictException {@code PROPOSAL_DECIDED}
   * @throws ValidationFailedException at {@code reason}: {@code REQUIRED}, {@code TOO_LONG} or
   *     {@code INVALID_CHARACTERS}
   */
  public Map<String, Object> reject(String id, @Nullable String reason) {
    Author author = Author.decider();
    String checked = checkedReason(reason);
    Proposal proposal = open(id);
    Instant now = clock.instant();
    transactions.run(
        author,
        now,
        details(Action.PROPOSAL_REJECTED),
        () -> {
          decide(proposal, ProposalStatus.REJECTED, author, now, null, checked);
          return history.write(author, now, Action.PROPOSAL_REJECTED, null, (Integer) null);
        });
    return view(id);
  }

  /**
   * Stores a decision and assigns the position, if it still exists without a template of its own in
   * the insured sum of the template; belongs to the running transaction.
   *
   * @param proposal the proposal
   * @param status the new state
   * @param author who decides
   * @param now the time
   * @param template the template, or {@code null} for a rejection
   * @param reason the reason of a rejection, else {@code null}
   */
  private void decide(
      Proposal proposal,
      ProposalStatus status,
      Author author,
      Instant now,
      @Nullable StoredTemplate template,
      @Nullable String reason) {
    String templateId = template == null ? null : template.id();
    if (!proposals.decide(
        proposal.id(), status, new Proposal.Decision(author.id(), now, templateId, reason))) {
      throw new StateConflictException(PROPOSAL_DECIDED);
    }
    if (template != null
        && positions.isFree(
            proposal.mandateId(),
            proposal.positionId(),
            Objects.requireNonNull(template.properties().insuredSum()))) {
      assignments.put(
          new AssignmentStore.Target(proposal.mandateId(), proposal.positionId()),
          template.id(),
          now);
    }
  }

  /**
   * Finds an open proposal; malformed and unknown IDs behave alike (FR-024).
   *
   * @param id the ID
   * @return the proposal
   */
  private Proposal open(String id) {
    Proposal found = find(id);
    if (found.status() != ProposalStatus.OPEN) {
      throw new StateConflictException(PROPOSAL_DECIDED);
    }
    return found;
  }

  /**
   * Finds a proposal.
   *
   * @param id the ID
   * @return the proposal
   */
  private Proposal find(String id) {
    if (!RandomIds.wellFormed(id)) {
      throw new ResourceNotAccessibleException();
    }
    return proposals.find(id).orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * The view of one proposal.
   *
   * @param id the ID
   * @return the fields for the answer
   */
  private Map<String, Object> view(String id) {
    return views(List.of(find(id))).getFirst();
  }

  /**
   * The views of proposals with the names of the trusted persons and the user names of those who
   * decided.
   *
   * @param found the proposals
   * @return the fields for the answers
   */
  private List<Map<String, Object>> views(List<Proposal> found) {
    Map<String, String> titles = OwnProposals.titles(templates, found);
    Map<UserId, String> proposers = new HashMap<>();
    Map<UserId, String> deciders =
        accounts.usernames(
            found.stream()
                .map(Proposal::decision)
                .filter(Objects::nonNull)
                .map(Proposal.Decision::by)
                .collect(Collectors.toSet()));
    Function<UserId, String> name = this::trustedPersonName;
    return found.stream()
        .map(proposal -> {
          Map<String, Object> view = ProposalFields.of(proposal, titles);
          view.put("proposedBy", proposers.computeIfAbsent(proposal.proposedBy(), name));
          if (proposal.decision() != null) {
            view.put("decidedBy", deciders.getOrDefault(proposal.decision().by(), "–"));
          }
          return view;
        })
        .toList();
  }

  /**
   * The name of a trusted person.
   *
   * @param id the account
   * @return the name, else the user name, else a dash for a deleted account
   */
  private String trustedPersonName(UserId id) {
    return contacts
        .contact(id)
        .map(TrustedPersonLine::name)
        .orElseGet(() -> accounts.usernames(Set.of(id)).getOrDefault(id, "–"));
  }

  /**
   * Checks the reason of a rejection.
   *
   * @param reason the input
   * @return the trimmed reason
   */
  private static String checkedReason(@Nullable String reason) {
    if (reason == null || reason.isBlank()) {
      throw invalid("reason", "REQUIRED");
    }
    if (reason.codePoints().anyMatch(c -> c != '\n' && INVISIBLE.contains(Character.getType(c)))) {
      throw invalid("reason", "INVALID_CHARACTERS");
    }
    String text = reason.strip();
    if (text.length() > MAX_REASON) {
      throw invalid("reason", "TOO_LONG");
    }
    return text;
  }

  /**
   * The details of the security event.
   *
   * @param action what was done
   * @return the details, without titles
   */
  private static Map<String, String> details(Action action) {
    return Map.of(SecurityEvent.DETAIL_ACTION, action.name());
  }

  /**
   * A refusal of one field.
   *
   * @param field the field
   * @param code the error code
   * @return the exception
   */
  private static ValidationFailedException invalid(String field, String code) {
    return new ValidationFailedException(List.of(new FieldError(field, code)));
  }
}
