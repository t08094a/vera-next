package de.vera.next.mandate.internal;

import de.vera.next.mandate.PositionTemplateState;
import de.vera.next.mandate.PositionTemplates;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.validation.PositionValidator;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.organisation.MandateLimits;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Creates, changes and removes the positions of an own active mandate (spec 010 FR-001 to FR-012,
 * research R3).
 *
 * <p>Each operation changes the mandate content through {@link MandateService#changeContent}, so
 * ownership, status, version, usage limit, encryption and change log are the same as for a change
 * of the mandate. The sums with positions follow from them (FR-005).
 */
@Service
public class MandatePositions {

  /** Bytes of a position ID: 128 random bits. */
  private static final int ID_BYTES = 16;

  private final MandateService mandates;
  private final PositionValidator validator;
  private final MandatePhotoStore photos;
  private final MandateLimits limits;
  private final ObjectProvider<PositionTemplates> templates;
  private final PositionProposals proposals;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param mandates the mandate service
   * @param validator check of inputs
   * @param photos removal of photos of removed positions
   * @param limits the most positions of a mandate from the check limits (024)
   * @param templates the catalog of templates (037); only the web application has one
   * @param proposals proposes positions as templates (048)
   */
  MandatePositions(
      MandateService mandates,
      PositionValidator validator,
      MandatePhotoStore photos,
      MandateLimits limits,
      ObjectProvider<PositionTemplates> templates,
      PositionProposals proposals) {
    this.mandates = mandates;
    this.validator = validator;
    this.photos = photos;
    this.limits = limits;
    this.templates = templates;
    this.proposals = proposals;
  }

  /**
   * Adds a position and proposes it as template if wanted; both or nothing (048 FR-001).
   *
   * @param mandateId the public ID of the mandate
   * @param version the version the change is based on
   * @param input the unchecked position
   * @return the mandate after the change
   */
  public MandateView add(String mandateId, long version, PositionInput input) {
    PositionDraft draft = validator.validate(input);
    requireNoSingleValue(draft.insuredSum());
    requireHarvestRule(draft, null);
    requireTemplate(draft.templateId());
    boolean proposed = Boolean.TRUE.equals(input.proposeTemplate());
    if (proposed) {
      PositionProposals.requireFree(draft.templateId());
    }
    String id = newId();
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          if (content.positions().size() >= limits.maxPositions()) {
            throw new ValidationFailedException(List.of(new FieldError("positions", "TOO_MANY")));
          }
          requireGroup(content, draft);
          List<Position> positions = new ArrayList<>(content.positions());
          positions.add(withHarvestAmount(draft.toPosition(id, null, now), content));
          return withCheckedPositions(content, positions);
        },
        proposed ? proposing(mandateId, id) : null);
  }

  /**
   * Changes a position. A change of the kind that removes details needs the confirmation (FR-012).
   * A position cannot be assigned to a single value (012 FR-005). It keeps its template (037
   * FR-009). It can be proposed as template, also without any other change (048 FR-001).
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @param input the unchecked position
   * @param detailsRemovalConfirmed whether the removal of the details was confirmed
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the position does not exist
   */
  public MandateView update(
      String mandateId,
      String positionId,
      long version,
      PositionInput input,
      boolean detailsRemovalConfirmed) {
    PositionDraft draft = validator.validate(input);
    requireNoSingleValue(draft.insuredSum());
    boolean proposed = Boolean.TRUE.equals(input.proposeTemplate());
    return mandates.changeContent(
        mandateId,
        version,
        (content, document, now) -> {
          List<Position> positions = new ArrayList<>(content.positions());
          int index = indexOf(positions, positionId);
          Position old = positions.get(index);
          requireHarvestRule(draft, old);
          requireGroup(content, draft);
          requireSameTemplate(draft, old);
          if (proposed) {
            PositionProposals.requireFree(old.templateId());
          }
          if (removesDetails(old, draft) && !detailsRemovalConfirmed) {
            throw new ValidationFailedException(
                List.of(new FieldError("kind", "CONFIRMATION_REQUIRED")));
          }
          positions.set(
              index,
              withHarvestAmount(
                  draft
                      .toPosition(old.id(), old.photoId(), old.createdAt())
                      .withTemplate(old.templateId()),
                  content));
          return withCheckedPositions(content, positions);
        },
        proposed ? proposing(mandateId, positionId) : null);
  }

  /**
   * The step that proposes a stored position as template.
   *
   * @param mandateId the mandate
   * @param positionId the position
   * @return the step for the transaction
   */
  private MandateService.StoredStep proposing(String mandateId, String positionId) {
    return (owner, content, now) -> proposals.publish(owner, mandateId, content, positionId, now);
  }

  /**
   * Reads what the catalog knows of a position (048 FR-003, FR-019).
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @return its own or assigned template and whether a proposal is open
   * @throws ResourceNotAccessibleException if the mandate is not an own one or has no such position
   */
  public PositionTemplateState templateState(String mandateId, String positionId) {
    List<Position> positions = mandates.findOwn(mandateId).stored().content().positions();
    String own = positions.get(indexOf(positions, positionId)).templateId();
    PositionTemplates catalog = templates.getIfAvailable();
    if (own != null || catalog == null) {
      return new PositionTemplateState(own, false);
    }
    return new PositionTemplateState(
        catalog.assigned(Set.of(positionId)).get(positionId), catalog.proposed(positionId));
  }

  /**
   * Removes a position and its photo.
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the position does not exist
   */
  public MandateView remove(String mandateId, String positionId, long version) {
    PhotoHolder photoId = new PhotoHolder();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<Position> positions = new ArrayList<>(content.positions());
              Position removed = positions.remove(indexOf(positions, positionId));
              photoId.value = removed.photoId();
              return content.withPositions(positions);
            });
    String removedPhoto = photoId.value;
    if (removedPhoto != null) {
      photos.remove(Set.of(removedPhoto));
    }
    return view;
  }

  /**
   * Sets or removes the photo reference of a position.
   *
   * @param mandateId the public ID of the mandate
   * @param positionId the ID of the position
   * @param version the version the change is based on
   * @param photoId the new photo ID, or null to remove
   * @return the mandate after the change and the replaced photo ID, if any
   */
  PhotoChange setPhoto(
      String mandateId, String positionId, long version, @Nullable String photoId) {
    PhotoHolder replaced = new PhotoHolder();
    MandateView view =
        mandates.changeContent(
            mandateId,
            version,
            (content, document, now) -> {
              List<Position> positions = new ArrayList<>(content.positions());
              int index = indexOf(positions, positionId);
              replaced.value = positions.get(index).photoId();
              positions.set(index, positions.get(index).withPhoto(photoId));
              return content.withPositions(positions);
            });
    return new PhotoChange(view, replaced.value);
  }

  /** Takes the photo ID out of a content change. */
  private static final class PhotoHolder {
    private @Nullable String value;
  }

  /**
   * Result of {@link #setPhoto}.
   *
   * @param mandate the mandate after the change
   * @param replacedPhotoId the photo that was attached before, if any
   */
  record PhotoChange(MandateView mandate, @Nullable String replacedPhotoId) {}

  /**
   * Applies the positions after checking the totals of the sums.
   *
   * @param content the stored content
   * @param positions the new positions
   * @return the new content
   * @throws ValidationFailedException with {@code SUM_TOO_LARGE} if a total exceeds the limit
   */
  private static MandateContent withCheckedPositions(
      MandateContent content, List<Position> positions) {
    if (!PositionSums.exceeding(positions).isEmpty()) {
      throw new ValidationFailedException(List.of(new FieldError("amount", "SUM_TOO_LARGE")));
    }
    return content.withPositions(positions);
  }

  /**
   * Requires that an assigned group exists and belongs to the sum of the position (015 FR-003,
   * FR-004; research R4). A position under the household contents without group gets „Sonstiges
   * häusliches Inventar“ of the first building when the content is built (016 FR-004, research R6;
   * {@link HouseholdStructure}).
   *
   * @param content the stored content
   * @param draft the checked input
   * @throws ValidationFailedException field {@code groupId} with {@code GROUP_NOT_IN_SUM}
   */
  private static void requireGroup(MandateContent content, PositionDraft draft) {
    String groupId = draft.groupId();
    if (groupId != null
        && content.groups().stream()
            .noneMatch(group ->
                group.id().equals(groupId) && group.insuredSum().equals(draft.insuredSum()))) {
      throw new ValidationFailedException(List.of(new FieldError("groupId", "GROUP_NOT_IN_SUM")));
    }
  }

  /**
   * Requires that a template exists; a withdrawn one is accepted, because it may have been
   * withdrawn while the form was open (037 FR-009).
   *
   * @param templateId the ID, or null for a free position
   * @throws ValidationFailedException field {@code templateId} with {@code UNKNOWN}
   */
  private void requireTemplate(@Nullable String templateId) {
    if (templateId == null) {
      return;
    }
    PositionTemplates catalog = templates.getIfAvailable();
    if (catalog == null || !catalog.exists(templateId)) {
      throw new ValidationFailedException(List.of(new FieldError("templateId", "UNKNOWN")));
    }
  }

  /**
   * Refuses another template than the stored one; without a template in the input the stored one
   * stays (037 FR-009).
   *
   * @param draft the checked input
   * @param old the stored position
   * @throws ValidationFailedException field {@code templateId} with {@code NOT_ALLOWED}
   */
  private static void requireSameTemplate(PositionDraft draft, Position old) {
    if (draft.templateId() != null && !draft.templateId().equals(old.templateId())) {
      throw new ValidationFailedException(List.of(new FieldError("templateId", "NOT_ALLOWED")));
    }
  }

  /**
   * Rejects a position under a sum that is a single value (012 FR-005).
   *
   * @param insuredSum the field name of the sum
   * @throws ValidationFailedException field {@code insuredSum} with {@code SINGLE_VALUE}
   */
  private static void requireNoSingleValue(String insuredSum) {
    if (InsuredSums.SINGLE_VALUES.contains(insuredSum)) {
      throw new ValidationFailedException(List.of(new FieldError("insuredSum", "SINGLE_VALUE")));
    }
  }

  /**
   * Enforces that Erntewerte take only harvest value positions and harvest values belong only there
   * (014 FR-001; research R1). Positions of another kind stored there before 014 stay changeable as
   * long as they keep their kind.
   *
   * @param draft the checked input
   * @param old the stored position when changing, or null when adding
   * @throws ValidationFailedException with {@code KIND_NOT_ALLOWED} at {@code kind} or {@code
   *     insuredSum}
   */
  private static void requireHarvestRule(PositionDraft draft, @Nullable Position old) {
    boolean harvestSum = InsuredSums.HARVEST_VALUE.equals(draft.insuredSum());
    boolean harvestKind = draft.kind() == PositionKind.HARVEST;
    if (harvestKind && !harvestSum) {
      throw new ValidationFailedException(
          List.of(new FieldError("insuredSum", "KIND_NOT_ALLOWED")));
    }
    boolean keepsOldPosition =
        old != null
            && InsuredSums.HARVEST_VALUE.equals(old.insuredSum())
            && old.kind() == draft.kind();
    if (harvestSum && !harvestKind && !keepsOldPosition) {
      throw new ValidationFailedException(List.of(new FieldError("kind", "KIND_NOT_ALLOWED")));
    }
  }

  /**
   * Sets the amount of a calculated harvest value for the mandate: rounded up to full 50 € if it is
   * VAT-deductible (014 FR-010).
   *
   * @param position the position with the value as amount
   * @param content the stored content
   * @return the position with the amount to store
   * @throws ValidationFailedException with {@code TOO_LARGE} at {@code amount}
   */
  private static Position withHarvestAmount(Position position, MandateContent content) {
    HarvestDetails harvest = position.harvest();
    if (harvest == null || !harvest.cropType().calculated()) {
      return position;
    }
    boolean vatDeductible = Boolean.TRUE.equals(content.vatDeductible());
    if (HarvestCalculation.tooLarge(harvest, vatDeductible)) {
      throw new ValidationFailedException(List.of(new FieldError("amount", "TOO_LARGE")));
    }
    return position.withHarvest(harvest, HarvestCalculation.amount(harvest, vatDeductible));
  }

  /**
   * Whether a change of the kind removes details that the new kind does not have (010 FR-012, 011
   * FR-030): vehicle or machine details, or a measure when the new kind is a vehicle.
   *
   * @param old the stored position
   * @param draft the change
   * @return true if details would be removed
   */
  private static boolean removesDetails(Position old, PositionDraft draft) {
    return (old.vehicle() != null && draft.vehicle() == null)
        || (old.machine() != null && draft.machine() == null)
        || (old.harvest() != null && draft.harvest() == null)
        || (old.measure() != null && draft.kind() == PositionKind.VEHICLE);
  }

  /**
   * Finds a position by ID.
   *
   * @param positions the positions
   * @param positionId the ID
   * @return the index
   * @throws ResourceNotAccessibleException if there is none
   */
  private static int indexOf(List<Position> positions, String positionId) {
    for (int i = 0; i < positions.size(); i++) {
      if (positions.get(i).id().equals(positionId)) {
        return i;
      }
    }
    throw new ResourceNotAccessibleException();
  }

  /**
   * Creates a new random ID.
   *
   * @return 22 characters Base64url
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
