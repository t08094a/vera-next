package de.vera.next.mandate.internal;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Classes of the fields of a mandate for retention (spec 004 FR-002, FR-003; data-model.md:
 * Feldklassen; research R4).
 *
 * <p>Every field path of the content ({@link MandateContent#values()}), of the change log and every
 * field of the stored document belongs to exactly one class; {@code RetentionFieldsTest} checks
 * that, so a new field cannot stay unclassified (plan T-L13). The interpretation of {@code
 * directDebit}, {@code validFrom} and the end of the contract as fields with retention duty is to
 * be confirmed with production-readiness P-12.
 */
public final class RetentionFields {

  /** The class of a field. */
  public enum Kind {
    /** Retained until 31.12. X+10, deleted from 1.1. X+11 (FR-002). */
    MANDATORY,
    /** Deleted from 1.1. X+4, also from the values of the change log (FR-003). */
    NOT_MANDATORY,
    /** Technical field of the stored document without content of the policyholder. */
    TECHNICAL
  }

  /** Field paths of the content and of the change log with retention duty. */
  private static final Set<String> MANDATORY =
      Set.of(
          "mandateNumber",
          "policyholder.company",
          "policyholder.firstName",
          "policyholder.lastName",
          "address.street",
          "address.houseNumber",
          "address.postalCode",
          "address.city",
          "directDebit",
          "bankAccount.accountHolder",
          "bankAccount.iban",
          "validFrom",
          "insuredSums.harvestValue",
          "insuredSums.deadStock",
          "insuredSums.deadStockCommercial",
          "insuredSums.deadStockSingleItems",
          "insuredSums.livestock",
          "insuredSums.householdContents",
          "insuredSums.precautionaryCover",
          "insuredSums.fireBrigadeCosts",
          "insuredSums.clearanceAndSalvageCosts",
          "totalSumNew",
          "totalSumPrevious",
          "status",
          "termination",
          "termination.kind",
          "termination.endsOn",
          "termination.receivedOn",
          // Feature 030 (FR-030): earlier terminations, receipt of a revocation, references to
          // the letters.
          "pastTerminations",
          "termination.revokedOn",
          "termination.letter",
          "termination.revocationLetter",
          // Feature 045 (FR-019): closed versions that no longer count, and why a contribution is
          // due.
          "liftedVersions",
          "versionLifted",
          "receivedOn",
          // Feature 044 (data-model.md: Änderungsprotokoll): kind, version and ID of a signed
          // document; the proof of storing and removing, without personal data.
          "signedDocument",
          // Feature 010 (FR-031): what a position is and is worth, as part of the insured sums.
          "positions.*.kind",
          "positions.*.insuredSum",
          "positions.*.title",
          "positions.*.amount",
          "positions.*.quantity",
          "positions.*.vehicle.registrationPlate",
          "positions.*.vehicle.manufacturer",
          "positions.*.vehicle.model",
          "positions.*.vehicle.vehicleType",
          "positions.*.vehicle.firstRegistration",
          "positions.*.vehicle.vin",
          // Feature 011 (FR-032): machine details and measure, like the vehicle details.
          "positions.*.machine.manufacturer",
          "positions.*.machine.model",
          "positions.*.machine.serialNumber",
          "positions.*.machine.yearOfManufacture",
          "positions.*.machine.variant",
          "positions.*.machine.machineType",
          "positions.*.measure.value",
          "positions.*.measure.unit",
          // Feature 014 (FR-009): inputs of a harvest value, like amount and title.
          "positions.*.harvest.cropType",
          "positions.*.harvest.area",
          "positions.*.harvest.yieldPerHectare",
          "positions.*.harvest.yieldUnit",
          "positions.*.harvest.quantity",
          "positions.*.harvest.price",
          // Feature 015 (research R7): groups and the assignment, like the title.
          "positions.*.groupId",
          "groups.*.insuredSum",
          "groups.*.kind",
          "groups.*.name",
          // Feature 016 (research R10): buildings and the structure of the household contents.
          "groups.*.buildingId",
          "groups.*.position",
          "buildings.*.name",
          "buildings.*.position",
          // Feature 018 (FR-009): whether the sums are netto or brutto, like the sums themselves.
          "vatDeductible",
          // Feature 019 (FR-016): single items above the value limit and the commercial farm
          // decide the depreciation of sum 2c, like the sums themselves.
          "commercialOperation",
          "positions.*.singleItem.mostlyUsedOutside",
          "positions.*.singleItem.contractingCommunity",
          "positions.*.singleItem.firstDepreciationOn",
          "positions.*.singleItem.acquiredOn",
          "positions.*.singleItem.price",
          "positions.*.singleItem.model",
          "positions.*.singleItem.yearOfManufacture",
          "positions.*.singleItem.registrationPlate",
          "positions.*.singleItem.serialNumber",
          // Feature 042 (FR-020): who was insured when and who paid, like name and bank account.
          "policyholderChange.reason",
          "policyholderChange.effectiveOn",
          "policyholderChange.knownOn",
          "policyholderChange.previousDirectDebit");

  /** Field paths of the content, of the document and of the change log without retention duty. */
  private static final Set<String> NOT_MANDATORY =
      Set.of(
          "policyholder.contact.phone",
          "policyholder.contact.mobile",
          "policyholder.contact.email",
          "memberSince",
          "publicNote",
          "internalNote",
          "documentsHandedOverOn",
          // Feature 039 (FR-013): the reason of a correction, in the change log only.
          "documentsHandoverReason",
          // Feature 040 (FR-015): day of the last review without a change; the note is in the
          // change log only.
          "sumsReviewedOn",
          "sumsReviewNote",
          // Feature 042 (FR-020): the handover to a new policyholder, like the first one.
          "policyholderChange.documentsHandedOverOn",
          // Feature 010 (FR-031): descriptions, remarks, order and photo of the positions.
          "positions.*.description",
          "positions.*.internalNote",
          "positions.*.publicNote",
          "positions.*.sortOrder",
          "positions.*.photo",
          // Feature 037 (data-model.md): the template a position was made from.
          "positions.*.templateId",
          // Feature 015 (research R7): order of the groups, like the order of the positions.
          "groups.*.sortOrder");

  /** Technical fields of the stored document. */
  private static final Set<String> TECHNICAL =
      Set.of(
          "id",
          "ownerId",
          // Feature 049: why and by whom the mandate was offered; a constant and an account ID.
          "transferReason",
          "transferredBy",
          "dataKey",
          "version",
          "creationRequestId",
          "createdAt",
          "updatedAt",
          "content",
          "deletedAt",
          "retention",
          "erased",
          // Feature 044 (research R2): number of changes of the signed documents.
          MandateRepository.DOCUMENTS_REVISION,
          // Feature 020: the version in progress, and the version steps in the change log
          // (number, valid-from date, reset element); no personal data.
          "openVersion",
          // Feature 046: when the office asked last, only against concurrent changes.
          "queryAskedAt",
          "versionNumber",
          "versionValidFrom",
          "versionResetItem");

  private static final Map<String, Kind> BY_FIELD =
      Stream.of(
              MANDATORY.stream().map(field -> Map.entry(field, Kind.MANDATORY)),
              NOT_MANDATORY.stream().map(field -> Map.entry(field, Kind.NOT_MANDATORY)),
              TECHNICAL.stream().map(field -> Map.entry(field, Kind.TECHNICAL)))
          .flatMap(entries -> entries)
          .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

  /** Not instantiable. */
  private RetentionFields() {}

  /**
   * Returns the class of a field path.
   *
   * @param field the field path, for example {@code policyholder.contact.email}
   * @return the class, or empty for an unknown field
   */
  public static Optional<Kind> of(String field) {
    return Optional.ofNullable(BY_FIELD.get(generic(field)));
  }

  /**
   * Whether a field path of content or change log has no retention duty.
   *
   * @param field the field path, also of a position with its ID
   * @return true if deleted from 1.1. X+4
   */
  public static boolean isNotMandatory(String field) {
    return NOT_MANDATORY.contains(generic(field));
  }

  /**
   * Replaces the ID of a position, group or building by {@code *}: {@code positions.<id>.title}
   * becomes {@code positions.*.title}, {@code groups.<id>.name} becomes {@code groups.*.name},
   * {@code buildings.<id>.name} becomes {@code buildings.*.name}.
   *
   * @param field the field path
   * @return the generic field path
   */
  private static String generic(String field) {
    for (String list : List.of("positions.", "groups.", "buildings.")) {
      if (field.startsWith(list)) {
        int end = field.indexOf('.', list.length());
        return end < 0 ? field : list + "*" + field.substring(end);
      }
    }
    return field;
  }

  /**
   * Returns the field paths without retention duty, as used in content and change log.
   *
   * @return the field paths deleted from 1.1. X+4
   */
  public static Set<String> notMandatory() {
    return NOT_MANDATORY;
  }
}
