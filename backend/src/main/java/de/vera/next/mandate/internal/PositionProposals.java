package de.vera.next.mandate.internal;

import de.vera.next.mandate.PositionProposed;
import de.vera.next.mandate.TemplateProperties;
import de.vera.next.mandate.TemplateRules;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Proposes positions as templates for everybody (048 FR-001, FR-002; research R2): picks the
 * properties a template has, checks them with the rules for templates and publishes them.
 */
@Component
class PositionProposals {

  private final TemplateRules rules;
  private final ApplicationEventPublisher publisher;

  /**
   * Creates the component.
   *
   * @param rules the rules for templates
   * @param publisher tells the catalog of the proposal
   */
  PositionProposals(TemplateRules rules, ApplicationEventPublisher publisher) {
    this.rules = rules;
    this.publisher = publisher;
  }

  /**
   * Refuses a proposal of a position that is made from a template (FR-001).
   *
   * @param templateId the template of the position, or {@code null}
   * @throws ValidationFailedException field {@code proposeTemplate} with {@code NOT_ALLOWED}
   */
  static void requireFree(@Nullable String templateId) {
    if (templateId != null) {
      throw new ValidationFailedException(
          List.of(new FieldError("proposeTemplate", "NOT_ALLOWED")));
    }
  }

  /**
   * Publishes the proposal; belongs to the running transaction.
   *
   * @param owner the trusted person
   * @param mandateId the mandate
   * @param content the stored content with the position
   * @param positionId the position
   * @param now the time
   * @throws ValidationFailedException if the properties are not allowed for a template
   */
  void publish(
      UserId owner, String mandateId, MandateContent content, String positionId, Instant now) {
    Position position =
        content.positions().stream()
            .filter(candidate -> candidate.id().equals(positionId))
            .findFirst()
            .orElseThrow();
    publisher.publishEvent(
        new PositionProposed(
            owner, mandateId, positionId, rules.check(properties(content, position)), now));
  }

  /**
   * The group of a position as templates know it.
   *
   * @param content the content
   * @param position a position of it
   * @return the kind; {@code null} without group and in a free group, which names no place
   */
  static @Nullable GroupKind templateGroup(MandateContent content, Position position) {
    return content.groups().stream()
        .filter(group -> group.id().equals(position.groupId()))
        .map(PositionGroup::kind)
        .filter(kind -> kind != GroupKind.GENERAL)
        .findFirst()
        .orElse(null);
  }

  /**
   * Picks the properties of a template from a position.
   *
   * @param content the content
   * @param position a position of it
   * @return the properties, without amounts, remarks and identifiers
   */
  private static TemplateProperties properties(MandateContent content, Position position) {
    MachineDetails machine = position.machine();
    VehicleDetails vehicle = position.vehicle();
    HarvestDetails harvest = position.harvest();
    Measure measure = position.measure();
    return new TemplateProperties(
        position.insuredSum(),
        name(templateGroup(content, position)),
        position.title(),
        position.kind().name(),
        machine == null ? null : name(machine.machineType()),
        vehicle == null ? null : name(vehicle.vehicleType()),
        harvest == null ? null : name(harvest.cropType()),
        measure == null ? null : name(measure.unit()));
  }

  /**
   * The name of an optional constant.
   *
   * @param constant the constant, or {@code null}
   * @return its name, or {@code null}
   */
  private static @Nullable String name(@Nullable Enum<?> constant) {
    return constant == null ? null : constant.name();
  }
}
