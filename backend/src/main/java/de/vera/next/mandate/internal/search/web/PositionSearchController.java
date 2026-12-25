package de.vera.next.mandate.internal.search.web;

import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.search.PositionSearch;
import de.vera.next.mandate.internal.search.SearchResult;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Search for insurance positions (026 contracts/api.md), only for the logged in trusted person and
 * only in her own mandates. It changes nothing; POST keeps the term out of the address (FR-016).
 */
@RestController
class PositionSearchController {

  private final PositionSearch search;
  private final TrustedPersons trustedPersons;

  /**
   * Creates the controller.
   *
   * @param search the search
   * @param trustedPersons the logged in trusted person
   */
  PositionSearchController(PositionSearch search, TrustedPersons trustedPersons) {
    this.search = search;
    this.trustedPersons = trustedPersons;
  }

  /**
   * Searches positions ({@code searchPositions}).
   *
   * @param input the unchecked search
   * @return the hits
   */
  @PostMapping(
      path = "/api/mandates/position-search",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  SearchResult search(@RequestBody PositionSearch.Input input) {
    return search.search(trustedPersons.current(), input);
  }
}
