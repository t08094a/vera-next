package de.vera.next.office.internal;

import de.vera.next.identity.AccountDirectory;
import de.vera.next.mandate.OfficeQueries;
import de.vera.next.mandate.OfficeQuery;
import de.vera.next.mandate.ReportedHead;
import de.vera.next.mandate.ReportedMandates;
import de.vera.next.mandate.ReportedMandates.Reading;
import de.vera.next.mandate.ReportedMandates.Reference;
import de.vera.next.mandate.ReportedMandates.State;
import de.vera.next.mandate.ReportedVersion;
import de.vera.next.mandate.SignedCertificates;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.TrustedPersonContact;
import de.vera.next.trustedperson.TrustedPersonLine;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Completes stored notices with what {@code mandate} hands out for them and with the names of the
 * people (046 FR-009, FR-010). Checks no rights and records nothing; {@link OfficeNotices} does
 * both first.
 */
@Component
@ConditionalOnWebApplication
class NoticeViews {

  private final ReportedMandates mandates;
  private final SignedCertificates signed;
  private final OfficeQueries queries;
  private final AccountDirectory accounts;
  private final TrustedPersonContact trustedPersons;

  /**
   * Creates the component.
   *
   * @param mandates reads the reported versions
   * @param signed lists the signed certificates
   * @param queries reads the queries
   * @param accounts user names
   * @param trustedPersons names of the trusted persons
   */
  NoticeViews(
      ReportedMandates mandates,
      SignedCertificates signed,
      OfficeQueries queries,
      AccountDirectory accounts,
      TrustedPersonContact trustedPersons) {
    this.mandates = mandates;
    this.signed = signed;
    this.queries = queries;
    this.accounts = accounts;
    this.trustedPersons = trustedPersons;
  }

