package de.vera.next.mandate.internal.draft;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.DraftMandates;
import de.vera.next.mandate.internal.DraftMandates.MandateFacts;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.draft.DraftDocument.StoredState;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Saves, reads, lists and removes the drafts of the mandate forms (025 FR-002 to FR-010, FR-016,
 * FR-017; research R4, R9). Drafts never change a mandate and are neither logged nor exported; only
 * the account that saved a draft sees it.
 */
@Service
public class DraftService {

  /** Most drafts per account (FR-010). */
  static final int MAX_DRAFTS = 500;

  /** Attempts to replace a draft that the key maintenance changed meanwhile. */
  private static final int REPLACE_ATTEMPTS = 3;

  /** Bytes of a draft ID: 128 random bits, like the IDs of mandates. */
  private static final int ID_BYTES = 16;

  /** Field of the errors about the values as a whole. */
  private static final String VALUES = "values";

  private final DraftStore store;
  private final DraftProtection protection;
  private final DraftMandates mandates;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param store the stored drafts
   * @param protection encryption of the values
   * @param mandates facts of own mandates
   * @param limiter usage limits
   * @param events log of security events
   * @param clock time source
   */
  DraftService(
      DraftStore store,
      DraftProtection protection,
      DraftMandates mandates,
      UsageLimiter limiter,
      SecurityEventLog events,
      Clock clock) {
    this.store = store;
    this.protection = protection;
    this.mandates = mandates;
    this.limiter = limiter;
    this.events = events;
    this.clock = clock;
  }

  /**
   * Creates or replaces the draft of a form target (FR-002, FR-003). The version of the mandate
   * stays at the value of the first save until the form is saved (FR-008).
   *
   * @param account the logged in trusted person
   * @param input the target and values
   * @return ID and time of the save
   * @throws DraftRejectedException if target or values fail the technical check
   * @throws ResourceNotAccessibleException if the mandate or object is not an own one
   * @throws StateConflictException {@code ARCHIVED} for an archived mandate
   */
  public Saved save(UserId account, Input input) {
    Instant now = clock.instant();
    DraftTarget target = checkedTarget(input);
    // Every attempt counts, also refused ones, so refusals cannot flood the log (FR-010).
    limiter.consume(account, UsageKind.DRAFT_SAVE);
    List<FieldError> errors = input.form().check(input.values());
    if (!errors.isEmpty()) {
      throw new DraftRejectedException(errors, target.form().name());
    }
    MandateFacts facts = target.mandateId() == null ? null : ownMandate(account, target, now);
    if (facts != null && facts.archived()) {
      throw new StateConflictException("ARCHIVED", facts.id());
    }
    Map<String, Object> values = new LinkedHashMap<>(input.values());
    try {
      Saved saved = store(account, target, facts, input.baseVersion(), values, now);
      if (facts != null && mandates.own(account, facts.id(), now).isEmpty()) {
        // The mandate went in between (for example deleted as erroneous in another tab): its
        // drafts went with it, so this one must not outlive it either (FR-011, code review).
        store.removeOwn(account.value().toString(), saved.id());
        throw notAccessible(account, null, now);
      }
      return saved;
    } catch (ValidationFailedException tooLarge) {
      // DRAFT_TOO_LARGE is answered like the other refused values, with the throttled event.
      throw new DraftRejectedException(tooLarge.errors(), target.form().name());
    }
  }

