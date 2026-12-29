package de.vera.next.annex.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.internal.AnnexBody.PlainText;
import de.vera.next.annex.internal.AnnexBody.Sheet;
import de.vera.next.annex.internal.document.ProductSheet;
import de.vera.next.annex.internal.document.SheetField;
import java.time.Instant;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * The published texts in the collection {@code annex_texts} (041 and 043 data-model.md). Only reads
 * and inserts; the database role of the application allows nothing else (plan T-A4).
 */
@Component
class AnnexTextStore {

  /** One document per version. */
  static final String COLLECTION = "annex_texts";

  private static final String KIND = "kind";
  private static final String NUMBER = "number";
  private static final String TEXT = "text";
  private static final String SHEET = "sheet";
  private static final String PUBLISHED_AT = "publishedAt";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  AnnexTextStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a version.
   *
   * @param text the version
   * @throws DuplicateKeyException if the number exists already
   */
  void insert(AnnexText text) {
    Document stored =
        new Document("_id", text.id())
            .append(KIND, text.kind().name())
            .append(NUMBER, text.number())
            .append(PUBLISHED_AT, Date.from(text.publishedAt()));
    switch (text.body()) {
      case PlainText plain -> stored.append(TEXT, plain.text());
      case Sheet sheet -> stored.append(SHEET, document(sheet.sheet()));
    }
    mongo.insert(stored, COLLECTION);
  }

  /**
   * The newest version of an annex.
   *
   * @param kind the annex
   * @return the version, or empty without text
   */
  Optional<AnnexText> latest(AnnexKind kind) {
    return newest(of(kind));
  }

  /**
   * The version that applied at a time.
   *
   * @param kind the annex
   * @param time the time
   * @return the newest version published until then, or empty if there was none yet
   */
  Optional<AnnexText> at(AnnexKind kind, Instant time) {
    return newest(of(kind).addCriteria(where(PUBLISHED_AT).lte(Date.from(time))));
  }

  /**
   * A version by its number.
   *
   * @param kind the annex
   * @param number the number
   * @return the version, or empty
   */
  Optional<AnnexText> find(AnnexKind kind, int number) {
    return newest(of(kind).addCriteria(where(NUMBER).is(number)));
  }

  /**
   * All versions of an annex without their texts.
   *
   * @param kind the annex
   * @return the versions, newest first
   */
  List<AnnexText.Version> versions(AnnexKind kind) {
    Query query = of(kind).with(Sort.by(Sort.Direction.DESC, NUMBER));
    query.fields().exclude(TEXT, SHEET);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(stored -> new AnnexText.Version(stored.getInteger(NUMBER), publishedAt(stored)))
        .toList();
  }

  /**
   * The version with the highest number.
   *
   * @param query the versions to look at
   * @return the version, or empty
   */
  private Optional<AnnexText> newest(Query query) {
    Document stored =
        mongo.findOne(query.with(Sort.by(Sort.Direction.DESC, NUMBER)), Document.class, COLLECTION);
    return Optional.ofNullable(stored)
        .map(found ->
            new AnnexText(
                AnnexKind.valueOf(found.getString(KIND)),
                found.getInteger(NUMBER),
                body(found),
                publishedAt(found)));
  }

  /**
   * The content of a version: exactly one of text and sheet (043 data-model.md).
   *
   * @param stored the document
   * @return the content
   */
  private static AnnexBody body(Document stored) {
    Document sheet = stored.get(SHEET, Document.class);
    if (sheet == null) {
      return new PlainText(stored.getString(TEXT));
    }
    Map<SheetField, String> texts = new EnumMap<>(SheetField.class);
    for (SheetField field : SheetField.values()) {
      texts.put(field, sheet.getString(field.key()));
    }
    return new Sheet(new ProductSheet(texts));
  }

  /**
   * The document of a sheet.
   *
   * @param sheet the sheet
   * @return the texts by the names of their fields
   */
  private static Document document(ProductSheet sheet) {
    Document document = new Document();
    sheet.texts().forEach((field, text) -> document.append(field.key(), text));
    return document;
  }

  /**
   * The query for the versions of an annex.
   *
   * @param kind the annex
   * @return the query
   */
  private static Query of(AnnexKind kind) {
    return Query.query(where(KIND).is(kind.name()));
  }

  /**
   * Reads the time of publication.
   *
   * @param stored the document
   * @return the time
   */
  private static Instant publishedAt(Document stored) {
    return stored.getDate(PUBLISHED_AT).toInstant();
  }
}
