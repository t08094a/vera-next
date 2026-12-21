package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateHouseholdOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint of the order of the household contents by drag and drop (contracts/openapi.yaml, tag
 * positions, operation {@code reorderHousehold}; spec 016 FR-006a, FR-006b).
 *
 * <p>Only translates between HTTP and the service; it checks caller, input, ownership, status,
 * version and that the order names exactly the own buildings and rooms. The change answers with the
 * whole mandate and its new version.
 */
@RestController
@RequestMapping(path = "/api/mandates/{mandateId}/household-order")
class HouseholdOrderController {

  private final MandateHouseholdOrder order;
  private final BankDirectory banks;
  private final MandateDepreciation depreciation;

  /**
   * Creates the controller.
   *
   * @param order the order of the household contents
   * @param banks the bank sort code directory in use, for the answer
   * @param depreciation the depreciation plans of single items, for the answer (019)
   */
  HouseholdOrderController(
      MandateHouseholdOrder order,
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation) {
    this.order = order;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
  }

  /**
   * Operation {@code reorderHousehold}.
   *
   * @param mandateId the mandate
   * @param body version and order
   * @return the mandate after the change
   */
  @PutMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse reorder(@PathVariable String mandateId, @Valid @RequestBody OrderRequest body) {
    return MandateResponse.of(
        order.reorder(mandateId, body.version(), body.order()), banks, depreciation);
  }

  /**
   * Body of {@code reorderHousehold}.
   *
   * @param version the version of the mandate
   * @param order the new order
   */
  record OrderRequest(@NotNull @Min(0) Long version, @NotNull HouseholdOrderInput order) {}
}
