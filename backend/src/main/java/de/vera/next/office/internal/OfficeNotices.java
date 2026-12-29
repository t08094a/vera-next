package de.vera.next.office.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.OfficeQueries;
import de.vera.next.mandate.ReportedCertificate;
import de.vera.next.mandate.ReportedHead;
import de.vera.next.mandate.ReportedMandates;
import de.vera.next.mandate.ReportedMandates.Reading;
import de.vera.next.mandate.ReportedMandates.Reference;
import de.vera.next.mandate.SignedCertificates;
import de.vera.next.mandate.SignedCertificates.SignedCertificateFile;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The notices for the logged in member of the office (046 US1, US3, US4). Every operation checks
 * the role, counts towards a limit and records the read or the change; reads are recorded before
 * anything is returned (FR-016).
 */
@Service
@ConditionalOnWebApplication
public class OfficeNotices {

  /** Notices per page. */
  private static final int PAGE_SIZE = 50;

  /** Highest page number that is accepted; a technical limit. */
  private static final int MAX_PAGE = 100_000;

  /** Format of an ID: 128 bits in Base64url without padding. */
  private static final Pattern NOTICE_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

  /** Refusal while a Geschäftsführer has not read the notice or its last answer. */
  private static final String UNREAD = "NOTICE_UNREAD";

