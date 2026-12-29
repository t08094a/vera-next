package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateContent.Address;
import de.vera.next.mandate.internal.MandateContent.BankAccount;
import de.vera.next.mandate.internal.MandateContent.Contact;
import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.MandateContent.Policyholder;
import de.vera.next.mandate.internal.MandateDocument;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.RetentionFields;
import de.vera.next.mandate.internal.RetentionFields.Kind;
import de.vera.next.mandate.internal.SingleItemDetails;
import de.vera.next.mandate.internal.VehicleDetails;
import de.vera.next.mandate.internal.VehicleType;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every field of a mandate belongs to exactly one class (tasks.md T010, spec 004 FR-002, FR-003,
 * data-model.md: Feldklassen, plan T-L13).
 */
class RetentionFieldsTest {

  /** Field paths that only the change log knows (totals, status, termination, objection). */
  private static final List<String> CHANGE_LOG_ONLY =
      List.of(
          "documentsHandedOverOn",
          "documentsHandoverReason",
          "sumsReviewedOn",
          "sumsReviewNote",
          "policyholderChange.reason",
          "policyholderChange.effectiveOn",
          "policyholderChange.knownOn",
          "policyholderChange.documentsHandedOverOn",
          "policyholderChange.previousDirectDebit",
          "totalSumNew",
          "totalSumPrevious",
          "status",
          "termination.kind",
          "termination.revokedOn",
          "termination.letter",
          "termination.revocationLetter",
          "signedDocument",
          "termination.endsOn",
          "termination.receivedOn",
          "versionLifted",
          "receivedOn",
          "ownerId",
          "transferReason",
          "transferredBy");

  /** Jedes Feld des Inhalts gehört genau einer Klasse an. */
  @Test
  @DisplayName("jedes Feld des Inhalts gehört genau einer Klasse an")
  void everyContentFieldIsClassified() {
    assertThat(completeContent().values().keySet())
        .allSatisfy(field -> assertThat(RetentionFields.of(field)).as(field).isPresent());
    assertThat(CHANGE_LOG_ONLY)
        .allSatisfy(field -> assertThat(RetentionFields.of(field)).as(field).isPresent());
  }

  /** Jedes Feld des gespeicherten Dokuments gehört genau einer Klasse an. */
  @Test
  @DisplayName("jedes Feld des gespeicherten Dokuments gehört genau einer Klasse an")
  void everyDocumentFieldIsClassified() {
    assertThat(
            Arrays.stream(MandateDocument.class.getRecordComponents())
                .map(RecordComponent::getName))
        .allSatisfy(field -> assertThat(RetentionFields.of(field)).as(field).isPresent());
  }

  /**
   * Nicht pflichtig sind genau Kontaktdaten, Bemerkungen, Mitglied seit, Aushändigung (004 FR-003,
   * ohne „optierend“ seit 018 FR-009).
   */
  @Test
  @DisplayName("nicht pflichtig sind genau Kontaktdaten, Bemerkungen, Mitglied seit, Aushändigung")
  void notMandatoryAsInTheSpec() {
    assertThat(RetentionFields.notMandatory())
        .containsExactlyInAnyOrder(
            "policyholder.contact.phone",
            "policyholder.contact.mobile",
            "policyholder.contact.email",
            "publicNote",
            "internalNote",
            "memberSince",
            "documentsHandedOverOn",
            // Feature 039: the reason of a correction goes with the date.
            "documentsHandoverReason",
            // Feature 040: day and note of a review without a change.
            "sumsReviewedOn",
            "sumsReviewNote",
            // Feature 042: the handover of a change of policyholder like the first one.
            "policyholderChange.documentsHandedOverOn",
            "positions.*.description",
            "positions.*.internalNote",
            "positions.*.publicNote",
            "positions.*.sortOrder",
            "positions.*.photo",
            "positions.*.templateId",
            "groups.*.sortOrder");
  }

  /** Die Aufhebung einer Version belegt, warum ein Beitrag fällig ist (045 FR-019). */
  @Test
  @DisplayName("045: aufgehobene Versionen sind pflichtig, auch im Protokoll")
  void liftedVersions() {
    assertThat(RetentionFields.of("liftedVersions")).contains(Kind.MANDATORY);
    assertThat(RetentionFields.of("versionLifted")).contains(Kind.MANDATORY);
  }

