package de.vera.next.mandate.internal.review;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.HarvestYieldUnit;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.ReviewCandidate;
import de.vera.next.reference.Grain;
import de.vera.next.reference.GrainPriceIssue;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** Invented mandates and prices for the tests of the review (040). */
final class ReviewTestData {

  /** Utility class. */
  private ReviewTestData() {}

  /**
   * A mandate that is active and not terminated.
   *
   * @param closedOn day of the last closing
   * @param reviewedOn day of the last review without a change
   * @param content the last closed version
   * @return the mandate
   */
  static ReviewCandidate candidate(
      @Nullable String closedOn, @Nullable String reviewedOn, Supplier<MandateContent> content) {
    return new ReviewCandidate(
        "m-1", 30000, true, day(closedOn), day(reviewedOn), null, content, content);
  }

  /**
   * Reads a day.
   *
   * @param text the ISO text
   * @return the day, or null
   */
  private static @Nullable LocalDate day(@Nullable String text) {
    return text == null ? null : LocalDate.parse(text);
  }

  /**
   * A content with harvest positions; its insured sum 1 is their total.
   *
   * @param positions the positions
   * @return the content
   */
  static MandateContent harvest(Position... positions) {
    BigDecimal zero = new BigDecimal("0.00");
    BigDecimal total = Stream.of(positions).map(Position::amount).reduce(zero, BigDecimal::add);
    return new MandateContent(
            new MandateContent.Policyholder(null, "Josef", "Huber", null),
            new MandateContent.Address("Dorfstraße", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2020, 1, 1),
            null,
            null,
            null,
            false,
            new MandateContent.InsuredSums(total, zero, zero, zero, zero, zero, zero, zero, zero))
        .withPositions(List.of(positions));
  }

  /**
   * A harvest position.
   *
   * @param crop the crop type
   * @param amount the amount
   * @return the position
   */
  static Position position(CropType crop, String amount) {
    BigDecimal one = BigDecimal.ONE;
    return new Position(
        "p-" + crop,
        PositionKind.HARVEST,
        "harvestValue",
        "Ernte",
        new BigDecimal(amount),
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        new HarvestDetails(
            crop,
            crop.byArea() ? one : null,
            crop.byArea() ? one : null,
            crop == CropType.SPECIAL_CROP ? HarvestYieldUnit.KILOGRAM : null,
            crop.byQuantity() ? one : null,
            crop.calculated() ? one : null),
        Instant.EPOCH,
        null,
        null);
  }

  /**
   * An issue with a price for each kind of grain.
   *
   * @param month the month
   * @param adoptedOn the day of adoption
   * @param price the price of every kind of grain
   * @return the issue
   */
  static GrainPriceIssue issue(String month, String adoptedOn, String price) {
    BigDecimal value = new BigDecimal(price);
    return issue(
        month,
        adoptedOn,
        Map.of(
            Grain.WHEAT_BREAD, value,
            Grain.MALTING_BARLEY, value,
            Grain.FEED_BARLEY, value,
            Grain.GRAIN_MAIZE, value));
  }

  /**
   * An issue with chosen prices.
   *
   * @param month the month
   * @param adoptedOn the day of adoption
   * @param prices the prices
   * @return the issue
   */
  static GrainPriceIssue issue(String month, String adoptedOn, Map<Grain, BigDecimal> prices) {
    return new GrainPriceIssue(YearMonth.parse(month), LocalDate.parse(adoptedOn), prices);
  }
}
