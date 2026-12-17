package de.vera.next.reference.internal;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import de.vera.next.reference.internal.genesis.Culture;
import de.vera.next.reference.internal.genesis.GenesisYields;
import de.vera.next.reference.internal.genesis.GenesisYields.Yield;
import de.vera.next.reference.internal.lfl.PriceTelegram.Prices;
import de.vera.next.reference.internal.lfl.PriceTelegram.Row;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * The reference values and the state of their fetches (014 data-model: collections {@value
 * #YIELDS}, {@value #PRICE_ISSUES}, {@value #STATUS}). No personal data, so nothing is encrypted.
 */
@Component
@ConditionalOnWebApplication
public class ReferenceStore {

  /** Current yield per crop, one document each. */
  public static final String YIELDS = "reference_yields";

  /** Adopted issues of the price telegram, the history. */
  public static final String PRICE_ISSUES = "reference_price_issues";

  /** State of the fetches, one document per source. */
  public static final String STATUS = "reference_status";

  /** The sources. */
  public enum Source {
    /** Yields from Destatis. */
    YIELDS,
    /** Prices from the LfL-Preistelegramm. */
    PRICES
  }

  /** Result of a fetch. */
  public enum Outcome {
    /** New values adopted. */
    ADOPTED,
    /** Nothing new. */
    UNCHANGED,
    /** Values refused; the previous ones stay. */
    REJECTED,
    /** Source not reachable. */
    UNREACHABLE,
    /** Switched off or without token. */
    NOT_CONFIGURED
  }

  /**
   * A stored yield.
   *
   * @param culture the crop
   * @param harvestYear the harvest year
   * @param yieldPerHectare dt/ha with one decimal
   * @param adoptedAt when adopted
   */
  public record StoredYield(
      Culture culture, int harvestYear, BigDecimal yieldPerHectare, Instant adoptedAt) {}

  /**
   * A stored issue of the price telegram.
   *
   * @param month the issue month
   * @param calendarWeek the newest week of the table
   * @param editedOn the date of „Bearbeitungsstand“, or {@code null}
   * @param prices €/dt per row
   * @param adoptedAt when adopted
   */
  public record StoredIssue(
      YearMonth month,
      int calendarWeek,
      @Nullable LocalDate editedOn,
      Map<Row, BigDecimal> prices,
      Instant adoptedAt) {}

  /**
   * A refused fetch.
   *
   * @param at when
   * @param reason why
   * @param detail short explanation without content, or {@code null}
   */
  public record Rejection(Instant at, RejectionReason reason, @Nullable String detail) {}

  /**
   * The state of a source.
   *
   * @param source the source
   * @param lastAttemptAt the last attempt
   * @param lastOutcome its result
   * @param lastAdoptedAt the last adoption, or {@code null}
   * @param lastRejection the last refusal since the last adoption, or {@code null}
   */
  public record Status(
      Source source,
      Instant lastAttemptAt,
      Outcome lastOutcome,
      @Nullable Instant lastAdoptedAt,
      @Nullable Rejection lastRejection) {}

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  ReferenceStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Returns the current yields.
   *
   * @return one per crop, in the order of {@link Culture}
   */
  public List<StoredYield> yields() {
    Map<Culture, StoredYield> found = new EnumMap<>(Culture.class);
    for (Document document : mongo.getCollection(YIELDS).find()) {
      Culture culture = enumOrNull(Culture.class, document.getString("_id"));
      if (culture != null) {
        found.put(
            culture,
            new StoredYield(
                culture,
                document.getInteger("harvestYear", 0),
                new BigDecimal(document.getString("yieldPerHectare")),
                document.getDate("adoptedAt").toInstant()));
      }
    }
    return List.copyOf(found.values());
  }

  /**
   * Replaces the yields of the crops given; others stay.
   *
   * @param yields the checked yields
   * @param at when adopted
   * @return true if any value or year differs from the stored one
   */
  public boolean replaceYields(Map<Culture, Yield> yields, Instant at) {
    Map<Culture, StoredYield> stored = new EnumMap<>(Culture.class);
    yields().forEach(yield -> stored.put(yield.culture(), yield));
    boolean changed = false;
    for (Map.Entry<Culture, Yield> entry : yields.entrySet()) {
      Yield yield = entry.getValue();
      StoredYield before = stored.get(entry.getKey());
      if (before != null
          && before.harvestYear() == yield.harvestYear()
          && before.yieldPerHectare().compareTo(yield.yieldPerHectare()) == 0) {
        continue;
      }
      changed = true;
      mongo
          .getCollection(YIELDS)
          .replaceOne(
              Filters.eq("_id", entry.getKey().name()),
              new Document("_id", entry.getKey().name())
                  .append("harvestYear", yield.harvestYear())
                  .append("yieldPerHectare", yield.yieldPerHectare().toPlainString())
                  .append("table", GenesisYields.TABLE)
                  .append("adoptedAt", Date.from(at)),
              new ReplaceOptions().upsert(true));
    }
    return changed;
  }

  /**
   * Returns the newest adopted issue.
   *
   * @return the issue, or {@code null} if none
   */
  public @Nullable StoredIssue newestIssue() {
    List<StoredIssue> issues = issues(1);
    return issues.isEmpty() ? null : issues.getFirst();
  }

  /**
   * Returns the adopted issues, newest first.
   *
   * @param limit the most issues
   * @return the issues
   */
  public List<StoredIssue> issues(int limit) {
    List<StoredIssue> issues = new ArrayList<>();
    for (Document document :
        mongo.getCollection(PRICE_ISSUES).find().sort(Sorts.descending("_id")).limit(limit)) {
      issues.add(issue(document));
    }
    return issues;
  }

  /**
   * Stores an adopted issue once.
   *
   * @param prices the checked prices
   * @param sourceUrl the address of the PDF
   * @param sha256 the checksum of the PDF
   * @param at when adopted
   * @return true if stored, false if the issue is known already
   */
  public boolean insertIssue(Prices prices, String sourceUrl, String sha256, Instant at) {
    Document values = new Document();
    for (Row row : Row.values()) {
      BigDecimal price = prices.prices().get(row);
      if (price != null) {
        values.append(row.name(), price.toPlainString());
      }
    }
    LocalDate editedOn = prices.editedOn();
    Document document =
        new Document("_id", prices.month().toString())
            .append("issueMonth", prices.month().toString())
            .append("calendarWeek", prices.calendarWeek())
            .append("editedOn", editedOn == null ? null : editedOn.toString())
            .append("prices", values)
            .append("sourceUrl", sourceUrl)
            .append("sha256", sha256)
            .append("adoptedAt", Date.from(at));
    try {
      mongo.getCollection(PRICE_ISSUES).insertOne(document);
      return true;
    } catch (MongoWriteException e) {
      if (e.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
        return false;
      }
      throw e;
    }
  }

  /**
   * Returns the state of a source.
   *
   * @param source the source
   * @return the state, or {@code null} before the first attempt
   */
  public @Nullable Status status(Source source) {
    Document document = mongo.getCollection(STATUS).find(Filters.eq("_id", source.name())).first();
    if (document == null) {
      return null;
    }
    Outcome outcome = enumOrNull(Outcome.class, document.getString("lastOutcome"));
    Date attempt = document.getDate("lastAttemptAt");
    if (outcome == null || attempt == null) {
      return null;
    }
    Date adopted = document.getDate("lastAdoptedAt");
    Rejection rejection = null;
    Document refused = document.get("lastRejection", Document.class);
    if (refused != null) {
      RejectionReason reason = enumOrNull(RejectionReason.class, refused.getString("reason"));
      Date at = refused.getDate("at");
      if (reason != null && at != null) {
        rejection = new Rejection(at.toInstant(), reason, refused.getString("detail"));
      }
    }
    return new Status(
        source,
        attempt.toInstant(),
        outcome,
        adopted == null ? null : adopted.toInstant(),
        rejection);
  }

  /**
   * Records an attempt. An adoption clears the last refusal; a refusal replaces it; other results
   * keep it, so it stays visible until values are adopted again (data-model).
   *
   * @param source the source
   * @param outcome the result
   * @param rejection the refusal for {@link Outcome#REJECTED}, else {@code null}
   * @param at when
   */
  public void record(Source source, Outcome outcome, @Nullable Rejection rejection, Instant at) {
    List<Bson> updates = new ArrayList<>();
    updates.add(Updates.set("lastAttemptAt", Date.from(at)));
    updates.add(Updates.set("lastOutcome", outcome.name()));
    if (outcome == Outcome.ADOPTED) {
      updates.add(Updates.set("lastAdoptedAt", Date.from(at)));
      updates.add(Updates.set("lastRejection", null));
    } else if (rejection != null) {
      updates.add(
          Updates.set(
              "lastRejection",
              new Document("at", Date.from(rejection.at()))
                  .append("reason", rejection.reason().name())
                  .append("detail", rejection.detail())));
    }
    mongo
        .getCollection(STATUS)
        .updateOne(
            Filters.eq("_id", source.name()),
            Updates.combine(updates),
            new UpdateOptions().upsert(true));
  }

  /**
   * Reads a stored issue.
   *
   * @param document the document
   * @return the issue
   */
  private static StoredIssue issue(Document document) {
    Map<Row, BigDecimal> prices = new EnumMap<>(Row.class);
    Document values = document.get("prices", Document.class);
    if (values != null) {
      for (Row row : Row.values()) {
        String value = values.getString(row.name());
        if (value != null) {
          prices.put(row, new BigDecimal(value));
        }
      }
    }
    String editedOn = document.getString("editedOn");
    return new StoredIssue(
        YearMonth.parse(document.getString("issueMonth")),
        document.getInteger("calendarWeek", 0),
        editedOn == null ? null : LocalDate.parse(editedOn),
        prices,
        document.getDate("adoptedAt").toInstant());
  }

  /**
   * Reads a constant.
   *
   * @param type the enum
   * @param name the stored name
   * @param <E> the enum type
   * @return the constant, or {@code null} if unknown
   */
  private static <E extends Enum<E>> @Nullable E enumOrNull(Class<E> type, @Nullable String name) {
    if (name == null) {
      return null;
    }
    try {
      return Enum.valueOf(type, name);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
