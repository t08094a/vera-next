package de.vera.next.question.internal;

import de.vera.next.mandate.ReportedHead;
import de.vera.next.mandate.ReportedMandates;
import de.vera.next.mandate.ReportedMandates.Reading;
import de.vera.next.mandate.ReportedMandates.Reference;
import de.vera.next.shared.RandomIds;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Checks the mandate a question refers to (050 FR-005, research R3, plan T-Q3): an own one the
 * office knows, that is with a closed version 1. Every other one is refused alike.
 */
@Component
@ConditionalOnWebApplication
class MandateReferences {

  private final ReportedMandates mandates;

  /**
   * Creates the component.
   *
   * @param mandates reads what the office knows of a mandate
   */
  MandateReferences(ReportedMandates mandates) {
    this.mandates = mandates;
  }

  /**
   * Checks a mandate.
   *
   * @param owner the trusted person who asks
   * @param mandateId the entered ID, or {@code null} for no mandate
   * @return ID and number, or {@code null} for no mandate
   * @throws ValidationFailedException field {@code mandateId} with {@code NOT_ALLOWED}
   */
  Question.@Nullable Mandate check(UserId owner, @Nullable String mandateId) {
    if (mandateId == null) {
      return null;
    }
    ReportedHead head = RandomIds.wellFormed(mandateId) ? firstVersion(mandateId) : null;
    if (head == null || !head.trustedPerson().equals(owner)) {
      throw new ValidationFailedException(List.of(new FieldError("mandateId", "NOT_ALLOWED")));
    }
    return new Question.Mandate(mandateId, head.mandateNumber());
  }

  /**
   * Reads the first closed version of a mandate.
   *
   * @param mandateId the mandate
   * @return its head, or {@code null} if the mandate has none or is not available
   */
  private @Nullable ReportedHead firstVersion(String mandateId) {
    Reference first = new Reference(mandateId, 1);
    Reading<ReportedHead> reading = mandates.heads(Set.of(first)).get(first);
    return reading == null ? null : reading.value();
  }
}