  /**
   * Creates or replaces the stored draft of a checked target.
   *
   * @param account the trusted person
   * @param target the target
   * @param facts the facts of its mandate, null at creation
   * @param requestedBase version of the mandate named by the client
   * @param values the checked values
   * @param now the current time
   * @return ID and time
   */
  private Saved store(
      UserId account,
      DraftTarget target,
      @Nullable MandateFacts facts,
      @Nullable Long requestedBase,
      Map<String, Object> values,
      Instant now) {
    Optional<DraftDocument> existing = store.find(account.value().toString(), target);
    if (existing.isPresent()) {
      return replace(existing.get(), values, now);
    }
    if (store.countOf(account.value().toString()) >= MAX_DRAFTS) {
      throw new DraftRejectedException(
          List.of(new FieldError(VALUES, "TOO_MANY_DRAFTS")), target.form().name());
    }
    Long baseVersion = null;
    if (facts != null) {
      baseVersion = requestedBase == null ? Long.valueOf(facts.version()) : requestedBase;
    }
    try {
      return insert(account, target, baseVersion, values, now);
    } catch (DuplicateKeyException race) {
      // A second tab saved the same target at the same time; the later save wins.
      return replace(store.find(account.value().toString(), target).orElseThrow(), values, now);
    }
  }

  /**
   * An own draft with its values (FR-004, FR-008).
   *
   * @param account the logged in trusted person
   * @param id the draft
   * @return the draft
   * @throws ResourceNotAccessibleException if it does not exist or belongs to another account
   */
  public Detail get(UserId account, String id) {
    Instant now = clock.instant();
    DraftDocument draft = ownDraft(account, id, now);
    MandateFacts facts = factsOf(account, draft, now);
    return new Detail(
        summary(draft, facts, now),
        draft.baseVersion(),
        changed(draft, facts),
        protection.decrypt(draft));
  }

  /**
   * Notes that the form was saved: state SAVED, version of the mandate as now; a draft of a new
   * mandate or object is bound to what was created (FR-003, FR-007).
   *
   * @param account the logged in trusted person
   * @param id the draft
   * @param createdMandateId the created mandate or the mandate of the created object, for a new
   *     target
   * @param createdObjectId the created object, for a new object
   * @throws ResourceNotAccessibleException if draft, mandate or object are not own ones
   * @throws ValidationFailedException if the binding does not fit the target
   */
  public void markSaved(
      UserId account,
      String id,
      @Nullable String createdMandateId,
      @Nullable String createdObjectId) {
    Instant now = clock.instant();
    DraftDocument draft = ownDraft(account, id, now);
    DraftTarget target = draft.target();
    Instant boundAt = draft.boundAt();
    if (target.isNew()) {
      if (createdMandateId == null) {
        throw new ValidationFailedException(List.of(new FieldError("mandateId", "REQUIRED")));
      }
      target = target.bound(createdMandateId, createdObjectId);
      boundAt = now;
    } else if (createdObjectId != null
        || (createdMandateId != null && !createdMandateId.equals(target.mandateId()))) {
      throw new ValidationFailedException(List.of(new FieldError("mandateId", "NOT_ALLOWED")));
    }
    Long baseVersion = null;
    if (target.mandateId() != null) {
      MandateFacts facts = ownMandate(account, target, now);
      baseVersion = facts.version();
    }
    if (!target.equals(draft.target())) {
      store
          .find(account.value().toString(), target)
          .ifPresent(other -> store.removeOwn(account.value().toString(), other.id()));
    }
    DraftDocument current = draft;
    for (int attempt = 0; attempt < REPLACE_ATTEMPTS; attempt++) {
      boolean replaced =
          store.replace(
              new DraftDocument(
                  current.id(),
                  current.accountId(),
                  target,
                  baseVersion,
                  StoredState.SAVED,
                  current.dataKey(),
                  current.values(),
                  target.form().createsMandate() ? current.label() : new byte[0],
                  current.createdAt(),
                  current.savedAt(),
                  boundAt));
      if (replaced) {
        return;
      }
      current = reread(current);
    }
    throw new StateConflictException("STALE_VERSION");
  }

  /**
   * All own drafts, newest first (FR-006).
   *
   * @param account the logged in trusted person
   * @return the summaries
   */
  public List<Summary> list(UserId account) {
    Instant now = clock.instant();
    Map<String, Optional<MandateFacts>> cache = new HashMap<>();
    List<Summary> result = new ArrayList<>();
    for (DraftDocument draft : store.findSummariesOf(account.value().toString())) {
      String mandateId = draft.target().mandateId();
      MandateFacts facts =
          mandateId == null
              ? null
              : cache.computeIfAbsent(mandateId, m -> mandates.own(account, m, now)).orElse(null);
      result.add(summary(draft, facts, now));
    }
    return List.copyOf(result);
  }

