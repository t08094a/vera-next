package de.vera.next.banking.internal.web;

import de.vera.next.banking.internal.notice.BankDirectoryNotices;
import de.vera.next.banking.internal.notice.BankDirectoryNotices.Notice;
import de.vera.next.banking.internal.notice.DirectoryChanges.Change;
import de.vera.next.shared.AuthenticatedUser;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.bson.types.ObjectId;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Notices to the administrators about conspicuous changes of the bank sort code directory (007
 * FR-017, risk R-20; contracts/openapi.yaml). The filter chain allows {@code /api/admin/**} only to
 * administrators with both factors; the role is checked once more here.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/admin/bank-directory/notices")
class AdminBankDirectoryNoticeController {

  private static final Pattern NOTICE_ID = Pattern.compile("[0-9a-f]{24}");

  private final BankDirectoryNotices notices;

  /**
   * Creates the controller.
   *
   * @param notices the notices
   */
  AdminBankDirectoryNoticeController(BankDirectoryNotices notices) {
    this.notices = notices;
  }

  /**
   * Returns the notices the administrator has not confirmed yet.
   *
   * @return the notices, newest first
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> pending() {
    return Map.of(
        "notices",
        notices.pending(currentAdministrator()).stream()
            .map(AdminBankDirectoryNoticeController::view)
            .toList());
  }

  /**
   * Confirms all notices up to one.
   *
   * @param review the newest notice the administrator saw
   * @return 204; 404 if the notice is unknown or expired; 422 for a missing or wrong ID
   */
  @PostMapping(path = "/review", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> review(@RequestBody Review review) {
    String upTo = review.upTo();
    if (upTo == null || !NOTICE_ID.matcher(upTo).matches()) {
      throw new ValidationFailedException(
          List.of(
              new ValidationFailedException.FieldError(
                  "upTo", upTo == null ? "REQUIRED" : "INVALID")));
    }
    if (!notices.confirm(currentAdministrator(), new ObjectId(upTo))) {
      throw new ResourceNotAccessibleException();
    }
    return ResponseEntity.noContent().build();
  }

  /**
   * Builds the view of a notice.
   *
   * @param notice the notice
   * @return the view with every field of the contract
   */
  private static Map<String, @Nullable Object> view(Notice notice) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("id", notice.id().toHexString());
    view.put("kind", notice.kind().name());
    view.put("createdAt", notice.createdAt().toString());
    view.put("lastOccurredAt", notice.lastOccurredAt().toString());
    view.put("occurrences", notice.occurrences());
    view.put("reason", notice.reason());
    view.put("validFrom", text(notice.validFrom()));
    view.put("validUntil", text(notice.validUntil()));
    view.put("changedCount", notice.changedCount());
    view.put(
        "changes",
        notice.changes().stream().map(AdminBankDirectoryNoticeController::view).toList());
    return view;
  }

  /**
   * Builds the view of a change.
   *
   * @param change the change
   * @return the view
   */
  private static Map<String, String> view(Change change) {
    Map<String, String> view = new LinkedHashMap<>();
    view.put("bankCode", change.bankCode());
    view.put("field", change.field().name());
    view.put("before", change.before());
    view.put("after", change.after());
    return view;
  }

  /**
   * Returns a date as ISO text.
   *
   * @param date the date or {@code null}
   * @return the text or {@code null}
   */
  private static @Nullable String text(@Nullable LocalDate date) {
    return date == null ? null : date.toString();
  }

  /**
   * Returns the administrator of the current request.
   *
   * @return the account ID
   * @throws AccessDeniedException without account or role
   */
  private static UserId currentAdministrator() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null
        || !(authentication.getPrincipal() instanceof AuthenticatedUser user)
        || authentication.getAuthorities().stream()
            .noneMatch(granted -> Authorities.ADMINISTRATOR_ROLE.equals(granted.getAuthority()))) {
      throw new AccessDeniedException("no administrator");
    }
    return user.id();
  }

  /**
   * Body of the confirmation.
   *
   * @param upTo the ID of the newest notice seen
   */
  record Review(@Nullable String upTo) {}
}
