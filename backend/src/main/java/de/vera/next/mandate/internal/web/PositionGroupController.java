package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandatePositionGroups;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints of the position groups, such as rooms and stables (contracts/openapi.yaml, tag
 * positions; spec 015).
 *
 * <p>Only translates between HTTP and the service; it checks caller, input, ownership, status,
 * version and limits. Every change answers with the whole mandate and its new version.
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/position-groups")
class PositionGroupController {

  private final MandatePositionGroups groups;
  private final BankDirectory banks;
  private final MandateDepreciation depreciation;

  /**
   * Creates the controller.
   *
   * @param groups the position groups
   * @param banks the bank sort code directory in use, for the answer
   * @param depreciation the depreciation plans of single items, for the answer (019)
   */
  PositionGroupController(
      MandatePositionGroups groups,
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation) {
    this.groups = groups;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
  }

  /**
   * Operation {@code createPositionGroup}.
   *
   * @param mandateId the mandate
   * @param body version and group
   * @return the mandate after the change
   */
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse create(@PathVariable String mandateId, @Valid @RequestBody GroupRequest body) {
    return MandateResponse.of(
        groups.add(mandateId, body.version(), body.group()), banks, depreciation);
  }

  /**
   * Operation {@code updatePositionGroup}.
   *
   * @param mandateId the mandate
   * @param groupId the group
   * @param body version and group
   * @return the mandate after the change
   */
  @PutMapping(
      path = "/{groupId}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse update(
      @PathVariable String mandateId,
      @PathVariable String groupId,
      @Valid @RequestBody GroupRequest body) {
    return MandateResponse.of(
        groups.update(mandateId, groupId, body.version(), body.group()), banks, depreciation);
  }

  /**
   * Operation {@code deletePositionGroup}; the positions of the group stay without group.
   *
   * @param mandateId the mandate
   * @param groupId the group
   * @param version the version the change is based on
   * @param confirmPositionsDeleted confirms that the positions of the group are deleted (FR-007)
   * @return the mandate after the change
   */
  @DeleteMapping(path = "/{groupId}", produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse delete(
      @PathVariable String mandateId,
      @PathVariable String groupId,
      @RequestParam @Min(0) long version,
      @RequestParam(defaultValue = "false") boolean confirmPositionsDeleted) {
    return MandateResponse.of(
        groups.remove(mandateId, groupId, version, confirmPositionsDeleted), banks, depreciation);
  }

  /**
   * Body of {@code createPositionGroup} and {@code updatePositionGroup}.
   *
   * @param version the version of the mandate
   * @param group the group
   */
  record GroupRequest(@NotNull @Min(0) Long version, @NotNull PositionGroupInput group) {}
}
