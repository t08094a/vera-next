package de.vera.next.mandate.internal;

import de.vera.next.protection.DataProtector;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * Closed versions with chosen valid-from dates and totals for tests, encrypted like the application
 * does. Saves moving the clock through several closings (027).
 */
public final class VersionedTestMandates {

  /** Utility class. */
  private VersionedTestMandates() {}

  /**
   * A closed version of a test.
   *
   * @param validFrom from when it applies, as ISO date
   * @param total the total insured sum
   */
  public record TestVersion(String validFrom, String total) {}

  /**
   * Replaces the closed versions of a stored mandate. The insurance starts with the first version.
   *
   * @param mongo database access
   * @param protector the encryption
   * @param mandateId the mandate
   * @param versions the versions in the order of their closing
   */
  public static void replaceVersions(
      MongoTemplate mongo, DataProtector protector, String mandateId, TestVersion... versions) {
    replaceVersions(mongo, protector, mandateId, 0, versions);
  }

  /**
   * Replaces the closed versions of a stored mandate by versions with positions, for performance
   * tests. The positions carry texts of a typical length and the amount 0.00, so the totals stay as
   * given.
   *
   * @param mongo database access
   * @param protector the encryption
   * @param mandateId the mandate
   * @param positions the positions of every version
   * @param versions the versions in the order of their closing
   */
  public static void replaceVersions(
      MongoTemplate mongo,
      DataProtector protector,
      String mandateId,
      int positions,
      TestVersion... versions) {
    ContentProtection protection = new ContentProtection(protector);
    MandateDocument mandate =
        MandateDocument.fromBson(
            mongo
                .getCollection(MandateRepository.COLLECTION)
                .find(new Document("_id", mandateId))
                .first());
    List<Position> filling =
        IntStream.range(0, positions).mapToObj(index -> position(index)).toList();
    MandateContent current = protection.decrypt(mandate).content();
    mongo
        .getCollection(MandateVersionStore.COLLECTION)
        .deleteMany(new Document("mandateId", mandateId));
    LocalDate start = LocalDate.parse(versions[0].validFrom());
    for (int i = 0; i < versions.length; i++) {
      StoredContent total = withTotal(current, start, versions[i].total());
      StoredContent content =
          new StoredContent(total.content().withPositions(filling), total.totals());
      int number = i + 1;
      VersionSummary summary = VersionChanges.between(null, content.content());
      mongo
          .getCollection(MandateVersionStore.COLLECTION)
          .insertOne(
              new MandateVersion(
                      "v" + number + "-" + mandateId,
                      mandateId,
                      number,
                      mandate.createdAt(),
                      mandate.createdAt(),
                      LocalDate.parse(versions[i].validFrom()),
                      number == 1 ? VersionKind.NEW : VersionKind.DATA_CHANGE,
                      content.totals().totalSumNew(),
                      content.totals().totalSumPrevious(),
                      protection.encryptVersion(content, mandate.dataKey(), mandateId, number),
                      protection.encryptSummary(summary, mandate.dataKey(), mandateId, number),
                      null)
                  .toBson());
    }
  }

  /**
   * Gives a stored mandate an IBAN that violates the rules, as data taken over from before may have
   * (007 R8). The validation of the interface would refuse it.
   *
   * @param mongo database access
   * @param protector the encryption
   * @param mandateId the mandate, with direct debit
   * @param iban the invalid IBAN
   */
  public static void storeIban(
      MongoTemplate mongo, DataProtector protector, String mandateId, String iban) {
    ContentProtection protection = new ContentProtection(protector);
    Document filter = new Document("_id", mandateId);
    MandateDocument mandate =
        MandateDocument.fromBson(
            mongo.getCollection(MandateRepository.COLLECTION).find(filter).first());
    StoredContent stored = protection.decrypt(mandate);
    MandateContent content = stored.content();
    MandateContent changed =
        new MandateContent(
            content.policyholder(),
            content.address(),
            true,
            new MandateContent.BankAccount(content.policyholder().displayName(), iban),
            content.validFrom(),
            content.memberSince(),
            content.publicNote(),
            content.internalNote(),
            content.vatDeductible(),
            content.insuredSums());
    byte[] encrypted =
        protection.encrypt(
            new StoredContent(changed, stored.totals()), mandate.dataKey(), mandateId);
    mongo
        .getCollection(MandateRepository.COLLECTION)
        .updateOne(filter, new Document("$set", new Document("content", new Binary(encrypted))));
  }

  /**
   * An invented general position without value.
   *
   * @param index the index in the mandate
   * @return the position
   */
  private static Position position(int index) {
    return new Position(
        String.format(Locale.ROOT, "%022d", index),
        PositionKind.GENERAL,
        "deadStock",
        "Mähwerk Nummer " + index,
        new BigDecimal("0.00"),
        1,
        null,
        "Beschreibung mit einigen Wörtern zu Gegenstand, Zustand und Standort auf dem Hof",
        "interne Bemerkung zur Bewertung des Gegenstands",
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH,
        null);
  }

  /**
   * Builds a content without positions whose total is a given amount.
   *
   * @param content the content whose master data stay
   * @param start the start of the insurance
   * @param total the total
   * @return the content
   */
  private static StoredContent withTotal(MandateContent content, LocalDate start, String total) {
    BigDecimal zero = new BigDecimal("0.00");
    MandateContent.InsuredSums sums =
        new MandateContent.InsuredSums(
            zero, zero, zero, zero, zero, zero, new BigDecimal(total), zero, zero);
    MandateContent changed =
        new MandateContent(
            content.policyholder(),
            content.address(),
            content.directDebit(),
            content.bankAccount(),
            start,
            content.memberSince(),
            content.publicNote(),
            content.internalNote(),
            content.vatDeductible(),
            sums);
    return new StoredContent(changed, TotalSums.forCreation(sums));
  }
}