  /**
   * Number of own drafts and of those for never saved new mandates (FR-005, FR-014).
   *
   * @param account the logged in trusted person
   * @return the numbers
   */
  public Count count(UserId account) {
    String id = account.value().toString();
    return new Count(
        store.countOf(id), store.countOf(id, DraftForm.MANDATE_CREATE), store.countOpenOf(id));
  }

  /**
   * Removes an own draft for good, without log entry (FR-006, FR-017).
   *
   * @param account the logged in trusted person
   * @param id the draft
   * @throws ResourceNotAccessibleException if it does not exist or belongs to another account
   */
  public void delete(UserId account, String id) {
    if (!store.removeOwn(account.value().toString(), id)) {
      throw notAccessible(account, id, clock.instant());
    }
  }

  /**
   * Checks the target and answers a failure like a rejected value.
   *
   * @param input the input
   * @return the target
   */
  private static DraftTarget checkedTarget(Input input) {
    try {
      return DraftTarget.of(input.form(), input.mandateId(), input.objectId());
    } catch (ValidationFailedException e) {
      throw new DraftRejectedException(e.errors(), input.form().name());
    }
  }

  /**
   * The facts of the mandate of a target, which must be an own one; an object must belong to it.
   *
   * @param account the trusted person
   * @param target the target with a mandate
   * @param now the current time
   * @return the facts
   */
  private MandateFacts ownMandate(UserId account, DraftTarget target, Instant now) {
    String mandateId = java.util.Objects.requireNonNull(target.mandateId());
    MandateFacts facts =
        mandates.own(account, mandateId, now).orElseThrow(() -> notAccessible(account, null, now));
    String objectId = target.objectId();
    if (objectId != null && !facts.objects().containsKey(objectId)) {
      throw notAccessible(account, null, now);
    }
    return facts;
  }

  /**
   * Inserts a new draft with a new data key.
   *
   * @param account the trusted person
   * @param target the target
   * @param baseVersion version of the mandate
   * @param values the checked values
   * @param now the current time
   * @return ID and time
   */
  private Saved insert(
      UserId account,
      DraftTarget target,
      @Nullable Long baseVersion,
      Map<String, Object> values,
      Instant now) {
    String id = newId();
    WrappedDataKey key = protection.newDataKey();
    store.insert(
        new DraftDocument(
            id,
            account.value().toString(),
            target,
            baseVersion,
            StoredState.OPEN,
            key,
            protection.encrypt(values, key, id),
            label(target, values, key, id),
            now,
            now,
            null));
    return new Saved(id, now);
  }

  /**
   * Replaces the values of a stored draft; version of the mandate and key stay.
   *
   * @param draft the stored draft
   * @param values the checked values
   * @param now the current time
   * @return ID and time
   */
  private Saved replace(DraftDocument draft, Map<String, Object> values, Instant now) {
    DraftDocument current = draft;
    for (int attempt = 0; attempt < REPLACE_ATTEMPTS; attempt++) {
      boolean replaced =
          store.replace(
              new DraftDocument(
                  current.id(),
                  current.accountId(),
                  current.target(),
                  current.baseVersion(),
                  StoredState.OPEN,
                  current.dataKey(),
                  protection.encrypt(values, current.dataKey(), current.id()),
                  label(current.target(), values, current.dataKey(), current.id()),
                  current.createdAt(),
                  now,
                  current.boundAt()));
      if (replaced) {
        return new Saved(current.id(), now);
      }
      current = reread(current);
    }
    throw new StateConflictException("STALE_VERSION");
  }