  /** Felder von Positionen: Wert und Fahrzeug pflichtig, Texte und Foto nicht (010 FR-031). */
  @Test
  @DisplayName("Positionen: Wert und Fahrzeug pflichtig, Beschreibung, Bemerkungen, Foto nicht")
  void positionFields() {
    assertThat(RetentionFields.of("positions.AAAAAAAAAAAAAAAAAAAAAA.amount"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.of("positions.AAAAAAAAAAAAAAAAAAAAAA.vehicle.vin"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.isNotMandatory("positions.AAAAAAAAAAAAAAAAAAAAAA.publicNote"))
        .isTrue();
    assertThat(RetentionFields.isNotMandatory("positions.AAAAAAAAAAAAAAAAAAAAAA.title")).isFalse();
    assertThat(RetentionFields.isNotMandatory("publicNote")).isTrue();
    assertThat(RetentionFields.of("groups.AAAAAAAAAAAAAAAAAAAAAA.name")).contains(Kind.MANDATORY);
    assertThat(RetentionFields.isNotMandatory("groups.AAAAAAAAAAAAAAAAAAAAAA.sortOrder")).isTrue();
    assertThat(RetentionFields.of("positions.AAAAAAAAAAAAAAAAAAAAAA.groupId"))
        .contains(Kind.MANDATORY);
  }

  /** Gebäude und die Gliederung des Hausrats sind pflichtig wie die Gruppen (016 research R10). */
  @Test
  @DisplayName("Gebäude, Gebäude eines Raums und Plätze in der Reihenfolge sind pflichtig")
  void buildingFields() {
    assertThat(RetentionFields.of("buildings.AAAAAAAAAAAAAAAAAAAAAA.name"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.of("buildings.AAAAAAAAAAAAAAAAAAAAAA.position"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.of("groups.AAAAAAAAAAAAAAAAAAAAAA.buildingId"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.of("groups.AAAAAAAAAAAAAAAAAAAAAA.position"))
        .contains(Kind.MANDATORY);
    assertThat(RetentionFields.isNotMandatory("buildings.AAAAAAAAAAAAAAAAAAAAAA.name")).isFalse();
  }

  /** Name, Anschrift, Summen, Nummer, Bankverbindung und Auslegung nach R4 sind pflichtig. */
  @Test
  @DisplayName(
      "Name, Anschrift, Summen, Nummer, Bankverbindung und Auslegung nach R4 sind pflichtig")
  void mandatoryAsInTheSpec() {
    assertThat(
            List.of(
                "policyholder.company",
                "policyholder.firstName",
                "policyholder.lastName",
                "address.city",
                "insuredSums.livestock",
                "mandateNumber",
                "bankAccount.iban",
                "directDebit",
                "validFrom",
                "termination.endsOn"))
        .allSatisfy(field -> assertThat(RetentionFields.of(field)).contains(Kind.MANDATORY));
  }

  /** „Optierend“ ist pflichtig wie die Summen, deren Wertansatz es bestimmt (018 FR-009). */
  @Test
  @DisplayName("optierend ist pflichtig wie die Summen (018)")
  void vatDeductibleIsMandatory() {
    assertThat(RetentionFields.of("vatDeductible")).contains(Kind.MANDATORY);
    assertThat(RetentionFields.isNotMandatory("vatDeductible")).isFalse();
  }

  /** Unbekannte Felder haben keine Klasse. */
  @Test
  @DisplayName("unbekannte Felder haben keine Klasse")
  void unknownField() {
    assertThat(RetentionFields.of("policyholder.birthday")).isEmpty();
  }

  /**
   * Content with every optional value present.
   *
   * @return the content
   */
  private static MandateContent completeContent() {
    BigDecimal one = new BigDecimal("1.00");
    return new MandateContent(
        new Policyholder(null, null, "Name", new Contact("0711", "0170", "a@example.org")),
        new Address("Weg", "1", "70000", "Ort"),
        true,
        new BankAccount("Inhaber", "DE89370400440532013000"),
        LocalDate.of(2020, 1, 1),
        LocalDate.of(2000, 1, 1),
        "öffentlich",
        "intern",
        Boolean.TRUE,
        new InsuredSums(one, one, one, one, one, one, one, one, one),
        List.of(
            new Position(
                    "AAAAAAAAAAAAAAAAAAAAAA",
                    PositionKind.VEHICLE,
                    "deadStock",
                    "Traktor",
                    one,
                    1,
                    1,
                    "Beschreibung",
                    "intern",
                    "extern",
                    "BBBBBBBBBBBBBBBBBBBBBB",
                    new VehicleDetails(
                        "A-B 1",
                        "Fendt",
                        "Vario",
                        VehicleType.TRACTOR,
                        LocalDate.of(2019, 1, 1),
                        "WDB1234561A123456"),
                    null,
                    null,
                    null,
                    Instant.EPOCH)
                .withTemplate("DDDDDDDDDDDDDDDDDDDDDD"),
            // Feature 019: a single item above the value limit with every detail.
            new Position(
                "CCCCCCCCCCCCCCCCCCCCCC",
                PositionKind.GENERAL,
                "deadStockSingleItems",
                "Mähdrescher",
                new BigDecimal("140000"),
                1,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Instant.EPOCH,
                null,
                new SingleItemDetails(
                    true,
                    true,
                    LocalDate.of(2022, 1, 1),
                    LocalDate.of(2020, 5, 4),
                    new BigDecimal("119000"),
                    "Bauart",
                    2019,
                    "AB-C 12",
                    "WDB 123"))),
        List.of(),
        null,
        Boolean.TRUE);
  }

  /** Einzelstück-Angaben und „gewerblich“ sind pflichtig wie die Summen (019 FR-016). */
  @Test
  @DisplayName("Einzelstück-Angaben und gewerblich sind pflichtig (019)")
  void singleItemFields() {
    assertThat(completeContent().values().keySet())
        .filteredOn(field -> field.contains("singleItem.") || field.equals("commercialOperation"))
        .hasSize(10)
        .allSatisfy(
            field -> assertThat(RetentionFields.of(field)).as(field).contains(Kind.MANDATORY));
  }
}
