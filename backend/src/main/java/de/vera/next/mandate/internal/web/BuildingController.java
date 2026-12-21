package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateBuildings;
import de.vera.next.mandate.internal.MandateDepreciation;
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
 * Endpoints of the buildings under the household contents (contracts/openapi.yaml, tag positions;
 * spec 016 FR-006, FR-009).
 *
 * <p>Only translates between HTTP and the service; it checks caller, input, ownership, status,
 * version and limits. Every change answers with the whole mandate and its new version.
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/buildings")
class BuildingController {

  private final MandateBuildings buildings;
  private final BankDirectory banks;
  private final MandateDepreciation depreciation;

  /**
   * Creates the controller.
   *
   * @param buildings the buildings
   * @param banks the bank sort code directory in use, for the answer
   * @param depreciation the depreciation plans of single items, for the answer (019)
   */
  BuildingController(
      MandateBuildings buildings,
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation) {
    this.buildings = buildings;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
  }

  /**
   * Operation {@code createBuilding}.
   *
   * @param mandateId the mandate
   * @param body version and building
   * @return the mandate after the change
   */
  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse create(@PathVariable String mandateId, @Valid @RequestBody BuildingRequest body) {
    return MandateResponse.of(
        buildings.add(mandateId, body.version(), body.building()), banks, depreciation);
  }

  /**
   * Operation {@code updateBuilding}.
   *
   * @param mandateId the mandate
   * @param buildingId the building
   * @param body version and building
   * @return the mandate after the change
   */
  @PutMapping(
      path = "/{buildingId}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse update(
      @PathVariable String mandateId,
      @PathVariable String buildingId,
      @Valid @RequestBody BuildingRequest body) {
    return MandateResponse.of(
        buildings.update(mandateId, buildingId, body.version(), body.building()),
        banks,
        depreciation);
  }

  /**
   * Operation {@code deleteBuilding}; rooms, standard groups and positions of the building go with
   * it.
   *
   * @param mandateId the mandate
   * @param buildingId the building
   * @param version the version the change is based on
   * @param confirmContentsDeleted confirms that rooms and positions are deleted (FR-009)
   * @return the mandate after the change
   */
  @DeleteMapping(path = "/{buildingId}", produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse delete(
      @PathVariable String mandateId,
      @PathVariable String buildingId,
      @RequestParam @Min(0) long version,
      @RequestParam(defaultValue = "false") boolean confirmContentsDeleted) {
    return MandateResponse.of(
        buildings.remove(mandateId, buildingId, version, confirmContentsDeleted),
        banks,
        depreciation);
  }

  /**
   * Body of {@code createBuilding} and {@code updateBuilding}.
   *
   * @param version the version of the mandate
   * @param building the building
   */
  record BuildingRequest(@NotNull @Min(0) Long version, @NotNull BuildingInput building) {}
}
