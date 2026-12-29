package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.OfficeQuery;
import de.vera.next.mandate.internal.MandateQueries;
import de.vera.next.mandate.internal.MandateQueries.OpenQuery;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the queries of the office at the own mandates (046 contracts/api.md). Only
 * translates between HTTP and {@link MandateQueries}, which checks caller, ownership, text, state
 * and limits. Never names who of the office asked (FR-025).
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/mandates", produces = MediaType.APPLICATION_JSON_VALUE)
class MandateQueryController {

  /**
   * Longest answer accepted at all; a technical limit above the 2,000 characters of the rule, whose
   * excess the service answers at the field.
   */
  private static final int MAX_RAW_TEXT = 8000;

  private final MandateQueries queries;

  /**
   * Creates the controller.
   *
   * @param queries the queries
   */
  MandateQueryController(MandateQueries queries) {
    this.queries = queries;
  }

  /**
   * Operation {@code listOpenQueries}: the hint above the mandate list.
   *
   * @return the own mandates with an open query, the oldest first
   */
  @GetMapping("/queries")
  OpenQueries listOpenQueries() {
    return new OpenQueries(queries.open());
  }

  /**
   * Operation {@code listMandateQueries}.
   *
   * @param mandateId the public ID
   * @return all queries of the mandate, newest first
   */
  @GetMapping("/{mandateId}/queries")
  Queries listMandateQueries(@PathVariable String mandateId) {
    return Queries.of(queries.of(mandateId));
  }

  /**
   * Operation {@code answerMandateQuery}.
   *
   * @param mandateId the public ID
   * @param queryId the query
   * @param body the answer
   * @return all queries of the mandate, newest first
   */
  @PostMapping(
      path = "/{mandateId}/queries/{queryId}/answer",
      consumes = MediaType.APPLICATION_JSON_VALUE)
  Queries answerMandateQuery(
      @PathVariable String mandateId,
      @PathVariable String queryId,
      @Valid @RequestBody AnswerText body) {
    return Queries.of(queries.answer(mandateId, queryId, body.text()));
  }

  /**
   * Answer of {@code listOpenQueries} (contracts/openapi.yaml: OpenQueries).
   *
   * @param mandates the mandates
   */
  record OpenQueries(List<OpenQuery> mandates) {

    /**
     * Copies the list.
     *
     * @param mandates the mandates
     */
    OpenQueries {
      mandates = List.copyOf(mandates);
    }
  }

  /**
   * The queries of a mandate (contracts/openapi.yaml: MandateQueries).
   *
   * @param queries the queries, newest first
   */
  record Queries(List<Entry> queries) {

    /**
     * Copies the list.
     *
     * @param queries the queries
     */
    Queries {
      queries = List.copyOf(queries);
    }

    /**
     * Converts the queries without their author.
     *
     * @param queries the queries
     * @return the answer
     */
    static Queries of(List<OfficeQuery> queries) {
      return new Queries(
          queries.stream()
              .map(query ->
                  new Entry(
                      query.id(),
                      query.question(),
                      query.askedAt(),
                      query.status(),
                      query.answer(),
                      query.answeredAt()))
              .toList());
    }
  }

  /**
   * A query at the mandate.
   *
   * @param id the ID, needed for the answer
   * @param question the text
   * @param askedAt when it was asked
   * @param status open, answered or closed
   * @param answer the answer, if any
   * @param answeredAt when it was answered
   */
  record Entry(
      String id,
      String question,
      Instant askedAt,
      OfficeQuery.Status status,
      @Nullable String answer,
      @Nullable Instant answeredAt) {

    @Override
    public String toString() {
      return "Entry[id=" + id + "]";
    }
  }

  /**
   * Body of {@code answerMandateQuery}; a missing text is answered by the service at its field.
   *
   * @param text the answer
   */
  record AnswerText(@Nullable @Size(max = MAX_RAW_TEXT) String text) {

    /**
     * Hides the text.
     *
     * @return the name only
     */
    @Override
    public String toString() {
      return "AnswerText[redacted]";
    }
  }
}
