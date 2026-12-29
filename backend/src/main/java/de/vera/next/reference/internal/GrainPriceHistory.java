package de.vera.next.reference.internal;

import de.vera.next.reference.Grain;
import de.vera.next.reference.GrainPriceIssue;
import de.vera.next.reference.GrainPrices;
import de.vera.next.reference.internal.ReferenceStore.StoredIssue;
import de.vera.next.reference.internal.lfl.PriceTelegram.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Service;

/** The adopted prices for grain from the stored issues (docs/adr/0035). */
@Service
@ConditionalOnWebApplication
class GrainPriceHistory implements GrainPrices {

  /** Issues read at most: one per month, so far more than the longest period of ten years. */
  private static final int MAX_ISSUES = 240;

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** The published grain by row of the telegram. */
  private static final Map<Row, Grain> GRAIN =
      new EnumMap<>(
          Map.of(
              Row.WHEAT_BREAD, Grain.WHEAT_BREAD,
              Row.MALTING_BARLEY, Grain.MALTING_BARLEY,
              Row.FEED_BARLEY, Grain.FEED_BARLEY,
              Row.GRAIN_MAIZE, Grain.GRAIN_MAIZE));

  private final ReferenceStore store;

  /**
   * Creates the service.
   *
   * @param store the stored issues
   */
  GrainPriceHistory(ReferenceStore store) {
    this.store = store;
  }

  @Override
  public List<GrainPriceIssue> issues() {
    return store.issues(MAX_ISSUES).stream().map(GrainPriceHistory::published).toList();
  }

  /**
   * Reduces a stored issue to the published values.
   *
   * @param issue the stored issue
   * @return month, day of adoption and prices for grain
   */
  private static GrainPriceIssue published(StoredIssue issue) {
    Map<Grain, BigDecimal> prices = new EnumMap<>(Grain.class);
    issue
        .prices()
        .forEach((row, price) -> {
          Grain grain = GRAIN.get(row);
          if (grain != null) {
            prices.put(grain, price);
          }
        });
    return new GrainPriceIssue(
        issue.month(), LocalDate.ofInstant(issue.adoptedAt(), BERLIN), prices);
  }
}
