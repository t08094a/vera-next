package de.vera.next.mandate.internal;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * What the drafts need of a mandate (025 research R4, R9): whether it is an own one, its version,
 * number, name, status and objects. Reads like the other functions of the trusted person, so a
 * foreign, deleted or restricted mandate is never found (FR-016).
 */
@Component
public class DraftMandates {

  private final MandateRepository mandates;
  private final ContentProtection protection;

  /**
   * Creates the component.
   *
   * @param mandates the mandates
   * @param protection decryption of the content
   */
  DraftMandates(MandateRepository mandates, ContentProtection protection) {
    this.mandates = mandates;
    this.protection = protection;
  }

  /**
   * The facts of an own mandate.
   *
   * @param owner the trusted person
   * @param mandateId the mandate
   * @param now the current time, for the effective status
   * @return the facts, empty if the mandate is not an own one or does not exist
   */
  public Optional<MandateFacts> own(UserId owner, String mandateId, Instant now) {
    return mandates.findOwn(owner, mandateId).map(mandate -> facts(mandate, now));
  }

  /**
   * Builds the facts of a stored mandate.
   *
   * @param mandate the mandate
   * @param now the current time
   * @return the facts
   */
  private MandateFacts facts(MandateDocument mandate, Instant now) {
    MandateContent content = protection.decrypt(mandate).content();
    Map<String, String> objects = new LinkedHashMap<>();
    for (Position position : nonNull(content.positions())) {
      objects.put(position.id(), position.title());
    }
    for (PositionGroup group : nonNull(content.groups())) {
      objects.put(group.id(), group.name());
    }
    for (Building building : nonNull(content.buildings())) {
      objects.put(building.id(), building.name());
    }
    return new MandateFacts(
        mandate.id(),
        mandate.mandateNumber(),
        mandate.version(),
        EffectiveStatus.of(mandate, now) != MandateStatus.ACTIVE,
        content.policyholder().displayName(),
        Map.copyOf(objects));
  }

  /**
   * A list that may be missing.
   *
   * @param list the list or null
   * @param <T> the element type
   * @return the list or an empty one
   */
  private static <T> List<T> nonNull(@org.jspecify.annotations.Nullable List<T> list) {
    return list == null ? List.of() : list;
  }

  /**
   * The facts of a mandate for a draft.
   *
   * @param id the mandate ID
   * @param number the mandate number
   * @param version the version for the detection of changes (FR-008)
   * @param archived whether the mandate is not active, so drafts may only be discarded (FR-007)
   * @param policyholder the name of the policyholder, shown only to the own trusted person
   * @param objects IDs of positions, groups and buildings with their titles or names
   */
  public record MandateFacts(
      String id,
      int number,
      long version,
      boolean archived,
      String policyholder,
      Map<String, String> objects) {

    /**
     * Hides the name and the titles.
     *
     * @return ID and number only
     */
    @Override
    public String toString() {
      return "MandateFacts[id=" + id + ", number=" + number + "]";
    }
  }
}
