package de.vera.next.catalog.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.catalog.internal.TemplateHistory.Action;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Creation, change, withdrawal and restoration of templates (037 US2, FR-001 to FR-004, FR-012 to
 * FR-015).
 *
 * <p>Security assumptions: the filter chain lets only administrators with both factors call these
 * operations; the role is checked once more here. A change needs no renewed login (research R6);
 * history, security event and daily limit make a misuse visible and bounded. Nothing here touches a
 * mandate (FR-013).
 */
@Service
public class TemplateAdministration {

  /** Conflict code for a change based on an outdated version. */
  private static final String STALE_VERSION = "STALE_VERSION";

  /** Conflict code for a change of a withdrawn template. */
  private static final String NOT_ACTIVE = "NOT_ACTIVE";

  private final TemplateStore store;
  private final NewTemplates additions;
  private final TemplateHistory history;
  private final TemplateRules rules;
  private final CatalogTransactions transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the templates
   * @param additions adds templates
   * @param history the history of changes
   * @param rules the rules for templates
   * @param transactions the transaction with daily limit and security event
   * @param clock time source
   */
  TemplateAdministration(
      TemplateStore store,
      NewTemplates additions,
      TemplateHistory history,
      TemplateRules rules,
      CatalogTransactions transactions,
      Clock clock) {
    this.store = store;
    this.additions = additions;
    this.history = history;
    this.rules = rules;
    this.transactions = transactions;
    this.clock = clock;
  }

  /**
   * Creates a template.
   *
   * @param input the unchecked properties
   * @return the stored template
   * @throws ValidationFailedException with every field error, {@code DUPLICATE} at {@code title} or
   *     {@code TOO_MANY} at {@code templates}
   */
  public StoredTemplate create(TemplateProperties input) {
    Author author = Author.current();
    TemplateProperties properties = rules.check(input);
    Instant now = clock.instant();
    StoredTemplate created = NewTemplates.of(properties, null, now);
    transactions.run(
        author,
        now,
        details(Action.CREATED),
        () -> {
          additions.add(List.of(created));
          return history.write(author, now, Action.CREATED, null, created);
        });
    return created;
  }

  /**
   * Changes a valid template. Positions made from it stay as they are.
   *
   * @param id the ID
   * @param version the version the change is based on
   * @param input the unchecked properties
   * @return the stored template; unchanged if nothing differs
   * @throws ResourceNotAccessibleException if it does not exist
   * @throws StateConflictException {@code STALE_VERSION}, or {@code NOT_ACTIVE} for a withdrawn one
   * @throws ValidationFailedException with every field error, or {@code DUPLICATE} at {@code title}
   */
  public StoredTemplate change(String id, @Nullable Long version, TemplateProperties input) {
    Author author = Author.current();
    long known = requireVersion(version);
    TemplateProperties properties = rules.check(input);
    StoredTemplate current = current(id, known);
    if (!current.active()) {
      throw new StateConflictException(NOT_ACTIVE);
    }
    if (current.properties().equals(properties)) {
      return current;
    }
    Instant now = clock.instant();
    return replace(author, Action.CHANGED, current, current.next(properties, true, now));
  }

  /**
   * Withdraws a template: it is no longer offered, positions keep it as their origin.
   *
   * @param id the ID
   * @param version the version the change is based on
   * @return the stored template; unchanged if it was withdrawn already
   * @throws ResourceNotAccessibleException if it does not exist
   * @throws StateConflictException {@code STALE_VERSION}
   */
  public StoredTemplate withdraw(String id, @Nullable Long version) {
    return offer(id, version, false, Action.WITHDRAWN);
  }

  /**
   * Offers a withdrawn template again.
   *
   * @param id the ID
   * @param version the version the change is based on
   * @return the stored template; unchanged if it is offered already
   * @throws ResourceNotAccessibleException if it does not exist
   * @throws StateConflictException {@code STALE_VERSION}
   * @throws ValidationFailedException {@code DUPLICATE} at {@code title} if a valid template of the
   *     same title, sum and group exists by now
   */
  public StoredTemplate restore(String id, @Nullable Long version) {
    return offer(id, version, true, Action.RESTORED);
  }

  /**
   * Adopts the templates of the old system that are still missing (FR-016, research R7): an article
   * is present if a template was adopted from it, even if changed or withdrawn since, or if a valid
   * template has its sum, group and title.
   *
   * @return the number of new templates; 0 leaves no trace
   * @throws ValidationFailedException {@code TOO_MANY} at {@code templates}; then none is adopted
   */
  public int adoptLegacyList() {
    Author author = Author.current();
    Instant now = clock.instant();
    List<StoredTemplate> missing =
        LegacyList.missing(rules.legacyList(), store.all()).stream()
            .map(entry -> NewTemplates.of(entry.properties(), entry.articleId(), now))
            .toList();
    if (missing.isEmpty()) {
      return 0;
    }
    Map<String, String> details =
        Map.of(
            SecurityEvent.DETAIL_ACTION,
            Action.LEGACY_LIST_ADOPTED.name(),
            SecurityEvent.DETAIL_COUNT,
            Integer.toString(missing.size()));
    transactions.run(
        author,
        now,
        details,
        () -> {
          additions.add(missing);
          return history.writeAdoption(author, now, missing.size());
        });
    return missing.size();
  }

  /**
   * Whether no template of the old system is missing.
   *
   * @param templates the whole catalog
   * @return {@code true} if the adoption would add nothing
   */
  public boolean legacyListComplete(List<StoredTemplate> templates) {
    return LegacyList.missing(rules.legacyList(), templates).isEmpty();
  }

  /**
   * Withdraws or restores a template.
   *
   * @param id the ID
   * @param version the version the change is based on
   * @param active whether it is offered afterwards
   * @param action the action of the history
   * @return the stored template
   */
  private StoredTemplate offer(String id, @Nullable Long version, boolean active, Action action) {
    Author author = Author.current();
    StoredTemplate current = current(id, requireVersion(version));
    if (current.active() == active) {
      return current;
    }
    Instant now = clock.instant();
    return replace(author, action, current, current.next(current.properties(), active, now));
  }

  /**
   * Stores a changed template with its history entry and security event.
   *
   * @param author the administrator
   * @param action the action of the history
   * @param before the template before
   * @param after the template after the change
   * @return the template after the change
   */
  private StoredTemplate replace(
      Author author, Action action, StoredTemplate before, StoredTemplate after) {
    transactions.run(
        author,
        after.updatedAt(),
        details(action),
        () -> {
          NewTemplates.unique(() -> {
            if (!store.replace(after)) {
              throw new StateConflictException(STALE_VERSION);
            }
          });
          return history.write(author, after.updatedAt(), action, before, after);
        });
    return after;
  }

  /**
   * Reads a template in the version the administrator saw.
   *
   * @param id the ID
   * @param version the version
   * @return the template
   */
  private StoredTemplate current(String id, long version) {
    StoredTemplate current = store.find(id).orElseThrow(ResourceNotAccessibleException::new);
    if (current.version() != version) {
      throw new StateConflictException(STALE_VERSION);
    }
    return current;
  }

  /**
   * Requires the version a change is based on.
   *
   * @param version the input
   * @return the version
   */
  private static long requireVersion(@Nullable Long version) {
    if (version == null || version < 1) {
      throw new ValidationFailedException(List.of(new FieldError("version", "REQUIRED")));
    }
    return version;
  }

  /**
   * The details of the security event of one template.
   *
   * @param action what was done
   * @return the details
   */
  private static Map<String, String> details(Action action) {
    return Map.of(SecurityEvent.DETAIL_ACTION, action.name());
  }
}
