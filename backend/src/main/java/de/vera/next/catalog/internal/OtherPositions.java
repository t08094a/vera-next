package de.vera.next.catalog.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.catalog.internal.TemplateHistory.Action;
import de.vera.next.mandate.FreePositions;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * Evaluates the positions without a template of all running mandates and assigns them to templates
 * (048 US3, US4; FR-013 to FR-024).
 *
 * <p>Security assumptions: only Geschäftsführer and administrators with both factors; {@link
 * Author#decider()} checks it besides the filter chain. The read is recorded before anything is
 * handed out (FR-023). Answers name neither mandates nor positions (FR-016), and requests refer to
 * rows only: the server evaluates again and assigns what is free at that moment (research R5). No
 * mandate changes (FR-018).
 */
@Service
@ConditionalOnWebApplication
public class OtherPositions {

  /** Most rows in one answer (FR-015); fixed, a technical limit. */
  static final int MAX_ROWS = 1000;

  /** Most rows of one assignment (FR-017); fixed, a technical limit. */
  static final int MAX_ASSIGNED_ROWS = 100;

  /** Longest key accepted; four times the longest title, as some characters are written out. */
  private static final int MAX_KEY = 800;

  /** Field of the rows in errors. */
  private static final String ROWS = "rows";

  /** Field of the template in errors. */
  private static final String TEMPLATE_ID = "templateId";

  private static final String REQUIRED = "REQUIRED";

  private static final String SUM_MISMATCH = "SUM_MISMATCH";

  private static final String NO_FREE_POSITIONS = "NO_FREE_POSITIONS";

  private final FreePositions positions;
  private final AssignmentStore assignments;
  private final TemplateStore templates;
  private final NewTemplates additions;
  private final TemplateHistory history;
  private final TemplateRules rules;
  private final CatalogTransactions transactions;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param positions the positions of all running mandates
   * @param assignments the assigned positions
   * @param templates the templates
   * @param additions adds templates
   * @param history the history of the catalog
   * @param rules the rules for templates
   * @param transactions the transaction with daily limit and security event
   * @param limiter the limit of evaluations
   * @param events the security events
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // the parts of one assignment
  OtherPositions(
      FreePositions positions,
      AssignmentStore assignments,
      TemplateStore templates,
      NewTemplates additions,
      TemplateHistory history,
      TemplateRules rules,
      CatalogTransactions transactions,
      UsageLimiter limiter,
      SecurityEventLog events,
      Clock clock) {
    this.positions = positions;
    this.assignments = assignments;
    this.templates = templates;
    this.additions = additions;
    this.history = history;
    this.rules = rules;
    this.transactions = transactions;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * The evaluation as shown.
   *
   * @param rows at most {@value #MAX_ROWS} rows
   * @param totalRows the number of all rows
   * @param mandates the number of mandates evaluated
   * @param unreadable the number of mandates that could not be read and are missing
   */
  public record Evaluation(
      List<Map<String, Object>> rows, int totalRows, int mandates, int unreadable) {}

  /**
   * Refers to a row of the evaluation; every value is unchecked.
   *
   * @param insuredSum the sum
   * @param group the group, or {@code null}
   * @param key the key of the title
   */
  public record RowKey(@Nullable String insuredSum, @Nullable String group, @Nullable String key) {

    /**
     * Hides the title.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "RowKey[redacted]";
    }
  }

  /**
   * Evaluates all running mandates.
   *
   * @param assigned whether to show the assigned positions; else the free ones
   * @return the rows
   */
  public Evaluation evaluate(boolean assigned) {
    Author author = Author.decider();
    limiter.consume(author.id(), UsageKind.OTHER_POSITIONS_READ);
    FreePositions.Reading reading = positions.read();
    List<TitleGroups.Row> rows = TitleGroups.of(entries(reading, assigned));
    List<TitleGroups.Row> shown = rows.subList(0, Math.min(rows.size(), MAX_ROWS));
    Map<String, String> titles =
        templates.titles(
            shown.stream()
                .map(row -> row.key().templateId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    events.record(
        CatalogTransactions.event(
            author,
            clock.instant(),
            SecurityEventType.OTHER_POSITIONS_READ,
            Map.of(SecurityEvent.DETAIL_COUNT, Integer.toString(reading.mandates())),
            List.of()));
    return new Evaluation(
        shown.stream().map(row -> view(row, titles)).toList(),
        rows.size(),
        reading.mandates(),
        reading.unreadable());
  }

  /**
   * Assigns the free positions of rows to a template that exists or is created with it.
   *
   * @param unchecked the rows, at most {@value #MAX_ASSIGNED_ROWS}, all of one sum
   * @param templateId the template, or {@code null} for a new one
   * @param template the unchecked properties of a new template, or {@code null}
   * @return the number of positions assigned
   * @throws ValidationFailedException at {@code rows}, {@code templateId} or {@code template.*}
   * @throws StateConflictException {@code NO_FREE_POSITIONS} if a row has none any more; then
   *     nothing is assigned
   */
  public int assign(
      @Nullable List<@Nullable RowKey> unchecked,
      @Nullable String templateId,
      @Nullable TemplateProperties template) {
    Author author = Author.decider();
    Set<TitleGroups.Key> rows = checkedRows(unchecked);
    if ((templateId == null) == (template == null)) {
      throw invalid(TEMPLATE_ID, templateId == null ? REQUIRED : "NOT_ALLOWED");
    }
    Instant now = clock.instant();
    StoredTemplate created =
        template == null ? null : NewTemplates.of(checked(template), null, now);
    requireSum(rows, created == null ? templates.assignable(templateId) : created);
    List<AssignmentStore.Target> targets = freePositions(author, rows);
    transactions.run(
        author,
        now,
        details(Action.POSITIONS_ASSIGNED, targets.size()),
        () -> {
          StoredTemplate target = created;
          if (target == null) {
            target = templates.assignable(templateId);
          } else {
            addTemplate(author, now, target);
          }
          try {
            assignments.insert(targets, target.id(), now);
          } catch (DuplicateKeyException atTheSameTime) {
            throw new StateConflictException(NO_FREE_POSITIONS);
          }
          return history.write(
              author, now, Action.POSITIONS_ASSIGNED, target.properties().title(), targets.size());
        });
    return targets.size();
  }

  /**
   * Removes the assignments of a row; its positions are free again.
   *
   * @param unchecked the row
   * @param templateId the template of the row
   * @return the number of assignments removed
   * @throws ValidationFailedException at {@code row} or {@code templateId}
   * @throws StateConflictException {@code NO_ASSIGNED_POSITIONS} if there are none any more
   */
  public int removeAssignments(@Nullable RowKey unchecked, @Nullable String templateId) {
    Author author = Author.decider();
    TitleGroups.Key row = checked(unchecked, "row");
    if (templateId == null) {
      throw invalid(TEMPLATE_ID, REQUIRED);
    }
    StoredTemplate template =
        templates.find(templateId).orElseThrow(() -> invalid(TEMPLATE_ID, "UNKNOWN"));
    limiter.consume(author.id(), UsageKind.OTHER_POSITIONS_READ);
    TitleGroups.Key wanted =
        new TitleGroups.Key(row.insuredSum(), row.group(), row.key(), templateId);
    List<String> assigned =
        entries(positions.read(), true).stream()
            .filter(entry -> TitleGroups.Key.of(entry).equals(wanted))
            .map(entry -> entry.found().positionId())
            .toList();
    if (assigned.isEmpty()) {
      throw new StateConflictException("NO_ASSIGNED_POSITIONS");
    }
    Instant now = clock.instant();
    transactions.run(
        author,
        now,
        details(Action.ASSIGNMENTS_REMOVED, assigned.size()),
        () -> {
          // Whoever changed one of them at the same time saw another state: nothing is removed.
          if (assignments.remove(assigned, templateId) != assigned.size()) {
            throw new StateConflictException("NO_ASSIGNED_POSITIONS");
          }
          return history.write(
              author,
              now,
              Action.ASSIGNMENTS_REMOVED,
              template.properties().title(),
              assigned.size());
        });
    return assigned.size();
  }

  /**
   * Stores the template created for an assignment with its own history entry and event; belongs to
   * the running transaction.
   *
   * @param author who assigns
   * @param now the time
   * @param created the template
   */
  private void addTemplate(Author author, Instant now, StoredTemplate created) {
    try {
      additions.add(List.of(created));
    } catch (ValidationFailedException refused) {
      throw inTemplate(refused);
    }
    transactions.alsoRecord(
        author,
        now,
        Map.of(SecurityEvent.DETAIL_ACTION, Action.CREATED.name()),
        history.write(author, now, Action.CREATED, null, created));
  }

  /**
   * Finds the free positions of rows.
   *
   * @param author who assigns
   * @param rows the rows
   * @return the positions
   * @throws StateConflictException if a row has none
   */
  private List<AssignmentStore.Target> freePositions(Author author, Set<TitleGroups.Key> rows) {
    limiter.consume(author.id(), UsageKind.OTHER_POSITIONS_READ);
    List<AssignmentStore.Target> targets = new ArrayList<>();
    Set<TitleGroups.Key> missing = new HashSet<>(rows);
    for (TitleGroups.Entry entry : entries(positions.read(), false)) {
      TitleGroups.Key key = TitleGroups.Key.of(entry);
      if (rows.contains(key)) {
        missing.remove(key);
        targets.add(
            new AssignmentStore.Target(entry.found().mandateId(), entry.found().positionId()));
      }
    }
    if (!missing.isEmpty()) {
      throw new StateConflictException(NO_FREE_POSITIONS);
    }
    return targets;
  }

  /**
   * Selects the free or the assigned positions.
   *
   * @param reading the positions without a template of their own
   * @param assigned whether to select the assigned ones
   * @return the positions, with their template if assigned
   */
  private List<TitleGroups.Entry> entries(FreePositions.Reading reading, boolean assigned) {
    Map<String, String> templateIds = assignments.all();
    return reading.positions().stream()
        .map(found -> new TitleGroups.Entry(found, templateIds.get(found.positionId())))
        .filter(entry -> (entry.templateId() != null) == assigned)
        .toList();
  }

  /**
   * Checks the rows of an assignment.
   *
   * @param unchecked the rows
   * @return the different rows
   */
  private static Set<TitleGroups.Key> checkedRows(@Nullable List<@Nullable RowKey> unchecked) {
    if (unchecked == null || unchecked.isEmpty()) {
      throw invalid(ROWS, REQUIRED);
    }
    if (unchecked.size() > MAX_ASSIGNED_ROWS) {
      throw invalid(ROWS, "TOO_MANY");
    }
    return unchecked.stream().map(row -> checked(row, ROWS)).collect(Collectors.toSet());
  }

  /**
   * Checks the form of a row; whether there is one is decided by the evaluation.
   *
   * @param row the row
   * @param field the field of the error
   * @return the key of a row of free positions
   */
  private static TitleGroups.Key checked(@Nullable RowKey row, String field) {
    if (row == null || row.insuredSum() == null || row.key() == null || row.key().isBlank()) {
      throw invalid(field, REQUIRED);
    }
    if (row.key().length() > MAX_KEY) {
      throw invalid(field, "TOO_LONG");
    }
    return new TitleGroups.Key(row.insuredSum(), row.group(), row.key(), null);
  }

  /**
   * Checks the properties of a new template.
   *
   * @param unchecked the input
   * @return the checked properties
   */
  private TemplateProperties checked(TemplateProperties unchecked) {
    try {
      return rules.check(unchecked);
    } catch (ValidationFailedException refused) {
      throw inTemplate(refused);
    }
  }

  /**
   * Requires that all rows have the sum of the template.
   *
   * @param rows the rows
   * @param template the template
   */
  private static void requireSum(Set<TitleGroups.Key> rows, StoredTemplate template) {
    String sum = template.properties().insuredSum();
    if (!rows.stream().allMatch(row -> row.insuredSum().equals(sum))) {
      throw invalid(ROWS, SUM_MISMATCH);
    }
  }

  /**
   * Moves field errors of a new template to its place in the request.
   *
   * @param refused the errors
   * @return the errors at {@code template.*}
   */
  private static ValidationFailedException inTemplate(ValidationFailedException refused) {
    return new ValidationFailedException(
        refused.errors().stream()
            .map(error -> new FieldError("template." + error.field(), error.code()))
            .toList());
  }

  /**
   * The view of a row, without mandates and positions.
   *
   * @param row the row
   * @param titles template ID to title
   * @return the fields for the answer
   */
  private static Map<String, Object> view(TitleGroups.Row row, Map<String, String> titles) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("insuredSum", row.key().insuredSum());
    if (row.key().group() != null) {
      view.put("group", row.key().group());
    }
    view.put("key", row.key().key());
    view.put("title", row.title());
    view.put("count", row.count());
    view.put("total", amount(row.total()));
    view.put("smallest", amount(row.smallest()));
    view.put("largest", amount(row.largest()));
    if (row.cluster() != null) {
      view.put("cluster", row.cluster());
    }
    String templateId = row.key().templateId();
    if (templateId != null) {
      view.put(TEMPLATE_ID, templateId);
      view.put("templateTitle", titles.getOrDefault(templateId, "–"));
    }
    return view;
  }

  /**
   * Writes an amount with cents.
   *
   * @param value the amount
   * @return the text
   */
  private static String amount(BigDecimal value) {
    return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /**
   * The details of the security event.
   *
   * @param action what was done
   * @param count the number of positions
   * @return the details, without titles
   */
  private static Map<String, String> details(Action action, int count) {
    return Map.of(
        SecurityEvent.DETAIL_ACTION,
        action.name(),
        SecurityEvent.DETAIL_COUNT,
        Integer.toString(count));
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
