package de.vera.next.mandate.internal.list.web;

import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.list.ListRequest;
import de.vera.next.mandate.internal.list.MandateList;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * List of the own mandates (028 contracts/api.md), only for the logged in trusted person. It
 * changes nothing; POST keeps the term out of the address (FR-017).
 */
@RestController
class MandateListController {

  private final MandateList list;
  private final TrustedPersons trustedPersons;

  /**
   * Creates the controller.
   *
   * @param list the list
   * @param trustedPersons the logged in trusted person
   */
  MandateListController(MandateList list, TrustedPersons trustedPersons) {
    this.list = list;
    this.trustedPersons = trustedPersons;
  }

  /**
   * Lists the own mandates ({@code listMandates}).
   *
   * @param input the unchecked request
   * @return the page
   */
  @PostMapping(
      path = "/api/mandates/list",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  MandatePageResponse list(@RequestBody ListRequest.Input input) {
    return MandatePageResponse.of(list.list(trustedPersons.current(), input));
  }
}
