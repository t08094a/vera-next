package de.vera.next.mandate.internal.web;

import java.util.List;

/**
 * A page of the mandate list (contracts/openapi.yaml: MandatePage).
 *
 * @param items the lines of the page
 * @param page the page, starting at 0
 * @param size the page size
 * @param totalItems the number of all matching mandates
 */
public record MandatePageResponse(
    List<MandateSummaryResponse> items, int page, int size, long totalItems) {}