  /**
   * Reads a draft again after the key maintenance gave it a new data key meanwhile.
   *
   * @param draft the draft as read before
   * @return the draft as stored now
   * @throws StateConflictException {@code STALE_VERSION} if it was removed meanwhile
   */
  private DraftDocument reread(DraftDocument draft) {
    return store
        .findOwn(draft.accountId(), draft.id())
        .orElseThrow(() -> new StateConflictException("STALE_VERSION"));
  }

  /**
   * The encrypted name of a new mandate for the list, from the parts entered so far (028 FR-023).
   *
   * @param target the target
   * @param values the values
   * @param key the data key
   * @param id the draft ID
   * @return the ciphertext, empty without a name
   */
  private byte[] label(
      DraftTarget target, Map<String, Object> values, WrappedDataKey key, String id) {
    if (!target.form().createsMandate()) {
      return new byte[0];
    }
    String name =
        MandateContent.Policyholder.displayName(
            entered(values, "company"), entered(values, "firstName"), entered(values, "lastName"));
    return name.isEmpty() ? new byte[0] : protection.encryptLabel(name, key, id);
  }

  /**
   * An entered text without outer white space.
   *
   * @param values the values of the draft
   * @param field the field
   * @return the text, or {@code null} if it is missing or blank
   */
  private static @Nullable String entered(Map<String, Object> values, String field) {
    return values.get(field) instanceof String text && !text.isBlank() ? text.strip() : null;
  }

  /**
   * An own draft, or the answer as if it did not exist.
   *
   * @param account the trusted person
   * @param id the draft
   * @param now the current time
   * @return the draft
   */
  private DraftDocument ownDraft(UserId account, String id, Instant now) {
    return store
        .findOwn(account.value().toString(), id)
        .orElseThrow(() -> notAccessible(account, id, now));
  }

  /**
   * The facts of the mandate of a draft, if it has one and it is still an own one.
   *
   * @param account the trusted person
   * @param draft the draft
   * @param now the current time
   * @return the facts, or null
   */
  private @Nullable MandateFacts factsOf(UserId account, DraftDocument draft, Instant now) {
    String mandateId = draft.target().mandateId();
    return mandateId == null ? null : mandates.own(account, mandateId, now).orElse(null);
  }

  /**
   * The summary of a draft with its derived state (research R4).
   *
   * @param draft the draft
   * @param facts the facts of its mandate, null without one or if gone
   * @param now the current time
   * @return the summary
   */
  private Summary summary(DraftDocument draft, @Nullable MandateFacts facts, Instant now) {
    DraftTarget target = draft.target();
    String objectId = target.objectId();
    State state;
    if (target.mandateId() != null && facts == null) {
      state = State.OBJECT_DELETED;
    } else if (facts != null && facts.archived()) {
      state = State.MANDATE_ARCHIVED;
    } else if (facts != null && objectId != null && !facts.objects().containsKey(objectId)) {
      state = State.OBJECT_DELETED;
    } else {
      state = draft.state() == StoredState.SAVED ? State.SAVED : State.OPEN;
    }
    String policyholder = facts == null ? null : facts.policyholder();
    if (target.form().createsMandate() && draft.hasLabel()) {
      policyholder = protection.decryptLabel(draft.label(), draft.dataKey(), draft.id());
    }
    Integer unchangedDays =
        target.form().createsMandate()
            ? (int) Duration.between(draft.savedAt(), now).toDays()
            : null;
    return new Summary(
        draft.id(),
        target.form(),
        target.mandateId(),
        objectId,
        facts == null ? null : facts.number(),
        policyholder,
        facts == null || objectId == null ? null : facts.objects().get(objectId),
        state,
        draft.savedAt(),
        unchangedDays);
  }

  /**
   * Whether the mandate was saved after the version the draft is based on (FR-008).
   *
   * @param draft the draft
   * @param facts the facts of its mandate
   * @return true if changed
   */
  private static boolean changed(DraftDocument draft, @Nullable MandateFacts facts) {
    Long baseVersion = draft.baseVersion();
    return facts != null && baseVersion != null && facts.version() > baseVersion;
  }

