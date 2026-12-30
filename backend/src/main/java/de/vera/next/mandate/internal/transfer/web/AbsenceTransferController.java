package de.vera.next.mandate.internal.transfer.web;

import de.vera.next.mandate.internal.transfer.AbsenceTransfers;
import de.vera.next.mandate.internal.transfer.OfferInput;
import de.vera.next.mandate.internal.transfer.TransferView;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for handing over the mandates of a locked account (049 contracts/api.md), only for
 * Geschäftsführer and administrators. Only translates between HTTP and {@link AbsenceTransfers},
 * which checks caller, values, state and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/absence-transfers", produces = MediaType.APPLICATION_JSON_VALUE)
class AbsenceTransferController {

  private final AbsenceTransfers transfers;

  /**
   * Creates the controller.
   *
   * @param transfers the transfers
   */
  AbsenceTransferController(AbsenceTransfers transfers) {
    this.transfers = transfers;
  }

  /**
   * Operation {@code listAbsenceTransfers}.
   *
   * @return locked accounts with mandates and the transfers about them
   */
  @GetMapping
  TransferView.Absences listAbsenceTransfers() {
    return transfers.list();
  }

  /**
   * Operation {@code listAbsenceTransferCandidates}.
   *
   * @param from the locked account
   * @return its mandates and who can take them over
   */
  @GetMapping("/candidates")
  TransferView.Candidates listAbsenceTransferCandidates(@RequestParam String from) {
    return transfers.candidates(from);
  }

  /**
   * Operation {@code offerAbsenceTransfer}.
   *
   * @param offer the offer
   * @param request the request, for the renewed login
   * @return the open transfer
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  TransferView offerAbsenceTransfer(@RequestBody AbsenceOffer offer, HttpServletRequest request) {
    return transfers.offer(
        offer.from(), new OfferInput(offer.to(), offer.reason(), offer.mandateIds()), request);
  }

  /**
   * Operation {@code withdrawAbsenceTransfer}.
   *
   * @param transferId the transfer
   * @return the withdrawn transfer
   */
  @PostMapping("/{transferId}/withdrawal")
  TransferView withdrawAbsenceTransfer(@PathVariable String transferId) {
    return transfers.withdraw(transferId);
  }

  /**
   * Body of {@code offerAbsenceTransfer}; the service answers missing values at their field.
   *
   * @param from the locked account
   * @param to the new trusted person
   * @param reason the reason
   * @param mandateIds the mandates
   */
  record AbsenceOffer(
      @Nullable String from,
      @Nullable String to,
      @Nullable String reason,
      @Nullable List<@Nullable String> mandateIds) {}
}