  /**
   * The rows of a list.
   *
   * @param notices the notices
   * @return a row for each, in the same order
   */
  List<NoticeView> rows(List<Notice> notices) {
    Map<Reference, Reading<ReportedHead>> heads =
        mandates.heads(
            notices.stream()
                .map(NoticeViews::reference)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
    Map<UserId, String> names = names(notices);
    Map<UserId, String> trusted = new HashMap<>();
    return notices.stream()
        .map(notice -> {
          Reference reference = reference(notice);
          Reading<ReportedHead> head = reference == null ? null : heads.get(reference);
          return head == null
              ? row(notice, State.UNAVAILABLE, null, names, trusted)
              : row(notice, head.state(), head.value(), names, trusted);
        })
        .toList();
  }

  /**
   * An opened notice.
   *
   * @param notice the notice
   * @return everything the office sees of it
   */
  NoticeView.Details details(Notice notice) {
    Reference reference = reference(notice);
    Reading<ReportedVersion> reading =
        reference == null ? new Reading<>(State.UNAVAILABLE, null) : mandates.version(reference);
    ReportedVersion version = reading.value();
    NoticeView row =
        row(
            notice,
            reading.state(),
            version == null ? null : version.head(),
            names(List.of(notice)),
            new HashMap<>());
    if (reference == null) {
      return new NoticeView.Details(row, null, false, List.of(), null, List.of());
    }
    if (version == null) {
      // The version may be unreadable, but the answer that made the notice new is still shown.
      return new NoticeView.Details(row, null, false, List.of(), null, queries(reference, notice));
    }
    return new NoticeView.Details(
        row,
        NoticeView.Version.of(reference.number(), version),
        version.certificate(),
        signed.ofVersion(reference.mandateId(), reference.number()),
        version.termination(),
        queries(reference, notice));
  }

  /**
   * The progress of a notice.
   *
   * @param notice the notice
   * @return the progress with names
   */
  NoticeView.Progress progress(Notice notice) {
    return progress(notice, names(List.of(notice)));
  }

  /**
   * The version a notice reports.
   *
   * @param notice the notice
   * @return the reference, or {@code null} after the deletion of the mandate and for a transfer
   */
  static @Nullable Reference reference(Notice notice) {
    Integer number = notice.versionNumber();
    String mandateId = notice.mandateId();
    return number == null || mandateId == null ? null : new Reference(mandateId, number);
  }

  /**
   * A row of the list.
   *
   * @param notice the notice
   * @param state whether its version can be shown
   * @param head what is shown of the version, if it can
   * @param names user names of the office
   * @param trusted names of trusted persons found so far
   * @return the row
   */
  private NoticeView row(
      Notice notice,
      State state,
      @Nullable ReportedHead head,
      Map<UserId, String> names,
      Map<UserId, String> trusted) {
    return new NoticeView(
        notice.id(),
        notice.kind(),
        notice.occurredAt(),
        progress(notice, names),
        state,
        head == null ? notice.mandateNumber() : Integer.valueOf(head.mandateNumber()),
        head == null ? null : head.policyholderName(),
        head == null
            ? null
            : trusted.computeIfAbsent(head.trustedPerson(), this::trustedPersonName),
        head == null ? null : NoticeView.amount(head.totalSum()),
        transfer(notice.transfer(), trusted));
  }

  /**
   * Names the people of a transfer.
   *
   * @param transfer the transfer, or {@code null}
   * @param trusted names of trusted persons found so far
   * @return the transfer with names, or {@code null}
   */
  private NoticeView.@Nullable Transfer transfer(
      Notice.@Nullable Transfer transfer, Map<UserId, String> trusted) {
    return transfer == null
        ? null
        : new NoticeView.Transfer(
            trusted.computeIfAbsent(transfer.from(), this::trustedPersonName),
            trusted.computeIfAbsent(transfer.to(), this::trustedPersonName),
            transfer.reason(),
            transfer.mandates().stream().map(Notice.TransferredMandate::number).toList());
  }

  /**
   * The name of a trusted person, or her user name while she has not stored one.
   *
   * @param id the account
   * @return the name
   */
  private String trustedPersonName(UserId id) {
    return trustedPersons
        .contact(id)
        .map(TrustedPersonLine::name)
        .orElseGet(() -> accounts.usernames(Set.of(id)).getOrDefault(id, "–"));
  }

  /**
   * The queries of a notice.
   *
   * @param reference the reported version
   * @param notice the notice
   * @return the queries, newest first
   */
  private List<NoticeView.Query> queries(Reference reference, Notice notice) {
    List<OfficeQuery> found = queries.of(reference.mandateId(), notice.id());
    Map<UserId, String> names =
        accounts.usernames(found.stream().map(OfficeQuery::askedBy).collect(Collectors.toSet()));
    return found.stream()
        .map(query ->
            new NoticeView.Query(
                query.question(),
                names.get(query.askedBy()),
                query.askedAt(),
                query.status(),
                query.answer(),
                query.answeredAt()))
        .toList();
  }

  /**
   * The user names of everyone who processed notices.
   *
   * @param notices the notices
   * @return name per known account
   */
  private Map<UserId, String> names(List<Notice> notices) {
    return accounts.usernames(
        notices.stream()
            .flatMap(notice -> Stream.of(notice.seen(), notice.done()))
            .filter(Objects::nonNull)
            .map(Notice.Mark::by)
            .collect(Collectors.toSet()));
  }

  /**
   * The progress of a notice.
   *
   * @param notice the notice
   * @param names the user names
   * @return the progress
   */
  private static NoticeView.Progress progress(Notice notice, Map<UserId, String> names) {
    return new NoticeView.Progress(
        notice.status(), notice.query(), mark(notice.seen(), names), mark(notice.done(), names));
  }

  /**
   * Names the person of a mark.
   *
   * @param mark the mark, or {@code null}
   * @param names the user names
   * @return the mark with name, or {@code null}
   */
  private static NoticeView.@Nullable Mark mark(
      Notice.@Nullable Mark mark, Map<UserId, String> names) {
    return mark == null ? null : new NoticeView.Mark(names.get(mark.by()), mark.at());
  }
}