  /**
   * Records an attempt on a foreign or missing draft or mandate and answers as not existing.
   *
   * @param account the trusted person
   * @param draftId the draft, if one was requested; never values
   * @param now the current time
   * @return the exception to throw
   */
  private ResourceNotAccessibleException notAccessible(
      UserId account, @Nullable String draftId, Instant now) {
    // Refused accesses count like saves, so they cannot flood the log (FR-010, FR-016).
    limiter.consume(account, UsageKind.DRAFT_SAVE);
    boolean wellFormed = draftId != null && draftId.matches("[A-Za-z0-9_-]{22}");
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.DRAFT_NOT_ACCESSIBLE,
            account,
            sourceAddress(),
            CorrelationIds.current(),
            wellFormed ? List.of(draftId) : List.of(),
            null));
    return new ResourceNotAccessibleException();
  }

  /**
   * A new draft ID.
   *
   * @return 128 random bits in Base64url without padding
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * Address of the current request.
   *
   * @return the remote address, or null outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }

  /**
   * Input of a save.
   *
   * @param form the form
   * @param mandateId the mandate, null at creation
   * @param objectId the object, null for a new one
   * @param baseVersion version of the mandate the input is based on
   * @param values raw values of the form
   */
  public record Input(
      DraftForm form,
      @Nullable String mandateId,
      @Nullable String objectId,
      @Nullable Long baseVersion,
      Map<String, @Nullable Object> values) {

    /**
     * Hides the values.
     *
     * @return form and target only
     */
    @Override
    public String toString() {
      return "Input[form=" + form + ", mandateId=" + mandateId + ", objectId=" + objectId + "]";
    }
  }

  /**
   * Answer of a save.
   *
   * @param id the draft ID
   * @param savedAt the time of the save
   */
  public record Saved(String id, Instant savedAt) {}

  /** State of a draft as shown (FR-007). */
  public enum State {
    /** Saved after the last save of the form. */
    OPEN,
    /** The form was saved after the last draft save. */
    SAVED,
    /** The mandate is archived; the draft may only be discarded. */
    MANDATE_ARCHIVED,
    /** The object of the draft or its mandate no longer exists; only discard. */
    OBJECT_DELETED
  }

  /**
   * Summary of a draft for the list.
   *
   * @param id the draft ID
   * @param form the form
   * @param mandateId the mandate, null for a new one
   * @param objectId the object, null for a new one or the mandate forms
   * @param mandateNumber the mandate number, null without mandate
   * @param policyholder name of the policyholder, or the name entered for a new mandate
   * @param subject title or name of the object
   * @param state the state
   * @param savedAt the last save
   * @param unchangedDays full days since the last save, only for a never saved new mandate
   */
  public record Summary(
      String id,
      DraftForm form,
      @Nullable String mandateId,
      @Nullable String objectId,
      @Nullable Integer mandateNumber,
      @Nullable String policyholder,
      @Nullable String subject,
      State state,
      Instant savedAt,
      @Nullable Integer unchangedDays) {

    /**
     * Hides name and subject.
     *
     * @return ID, form and state only
     */
    @Override
    public String toString() {
      return "Summary[id=" + id + ", form=" + form + ", state=" + state + "]";
    }
  }

  /**
   * A draft with its values.
   *
   * @param summary the summary
   * @param baseVersion version of the mandate the input is based on
   * @param mandateChanged whether the mandate was saved since
   * @param values the values
   */
  public record Detail(
      Summary summary,
      @Nullable Long baseVersion,
      boolean mandateChanged,
      Map<String, Object> values) {

    /**
     * Hides the values.
     *
     * @return the summary only
     */
    @Override
    public String toString() {
      return "Detail[" + summary + "]";
    }
  }

  /**
   * Numbers of drafts.
   *
   * @param count all own drafts
   * @param newMandates drafts of never saved new mandates
   * @param open drafts saved after the last save of their form (stored state OPEN), for the logout
   */
  public record Count(long count, long newMandates, long open) {}
}
