package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import com.mongodb.MongoException;
import de.vera.next.mandate.FreePositions;
import de.vera.next.mandate.internal.search.SearchText;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Implementation of {@link FreePositions} (048 research R3): decrypts one mandate after the other
 * and keeps only the published fields. Ended, restricted, reduced and deleted mandates are left out
 * in the database, so their content is never decrypted.
 */
@Service
@ConditionalOnWebApplication
class FreePositionsService implements FreePositions {

  private static final Logger LOG = LoggerFactory.getLogger(FreePositionsService.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Mandates read per round trip. */
  private static final int BATCH = 100;

  /** Last day of the contract, stored as ISO date, so text order is day order. */
  private static final String ENDS_ON = "termination.endsOn";

  private static final String STATUS = "status";

  private final MongoTemplate mongo;
  private final ContentProtection protection;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param mongo database access
   * @param protection decryption of the content
   * @param clock time source
   */
  FreePositionsService(MongoTemplate mongo, ContentProtection protection, Clock clock) {
    this.mongo = mongo;
    this.protection = protection;
    this.clock = clock;
  }

  @Override
  public Reading read() {
    List<Found> positions = new ArrayList<>();
    int mandates = 0;
    int unreadable = 0;
    try (Stream<Document> documents =
        mongo.stream(running(), Document.class, MandateRepository.COLLECTION)) {
      for (Document document : (Iterable<Document>) documents::iterator) {
        mandates++;
        if (!addPositions(document, positions)) {
          unreadable++;
        }
      }
    }
    return new Reading(positions, mandates - unreadable, unreadable);
  }

  @Override
  public boolean isFree(String mandateId, String positionId, String insuredSum) {
    Document found =
        mongo.findOne(
            Query.query(
                unreduced(where("_id").is(mandateId)).and(RetentionMarks.RESTRICTED_AT).isNull()),
            Document.class,
            MandateRepository.COLLECTION);
    List<Found> positions = new ArrayList<>();
    if (found != null) {
      addPositions(found, positions);
    }
    return positions.stream()
        .anyMatch(position ->
            position.positionId().equals(positionId) && position.insuredSum().equals(insuredSum));
  }

  @Override
  public Set<String> kept(Collection<String> mandateIds) {
    Query query = Query.query(unreduced(where("_id").in(mandateIds)));
    query.fields().include("_id");
    return mongo.find(query, Document.class, MandateRepository.COLLECTION).stream()
        .map(document -> document.getString("_id"))
        .collect(Collectors.toSet());
  }

  /**
   * Finds the active mandates whose contract has not ended.
   *
   * @return the query
   */
  private Query running() {
    String today = LocalDate.ofInstant(clock.instant(), BERLIN).toString();
    return Query.query(
            where(STATUS)
                .is(MandateStatus.ACTIVE.name())
                .and(RetentionMarks.RESTRICTED_AT)
                .isNull()
                .and(RetentionMarks.REDUCED_AT)
                .isNull()
                .orOperator(where(ENDS_ON).isNull(), where(ENDS_ON).gte(today)))
        .cursorBatchSize(BATCH);
  }

  /**
   * Leaves out deleted and reduced mandates.
   *
   * @param selected the mandates
   * @return the criteria
   */
  private static Criteria unreduced(Criteria selected) {
    return selected
        .and(STATUS)
        .ne(MandateStatus.DELETED.name())
        .and(RetentionMarks.REDUCED_AT)
        .isNull();
  }

  /**
   * Adds the positions of a mandate. One that cannot be decrypted must not hide the others; its
   * failure could quote content, so only its type is logged.
   *
   * @param document the stored mandate
   * @param positions takes the positions
   * @return {@code false} if the mandate cannot be read
   */
  private boolean addPositions(Document document, List<Found> positions) {
    try {
      MandateDocument mandate = MandateDocument.fromBson(document);
      MandateContent content = protection.decrypt(mandate).content();
      positions.addAll(
          content.positions().stream()
              .filter(position -> position.templateId() == null)
              .map(position -> found(mandate.id(), content, position))
              .toList());
      return true;
    } catch (DataAccessException | MongoException databaseFailure) {
      throw databaseFailure;
    } catch (RuntimeException unreadable) {
      LOG.error(
          "A mandate is missing in the evaluation of positions: {}",
          unreadable.getClass().getSimpleName());
      return false;
    }
  }

  /**
   * The published fields of a position.
   *
   * @param mandateId the mandate
   * @param content its content
   * @param position the position
   * @return the fields
   */
  private static Found found(String mandateId, MandateContent content, Position position) {
    GroupKind group = PositionProposals.templateGroup(content, position);
    return new Found(
        mandateId,
        position.id(),
        position.insuredSum(),
        group == null ? null : group.name(),
        position.title(),
        words(position.title()),
        position.amount().multiply(BigDecimal.valueOf(position.quantity())));
  }

  /**
   * The words of a title as the search compares them (026 FR-003), without punctuation.
   *
   * @param title the title
   * @return the words; the whole title if it has neither letter nor digit
   */
  private static List<String> words(String title) {
    String normalized = SearchText.normalize(title);
    List<String> words =
        Arrays.stream(normalized.split("[^\\p{L}\\p{N}]+", -1))
            .filter(word -> !word.isEmpty())
            .toList();
    return words.isEmpty() ? List.of(normalized.isBlank() ? title : normalized) : words;
  }
}
