package de.vera.next.reference.internal.web;

import de.vera.next.reference.internal.ReferenceStore;
import de.vera.next.reference.internal.ReferenceStore.StoredIssue;
import de.vera.next.reference.internal.ReferenceStore.StoredYield;
import de.vera.next.reference.internal.lfl.PriceTelegram.Row;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Views of the reference values with every field of the contract (014 contracts/api.md). */
final class ReferenceViews {

  /** Utility class. */
  private ReferenceViews() {}

  /**
   * The current values.
   *
   * @param store the stored values
   * @return {@code yields} and {@code prices}
   */
  static Map<String, @Nullable Object> current(ReferenceStore store) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("yields", store.yields().stream().map(ReferenceViews::yieldView).toList());
    StoredIssue newest = store.newestIssue();
    view.put("prices", newest == null ? null : issue(newest));
    return view;
  }

  /**
   * The view of a yield.
   *
   * @param yield the yield
   * @return the view
   */
  static Map<String, Object> yieldView(StoredYield yield) {
    Map<String, Object> view = new LinkedHashMap<>();
    view.put("culture", yield.culture().name());
    view.put("harvestYear", yield.harvestYear());
    view.put("yieldPerHectare", yield.yieldPerHectare().toPlainString());
    return view;
  }

  /**
   * The view of an issue.
   *
   * @param issue the issue
   * @return the view
   */
  static Map<String, @Nullable Object> issue(StoredIssue issue) {
    Map<String, @Nullable Object> view = new LinkedHashMap<>();
    view.put("issueMonth", issue.month().toString());
    view.put("calendarWeek", issue.calendarWeek());
    LocalDate editedOn = issue.editedOn();
    view.put("editedOn", editedOn == null ? null : editedOn.toString());
    view.put("adoptedAt", issue.adoptedAt().toString());
    Map<String, String> prices = new LinkedHashMap<>();
    for (Row row : Row.values()) {
      BigDecimal price = issue.prices().get(row);
      if (price != null) {
        prices.put(row.name(), price.setScale(2).toPlainString());
      }
    }
    view.put("prices", prices);
    return view;
  }

  /**
   * Keeps a list type for the views.
   *
   * @param issues the issues
   * @return their views
   */
  static List<Map<String, @Nullable Object>> issues(List<StoredIssue> issues) {
    return issues.stream().map(ReferenceViews::issue).toList();
  }
}
