package de.vera.next.mandate.internal.transfer;

import de.vera.next.mandate.TransferReason;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * An offer as entered (contracts/openapi.yaml: TransferOffer).
 *
 * @param to the new trusted person
 * @param reason the reason
 * @param mandateIds the mandates
 */
public record OfferInput(
    @Nullable String to, @Nullable String reason, @Nullable List<@Nullable String> mandateIds) {

  /** Most mandates of an offer; a technical limit (049 FR-001). */
  static final int MAX_MANDATES = 1000;

  private static final String REQUIRED = "REQUIRED";
  private static final String NOT_ALLOWED = "NOT_ALLOWED";

  /**
   * A checked input.
   *
   * @param to the new trusted person
   * @param reason the reason
   * @param mandateIds the mandates, each once
   */
  record Checked(UserId to, TransferReason reason, List<String> mandateIds) {}

  /**
   * Checks the input (FR-001 to FR-003, FR-021).
   *
   * @param selectable whether somebody can be chosen; why not is never said
   * @return the checked values
   * @throws ValidationFailedException fields {@code mandateIds}, {@code to} and {@code reason}
   */
  Checked checked(Predicate<UserId> selectable) {
    List<FieldError> errors = new ArrayList<>();
    List<String> ids = checkedIds(errors);
    UserId recipient = account(to).filter(selectable).orElse(null);
    if (recipient == null) {
      errors.add(new FieldError("to", missing(to) ? REQUIRED : NOT_ALLOWED));
    }
    TransferReason why =
        Arrays.stream(TransferReason.values())
            .filter(value -> value.name().equals(reason))
            .findFirst()
            .orElse(null);
    if (why == null) {
      errors.add(new FieldError("reason", missing(reason) ? REQUIRED : NOT_ALLOWED));
    }
    if (!errors.isEmpty() || recipient == null || why == null) {
      throw new ValidationFailedException(errors);
    }
    return new Checked(recipient, why, ids);
  }

  /**
   * Checks the number of mandates; whether they exist is checked with the offer.
   *
   * @param errors takes an error of the field
   * @return the IDs
   */
  private List<String> checkedIds(List<FieldError> errors) {
    List<String> ids =
        mandateIds == null ? List.of() : mandateIds.stream().filter(Objects::nonNull).toList();
    String error = null;
    if (ids.isEmpty() || (mandateIds != null && ids.size() != mandateIds.size())) {
      error = REQUIRED;
    } else if (ids.size() > MAX_MANDATES) {
      error = "TOO_MANY";
    } else if (new HashSet<>(ids).size() != ids.size()) {
      error = "DUPLICATE";
    }
    if (error != null) {
      errors.add(new FieldError("mandateIds", error));
    }
    return ids;
  }

  /**
   * Reads the ID of an account.
   *
   * @param text the entered text
   * @return the ID; empty if it is missing or has another form
   */
  static Optional<UserId> account(@Nullable String text) {
    if (text == null) {
      return Optional.empty();
    }
    try {
      UUID id = UUID.fromString(text);
      // fromString accepts shortened groups; only the full form is an ID.
      return id.toString().equalsIgnoreCase(text) ? Optional.of(new UserId(id)) : Optional.empty();
    } catch (IllegalArgumentException malformed) {
      return Optional.empty();
    }
  }

  /**
   * Tells whether a value was not entered.
   *
   * @param value the value
   * @return whether it is missing or blank
   */
  static boolean missing(@Nullable String value) {
    return value == null || value.isBlank();
  }
}
