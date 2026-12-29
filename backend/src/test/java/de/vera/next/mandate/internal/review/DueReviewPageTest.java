package de.vera.next.mandate.internal.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Order and pages of the due mandates (040 FR-004). */
class DueReviewPageTest {

  /**
   * An invented due mandate.
   *
   * @param number the mandate number
   * @param reviewed the day of the last review
   * @return the entry
   */
  private static DueReview due(int number, LocalDate reviewed) {
    return new DueReview(
        "m-" + number, number, "Huber Josef", reviewed, null, new ReviewReasons(3, null));
  }

  /** Those not reviewed the longest come first, on the same day the lower number. */
  @Test
  @DisplayName("am längsten nicht überprüfte zuerst, sonst nach Nummer")
  void order() {
    LocalDate day = LocalDate.of(2023, 1, 2);

    DueReviewPage page =
        DueReviewPage.of(
            List.of(due(1, day), due(4, day.minusDays(1)), due(3, day), due(2, day)), 0, 7);

    assertThat(page.items()).extracting(DueReview::mandateNumber).containsExactly(4, 1, 2, 3);
    assertThat(page.totalItems()).isEqualTo(4);
    assertThat(page.unreadableItems()).isEqualTo(7);
  }

  /** 50 entries per page; behind the end comes the last page. */
  @Test
  @DisplayName("50 je Seite; hinter dem Ende die letzte vorhandene Seite")
  void pages() {
    LocalDate day = LocalDate.of(2023, 1, 2);
    List<DueReview> all = IntStream.rangeClosed(1, 101).mapToObj(i -> due(i, day)).toList();

    assertThat(DueReviewPage.of(all, 0, 0).items()).hasSize(50);
    assertThat(DueReviewPage.of(all, 1, 0).items().getFirst().mandateNumber()).isEqualTo(51);
    assertThat(DueReviewPage.of(all, 9, 0))
        .satisfies(page -> {
          assertThat(page.page()).isEqualTo(2);
          assertThat(page.size()).isEqualTo(50);
          assertThat(page.items()).extracting(DueReview::mandateNumber).containsExactly(101);
        });
    assertThat(DueReviewPage.of(all.subList(0, 100), 9, 0).page()).isEqualTo(1);
    assertThat(DueReviewPage.of(List.of(), 9, 0))
        .isEqualTo(new DueReviewPage(List.of(), 0, 50, 0, 0));
  }
}