  private final OfficeMembers members;
  private final NoticeStore notices;
  private final NoticeViews views;
  private final ReportedMandates mandates;
  private final SignedCertificates signed;
  private final OfficeQueries queries;
  private final UsageLimiter limiter;
  private final SecurityEventLog events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param members the logged in member of the office
   * @param notices the notices
   * @param views completes notices with names and changes
   * @param mandates reads the certificate
   * @param signed reads the signed certificates
   * @param queries the queries to the trusted persons
   * @param limiter usage limits
   * @param events log of security events
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  OfficeNotices(
      OfficeMembers members,
      NoticeStore notices,
      NoticeViews views,
      ReportedMandates mandates,
      SignedCertificates signed,
      OfficeQueries queries,
      UsageLimiter limiter,
      SecurityEventLog events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.members = members;
    this.notices = notices;
    this.views = views;
    this.mandates = mandates;
    this.signed = signed;
    this.queries = queries;
    this.limiter = limiter;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Lists notices (FR-009).
   *
   * @param filter open or completed ones
   * @param page the page, starting at 0; the last one if it lies behind the end
   * @return the page
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ValidationFailedException field {@code page} with {@code OUT_OF_RANGE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public NoticeView.Page list(NoticeFilter filter, int page) {
    UserId reader = readerWithinLimit().id();
    if (page < 0 || page > MAX_PAGE) {
      throw new ValidationFailedException(List.of(new FieldError("page", "OUT_OF_RANGE")));
    }
    long total = notices.count(filter);
    int shown = (int) Math.min(page, Math.max(0, total - 1) / PAGE_SIZE);
    List<Notice> found = notices.page(filter, shown, PAGE_SIZE);
    events.record(
        event(
            reader,
            SecurityEventType.OFFICE_NOTICES_READ,
            found.stream().map(Notice::mandateIds).flatMap(List::stream).distinct().toList(),
            null));
    return new NoticeView.Page(views.rows(found), shown, PAGE_SIZE, total);
  }

  /**
   * Counts the new notices for the menu (FR-015). Names no mandate and is not recorded as a read.
   *
   * @return the number
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   */
  public long countNew() {
    readerWithinLimit();
    return notices.countNew();
  }

  /**
   * Opens a notice (FR-010); a Geschäftsführer makes a new one seen (FR-012).
   *
   * <p>It is marked in the transaction that reads what is shown. If that fails, it stays new; an
   * answer that arrives in between makes the transaction start again. So no answer is completed
   * unread (FR-023).
   *
   * @param id the notice
   * @return the notice with changes, termination and queries
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ResourceNotAccessibleException if there is no such notice
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public NoticeView.Details open(String id) {
    OfficeMembers.Member reader = readerWithinLimit();
    Notice notice = require(id);
    recordRead(reader.id(), SecurityEventType.OFFICE_NOTICE_READ, notice);
    return Objects.requireNonNull(
        TransactionRetries.run(() ->
            transactions.execute(tx -> {
              if (reader.manager()) {
                notices.markSeen(id, reader.id(), clock.instant());
              }
              return views.details(require(id));
            })));
  }

  /**
   * The certificate page of the reported version (FR-011).
   *
   * @param id the notice
   * @return file name and page
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ResourceNotAccessibleException if there is no such notice, version or document, or the
   *     mandate is unavailable
   * @throws StateConflictException {@code DOCUMENT_DAMAGED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public ReportedCertificate certificate(String id) {
    UserId reader = readerWithinLimit().id();
    Notice notice = require(id);
    Reference reference = NoticeViews.reference(notice);
    if (reference == null) {
      throw new ResourceNotAccessibleException();
    }
    recordRead(reader, SecurityEventType.OFFICE_CERTIFICATE_READ, notice);
    return mandates.certificate(reference, reader).orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * A signed certificate of the reported version as the trusted person stored it (FR-026). It must
   * belong to this version, so a notice opens no other document of the mandate.
   *
   * @param id the notice
   * @param documentId the document
   * @return file name, format and bytes
   * @throws org.springframework.security.access.AccessDeniedException without a role of the office
   * @throws ResourceNotAccessibleException if there is no such notice or certificate, or the
   *     mandate is unavailable
   * @throws de.vera.next.shared.UsageLimitExceededException after 600 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public SignedFile signedCertificate(String id, String documentId) {
    UserId reader = readerWithinLimit().id();
    Notice notice = require(id);
    Reference reference = NoticeViews.reference(notice);
    if (reference == null
        || signed.ofVersion(reference.mandateId(), reference.number()).stream()
            .noneMatch(certificate -> certificate.id().equals(documentId))) {
      throw new ResourceNotAccessibleException();
    }
    events.record(
        event(
            reader,
            SecurityEventType.OFFICE_CERTIFICATE_READ,
            List.of(id, reference.mandateId(), documentId),
            null));
    SignedCertificateFile file =
        signed
            .read(reference.mandateId(), documentId)
            .orElseThrow(ResourceNotAccessibleException::new);
    return new SignedFile(signedFileName(reference, file), file);
  }

  /**
   * The file name of a signed certificate: mandate number and version, no personal data.
   *
   * @param reference the version
   * @param file the file
   * @return the name; without the number if the version cannot be read
   */
  private String signedFileName(Reference reference, SignedCertificateFile file) {
    Reading<ReportedHead> reading = mandates.heads(Set.of(reference)).get(reference);
    ReportedHead head = reading == null ? null : reading.value();
    return "Versicherungsschein-"
        + (head == null ? "" : head.mandateNumber() + "-")
        + "V"
        + reference.number()
        + "-unterschrieben"
        + ("application/pdf".equals(file.mediaType()) ? ".pdf" : ".jpg");
  }

  /**
   * A signed certificate to deliver.
   *
   * @param name the suggested file name
   * @param file format and bytes
   */
  public record SignedFile(String name, SignedCertificateFile file) {}

  /**
   * Completes a seen notice; an open query is closed with it (FR-012, FR-023). If it is completed
   * already, nothing changes and the first one counts (FR-013).
   *
   * @param id the notice
   * @return its progress
   * @throws org.springframework.security.access.AccessDeniedException if not a Geschäftsführer
   * @throws ResourceNotAccessibleException if there is no such notice
   * @throws StateConflictException {@code NOTICE_UNREAD}
   * @throws de.vera.next.shared.UsageLimitExceededException after 500 changes of the day
   */
  public NoticeView.Progress complete(String id) {
    return change(
        id,
        "DONE",
        (notice, manager) -> {
          if (notice.status() == NoticeStatus.NEW) {
            throw new StateConflictException(UNREAD);
          }
          Instant now = clock.instant();
          notices.complete(id, manager, now);
          queries.close(id, now.plus(NoticeStore.KEPT));
        },
        NoticeStatus.DONE);
  }

  /**
   * Opens a completed notice again (FR-012). If it is not completed, nothing changes.
   *
   * @param id the notice
   * @return its progress
   * @throws org.springframework.security.access.AccessDeniedException if not a Geschäftsführer
   * @throws ResourceNotAccessibleException if there is no such notice
   * @throws de.vera.next.shared.UsageLimitExceededException after 500 changes of the day
   */
  public NoticeView.Progress reopen(String id) {
    return change(
        id,
        "REOPENED",
        (notice, manager) -> {
          notices.reopen(id);
          queries.keep(id);
        },
        NoticeStatus.NEW,
        NoticeStatus.SEEN);
  }

  /**
   * Asks the responsible trusted person (FR-020).
   *
   * @param id the notice
   * @param text the entered text
   * @return the progress of the notice
   * @throws org.springframework.security.access.AccessDeniedException if not a Geschäftsführer
   * @throws ValidationFailedException field {@code text}
   * @throws ResourceNotAccessibleException if there is no such notice
   * @throws StateConflictException {@code NOTICE_UNREAD}, {@code NOTICE_DONE}, {@code QUERY_OPEN},
   *     {@code TOO_MANY_QUERIES} or {@code MANDATE_NOT_AVAILABLE}
   * @throws de.vera.next.shared.UsageLimitExceededException after 500 changes of the day
   */
  public NoticeView.Progress ask(String id, @Nullable String text) {
    members.manager();
    String checked = queries.checked(text);
    return change(
        id,
        "QUERY_ASKED",
        (notice, manager) -> {
          if (notice.status() != NoticeStatus.SEEN) {
            throw new StateConflictException(
                notice.status() == NoticeStatus.NEW ? UNREAD : "NOTICE_DONE");
          }
          String mandateId = notice.mandateId();
          if (mandateId == null) {
            // A transfer is about several mandates, so there is none to ask about (049 FR-019).
            throw new StateConflictException("MANDATE_NOT_AVAILABLE");
          }
          queries.ask(new OfficeQueries.Question(mandateId, id, checked, manager, clock.instant()));
          notices.asked(id);
        });
  }

  /**
   * Changes a notice with its event in one transaction, starting from its state in it.
   *
   * @param id the notice
   * @param action the recorded action
   * @param step the change, or a refusal
   * @param unchanged statuses in which there is nothing to change
   * @return the progress afterwards
   */
  private NoticeView.Progress change(
      String id, String action, BiConsumer<Notice, UserId> step, NoticeStatus... unchanged) {
    UserId manager = members.manager();
    limiter.consume(manager, UsageKind.OFFICE_CHANGE);
    Notice changed =
        TransactionRetries.run(() ->
            transactions.execute(tx -> {
              Notice notice = require(id);
              if (List.of(unchanged).contains(notice.status())) {
                return notice;
              }
              step.accept(notice, manager);
              events.recordInTransaction(
                  event(
                      manager, SecurityEventType.OFFICE_NOTICE_CHANGED, subjects(notice), action));
              return require(id);
            }));
    return views.progress(Objects.requireNonNull(changed));
  }

  /**
   * The caller, after counting a read.
   *
   * @return the member of the office
   */
  private OfficeMembers.Member readerWithinLimit() {
    OfficeMembers.Member reader = members.reader();
    limiter.consume(reader.id(), UsageKind.OFFICE_READ);
    return reader;
  }

  /**
   * Finds a notice; unknown and malformed IDs behave alike (FR-017).
   *
   * @param id the ID
   * @return the notice
   * @throws ResourceNotAccessibleException if there is none
   */
  private Notice require(String id) {
    if (!NOTICE_ID.matcher(id).matches()) {
      throw new ResourceNotAccessibleException();
    }
    return notices.find(id).orElseThrow(ResourceNotAccessibleException::new);
  }

  /**
   * Records the read of one notice.
   *
   * @param reader who reads
   * @param type what is read
   * @param notice the notice
   */
  private void recordRead(UserId reader, SecurityEventType type, Notice notice) {
    events.record(event(reader, type, subjects(notice), null));
  }

  /**
   * What an event about one notice names.
   *
   * @param notice the notice
   * @return the notice and its mandates
   */
  private static List<String> subjects(Notice notice) {
    return Stream.concat(Stream.of(notice.id()), notice.mandateIds().stream()).toList();
  }

  /**
   * Builds an event; it names IDs and the action only (FR-018).
   *
   * @param user the member of the office
   * @param type the type
   * @param subjects the IDs
   * @param action the action, or {@code null} for a read
   * @return the event
   */
  private SecurityEvent event(
      UserId user, SecurityEventType type, List<String> subjects, @Nullable String action) {
    return new SecurityEvent(
        clock.instant(),
        type,
        user,
        sourceAddress(),
        CorrelationIds.current(),
        subjects,
        null,
        action == null ? Map.of() : Map.of(SecurityEvent.DETAIL_ACTION, action),
        null);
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
}
