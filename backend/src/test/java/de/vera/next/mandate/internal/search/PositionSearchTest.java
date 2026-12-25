package de.vera.next.mandate.internal.search;

import static de.vera.next.mandate.internal.search.TestMandates.content;
import static de.vera.next.mandate.internal.search.TestMandates.mandate;
import static de.vera.next.mandate.internal.search.TestMandates.position;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.SearchMandates;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import de.vera.next.mandate.internal.SearchMandates.Visitor;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.support.TestClock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Limits of a running search (026 FR-008, FR-013, tasks.md T012). */
class PositionSearchTest {

  private final SearchMandates mandates = mock(SearchMandates.class);
  private final SecurityEventLog events = mock(SecurityEventLog.class);
  private final TestClock clock = TestClock.atBerlinTime(LocalDateTime.of(2026, 12, 24, 10, 0));
  private final PositionSearch search =
      new PositionSearch(mandates, mock(UsageLimiter.class), events, clock);

  /**
   * Searches all mandates for „pflug“.
   *
   * @return the result
   */
  private SearchResult searchPflug() {
    return search.search(
        UserId.random(), new PositionSearch.Input("pflug", null, null, null, null));
  }

  /**
   * Lets the reading component pass the given mandates to the search.
   *
   * @param before what happens before each mandate, for example the time that passes
   * @param found the mandates
   */
  private void reads(Runnable before, SearchableMandate... found) {
    when(mandates.next(any(), anyInt(), any()))
        .thenAnswer(call -> {
          Visitor visitor = call.getArgument(2);
          for (SearchableMandate mandate : found) {
            before.run();
            if (!visitor.proceed()) {
              return null;
            }
            visitor.visit(mandate);
          }
          return null;
        });
  }

  /** After 15 seconds the hits so far are returned as incomplete, within a group of mandates. */
  @Test
  @DisplayName("Zeitgrenze je Mandat: bisherige Treffer, als unvollständig gekennzeichnet")
  void stopsAfterTimeLimit() {
    SearchableMandate mandate = mandate(content(position('P', "Pflug", null)));
    reads(() -> clock.advance(Duration.ofSeconds(6)), mandate, mandate, mandate, mandate);

    SearchResult result = searchPflug();

    assertThat(result.complete()).isFalse();
    assertThat(result.hits()).hasSize(2);
    verify(events).record(argThat(event -> event.type() == SecurityEventType.POSITION_SEARCHED));
  }

  /** The time limit also ends the search in one mandate (T037). */
  @Test
  @DisplayName("Zeitgrenze auch bei der Suche in einem Mandat")
  void stopsInOneMandate() {
    when(mandates.one(any(), any(), any(), any()))
        .thenAnswer(call -> {
          clock.advance(Duration.ofSeconds(15));
          Visitor visitor = call.getArgument(3);
          assertThat(visitor.proceed()).isFalse();
          return true;
        });

    SearchResult result =
        search.search(
            UserId.random(), new PositionSearch.Input("pflug", "M".repeat(22), null, null, null));

    assertThat(result.complete()).isFalse();
    assertThat(result.total()).isZero();
  }

  /** The search goes on from the last number until the reading component has no more. */
  @Test
  @DisplayName("liest Gruppe für Gruppe bis zum Ende")
  void readsAllGroups() {
    when(mandates.next(any(), anyInt(), any())).thenReturn(30010, 30020, null);

    assertThat(searchPflug().complete()).isTrue();

    verify(mandates).next(any(), eq(0), any());
    verify(mandates).next(any(), eq(30010), any());
    verify(mandates).next(any(), eq(30020), any());
  }

  /** 200 hits are returned, all are counted. */
  @Test
  @DisplayName("201 Treffer: 200 ausgegeben, 201 gezählt, vollständig")
  void limitsHits() {
    Position[] many =
        IntStream.range(0, SearchResult.MAX_HITS + 1)
            .mapToObj(i -> position((char) ('\u0100' + i), "Pflug " + i, null))
            .toArray(Position[]::new);
    reads(() -> {}, mandate(content(many)));

    SearchResult result = searchPflug();

    assertThat(result.total()).isEqualTo(201);
    assertThat(result.hits()).hasSize(200);
    assertThat(result.complete()).isTrue();
  }

  /** An unreadable mandate makes the result incomplete, also without any hit (FR-013). */
  @Test
  @DisplayName("unlesbares Mandat: unvollständig, auch ohne Treffer")
  void unreadableMandate() {
    when(mandates.next(any(), anyInt(), any()))
        .thenAnswer(call -> {
          Visitor visitor = call.getArgument(2);
          visitor.unreadable();
          return null;
        });

    SearchResult result = searchPflug();

    assertThat(result.total()).isZero();
    assertThat(result.complete()).isFalse();
  }
}
