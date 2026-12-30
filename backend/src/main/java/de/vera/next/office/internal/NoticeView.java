package de.vera.next.office.internal;

import de.vera.next.mandate.OfficeQuery;
import de.vera.next.mandate.ReportedMandates;
import de.vera.next.mandate.ReportedVersion;
import de.vera.next.mandate.ReportedVersion.ReportedTermination;
import de.vera.next.mandate.SignedCertificates.SignedCertificate;
import de.vera.next.mandate.TransferReason;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A notice as the office sees it in the list (contracts/openapi.yaml: OfficeNotice). The mandate is
 * never named by its ID. {@link #toString()} names no contents.
 *
 * @param id the ID of the notice
 * @param kind what is reported
 * @param occurredAt when it happened
 * @param progress who processed it
 * @param mandateState whether the reported version can be shown
 * @param mandateNumber the number, if the version can be shown or the mandate was deleted
 * @param policyholderName the name in the reported version, if it can be shown
 * @param trustedPerson the responsible trusted person, if it can be shown
 * @param totalSum the total of the reported version, if it can be shown
 * @param transfer who handed which mandates over to whom; only for a transfer
 */
public record NoticeView(
    String id,
    NoticeKind kind,
    Instant occurredAt,
    Progress progress,
    ReportedMandates.State mandateState,
    @Nullable Integer mandateNumber,
    @Nullable String policyholderName,
    @Nullable String trustedPerson,
    @Nullable String totalSum,
    @Nullable Transfer transfer) {

  @Override
  public String toString() {
    return "NoticeView[id=" + id + ", kind=" + kind + "]";
  }

  /**
   * Mandates that were handed over (contracts/openapi.yaml: OfficeNoticeTransfer).
   *
   * @param from the name of the former trusted person
   * @param to the name of the new trusted person
   * @param reason why
   * @param mandateNumbers the mandates that changed hands
   */
  public record Transfer(
      String from, String to, TransferReason reason, List<Integer> mandateNumbers) {

    /**
     * Copies the list.
     *
     * @param from the former trusted person
     * @param to the new trusted person
     * @param reason why
     * @param mandateNumbers the mandates
     */
    public Transfer {
      mandateNumbers = List.copyOf(mandateNumbers);
    }

    @Override
    public String toString() {
      return "Transfer[" + reason + "]";
    }
  }

  /**
   * An amount as text with two decimal places.
   *
   * @param amount the amount, or {@code null}
   * @return the text, or {@code null}
   */
  static @Nullable String amount(@Nullable BigDecimal amount) {
    return amount == null ? null : amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }

  /**
   * A page of the list (contracts/openapi.yaml: OfficeNoticePage).
   *
   * @param items the notices
   * @param page the page, starting at 0
   * @param size the size of a page
   * @param totalItems the number of all notices of the list
   */
  public record Page(List<NoticeView> items, int page, int size, long totalItems) {

    /**
     * Copies the list.
     *
     * @param items the notices
     * @param page the page
     * @param size the size
     * @param totalItems the number
     */
    public Page {
      items = List.copyOf(items);
    }
  }

  /**
   * The progress of a notice (contracts/openapi.yaml: OfficeNoticeProgress).
   *
   * @param status new, seen or completed
   * @param query the state of the last query, if any
   * @param seen who opened it first, if anyone
   * @param done who completed it, if it is completed
   */
  public record Progress(
      NoticeStatus status,
      OfficeQuery.@Nullable Status query,
      @Nullable Mark seen,
      @Nullable Mark done) {}

  /**
   * Who did something and when (contracts/openapi.yaml: OfficeNoticeMark).
   *
   * @param by the user name; {@code null} if the account no longer exists
   * @param at the time
   */
  public record Mark(@Nullable String by, Instant at) {}

  /**
   * An opened notice (contracts/openapi.yaml: OfficeNoticeDetails).
   *
   * @param notice the notice as in the list
   * @param version what the reported version changed, if it can be shown
   * @param certificate whether its certificate can be read
   * @param signedCertificates the signed certificates stored for the version, newest first (FR-026)
   * @param termination the termination that applies today, if any
   * @param queries the queries with their answers, newest first
   */
  public record Details(
      NoticeView notice,
      @Nullable Version version,
      boolean certificate,
      List<SignedCertificate> signedCertificates,
      @Nullable ReportedTermination termination,
      List<Query> queries) {

    /**
     * Copies the lists.
     *
     * @param notice the notice
     * @param version the version
     * @param certificate the certificate
     * @param signedCertificates the signed certificates
     * @param termination the termination
     * @param queries the queries
     */
    public Details {
      signedCertificates = List.copyOf(signedCertificates);
      queries = List.copyOf(queries);
    }

    @Override
    public String toString() {
      return "Details[" + notice + "]";
    }
  }

  /**
   * What a version changed (contracts/openapi.yaml: OfficeNoticeVersion).
   *
   * @param number the number
   * @param validFrom from when it applies
   * @param totalSumBefore the total before; {@code null} for version 1
   * @param totalSumAfter the total of the version
   * @param sums the changed sums
   * @param positions the counts of changed positions
   * @param policyholderChanged whether the policyholder changed
   * @param liftedAt when the version was lifted; {@code null} if it counts
   */
  public record Version(
      int number,
      LocalDate validFrom,
      @Nullable String totalSumBefore,
      @Nullable String totalSumAfter,
      List<Sum> sums,
      ReportedVersion.PositionCounts positions,
      boolean policyholderChanged,
      @Nullable Instant liftedAt) {

    /**
     * Converts a reported version.
     *
     * @param number its number
     * @param reported what it changed
     * @return the answer
     */
    static Version of(int number, ReportedVersion reported) {
      return new Version(
          number,
          reported.validFrom(),
          amount(reported.totalSumBefore()),
          amount(reported.head().totalSum()),
          reported.sums().stream()
              .map(sum -> new Sum(sum.field(), amount(sum.before()), amount(sum.after())))
              .toList(),
          reported.positions(),
          reported.policyholderChanged(),
          reported.liftedAt());
    }

    @Override
    public String toString() {
      return "Version[number=" + number + "]";
    }
  }

  /**
   * A changed insured sum.
   *
   * @param field the field name
   * @param before the amount before; {@code null} for version 1
   * @param after the amount of the version
   */
  public record Sum(String field, @Nullable String before, @Nullable String after) {

    @Override
    public String toString() {
      return "Sum[" + field + "]";
    }
  }

  /**
   * A query with its answer (contracts/openapi.yaml: OfficeNoticeQuery).
   *
   * @param question the text
   * @param askedBy the user name; {@code null} if the account no longer exists
   * @param askedAt when it was asked
   * @param status open, answered or closed
   * @param answer the answer, if any
   * @param answeredAt when it was answered
   */
  public record Query(
      String question,
      @Nullable String askedBy,
      Instant askedAt,
      OfficeQuery.Status status,
      @Nullable String answer,
      @Nullable Instant answeredAt) {

    @Override
    public String toString() {
      return "Query[" + status + "]";
    }
  }
}
