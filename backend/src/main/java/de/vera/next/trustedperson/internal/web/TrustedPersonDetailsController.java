package de.vera.next.trustedperson.internal.web;

import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.FieldChange;
import de.vera.next.trustedperson.internal.DetailsInput;
import de.vera.next.trustedperson.internal.TrustedPersonDetails;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsService;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsService.DetailsView;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsService.HistoryPage;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The own details of a trusted person (023 contracts/api.md): read, change and history. No endpoint
 * takes an account; the service always uses the logged in one (FR-005).
 */
@RestController
@RequestMapping(path = "/api/trusted-person/details", produces = MediaType.APPLICATION_JSON_VALUE)
class TrustedPersonDetailsController {

  private final TrustedPersonDetailsService service;

  /**
   * Creates the controller.
   *
   * @param service the details
   */
  TrustedPersonDetailsController(TrustedPersonDetailsService service) {
    this.service = service;
  }

  /**
   * Returns the own details.
   *
   * @return the details
   */
  @GetMapping
  DetailsAnswer details() {
    return DetailsAnswer.of(service.details());
  }

  /**
   * Changes the own details.
   *
   * @param input the details with the version read before
   * @param request the request, for the renewed login
   * @return the stored details
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  DetailsAnswer change(@RequestBody DetailsInput input, HttpServletRequest request) {
    return DetailsAnswer.of(service.change(input, request));
  }

  /**
   * Returns one page of the history, newest first.
   *
   * @param before the time of the oldest entry of the previous page, or {@code null}
   * @return the page
   */
  @GetMapping("/history")
  HistoryAnswer history(
      @RequestParam(name = "before", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          @Nullable Instant before) {
    return HistoryAnswer.of(service.history(before));
  }

  /**
   * The details as answered (contracts/api.md: TrustedPersonDetails).
   *
   * @param name the name
   * @param phone the phone number
   * @param mobile the mobile number
   * @param email the e-mail address
   * @param address the address
   * @param bankAccount the bank account
   * @param complete whether name and phone are stored
   * @param version the version
   * @param updatedAt the time of the last change
   */
  record DetailsAnswer(
      @Nullable String name,
      @Nullable String phone,
      @Nullable String mobile,
      @Nullable String email,
      TrustedPersonDetails.@Nullable Address address,
      TrustedPersonDetails.@Nullable BankAccount bankAccount,
      boolean complete,
      long version,
      @Nullable Instant updatedAt) {

    /**
     * Converts the view.
     *
     * @param view the view of the service
     * @return the answer
     */
    static DetailsAnswer of(DetailsView view) {
      TrustedPersonDetails details = view.details();
      if (details == null) {
        return new DetailsAnswer(
            null, null, null, null, null, null, view.complete(), view.version(), view.updatedAt());
      }
      return new DetailsAnswer(
          details.name(),
          details.phone(),
          details.mobile(),
          details.email(),
          details.address(),
          details.bankAccount(),
          view.complete(),
          view.version(),
          view.updatedAt());
    }

    @Override
    public String toString() {
      return "DetailsAnswer[redacted]";
    }
  }

  /**
   * One page of the history (contracts/api.md: TrustedPersonDetailsHistory).
   *
   * @param entries the entries, newest first
   * @param more whether older entries exist
   */
  record HistoryAnswer(List<Entry> entries, boolean more) {

    /**
     * Converts the page.
     *
     * @param page the page of the service
     * @return the answer
     */
    static HistoryAnswer of(HistoryPage page) {
      return new HistoryAnswer(page.entries().stream().map(Entry::of).toList(), page.more());
    }
  }

  /**
   * One entry of the history.
   *
   * @param occurredAt the time
   * @param action {@code CREATED} or {@code UPDATED}
   * @param changes the changed fields
   */
  record Entry(Instant occurredAt, String action, List<Change> changes) {

    /**
     * Converts an entry of the change log.
     *
     * @param entry the entry
     * @return the answer
     */
    static Entry of(ChangeLogEntryValues entry) {
      return new Entry(
          entry.occurredAt(),
          entry.action().name(),
          entry.changes().stream().map(Change::of).toList());
    }
  }

  /**
   * One changed field; the IBAN is shortened already in the change log.
   *
   * @param field the field
   * @param old the old value
   * @param now the new value, as {@code new}
   */
  record Change(
      String field,
      @Nullable String old,
      @com.fasterxml.jackson.annotation.JsonProperty("new") @Nullable String now) {

    /**
     * Converts a field change.
     *
     * @param change the change
     * @return the answer
     */
    static Change of(FieldChange change) {
      return new Change(change.field(), change.oldValue(), change.newValue());
    }

    @Override
    public String toString() {
      return "Change[" + field + "]";
    }
  }
}
