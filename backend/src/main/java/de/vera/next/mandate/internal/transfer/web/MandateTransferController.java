package de.vera.next.mandate.internal.transfer.web;

import de.vera.next.mandate.internal.transfer.MandateTransfers;
import de.vera.next.mandate.internal.transfer.OfferInput;
import de.vera.next.mandate.internal.transfer.TransferView;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for handing over own mandates (049 contracts/api.md). Only translates between HTTP and
 * {@link MandateTransfers}, which checks caller, values, state and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/mandates/transfers", produces = MediaType.APPLICATION_JSON_VALUE)
class MandateTransferController {

  private final MandateTransfers transfers;

  /**
   * Creates the controller.
   *
   * @param transfers the transfers
   */
  MandateTransferController(MandateTransfers transfers) {
    this.transfers = transfers;
  }

  /**
   * Operation {@code listTransfers}.
   *
   * @return the own transfers, open ones first
   */
  @GetMapping
  Transfers listTransfers() {
    return new Transfers(transfers.list());
  }

  /**
   * Operation {@code countTransfers}: the hint above the mandate list.
   *
   * @return the number of offers waiting for the caller
   */
  @GetMapping("/count")
  Count countTransfers() {
    return new Count(transfers.countIncoming());
  }

  /**
   * Operation {@code listTransferCandidates}.
   *
   * @return own mandates and who can take them over
   */
  @GetMapping("/candidates")
  TransferView.Candidates listTransferCandidates() {
    return transfers.candidates();
  }

  /**
   * Operation {@code offerTransfer}.
   *
   * @param input the offer
   * @param request the request, for the renewed login
   * @return the open transfer
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  TransferView offerTransfer(@RequestBody OfferInput input, HttpServletRequest request) {
    return transfers.offer(input, request);
  }

  /**
   * Operation {@code acceptTransfer}.
   *
   * @param transferId the transfer
   * @return the accepted transfer
   */
  @PostMapping("/{transferId}/acceptance")
  TransferView acceptTransfer(@PathVariable String transferId) {
    return transfers.accept(transferId);
  }

  /**
   * Operation {@code refuseTransfer}.
   *
   * @param transferId the transfer
   * @return the refused transfer
   */
  @PostMapping("/{transferId}/refusal")
  TransferView refuseTransfer(@PathVariable String transferId) {
    return transfers.refuse(transferId);
  }

  /**
   * Operation {@code withdrawTransfer}.
   *
   * @param transferId the transfer
   * @return the withdrawn transfer
   */
  @PostMapping("/{transferId}/withdrawal")
  TransferView withdrawTransfer(@PathVariable String transferId) {
    return transfers.withdraw(transferId);
  }

  /**
   * Answer of {@code listTransfers} (contracts/openapi.yaml: MandateTransfers).
   *
   * @param transfers the transfers
   */
  record Transfers(List<TransferView> transfers) {

    /**
     * Copies the list.
     *
     * @param transfers the transfers
     */
    Transfers {
      transfers = List.copyOf(transfers);
    }
  }

  /**
   * Answer of {@code countTransfers} (contracts/openapi.yaml: TransferCount).
   *
   * @param incoming the number of waiting offers
   */
  record Count(long incoming) {}
}
