package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Checked content of a mandate (data-model.md: MandateContent), stored encrypted.
 *
 * <p>All texts are trimmed and non-empty; optional values are {@code null} when missing. The bank
 * account is present exactly when {@code directDebit} is true (FR-070). {@link #toString()} names
 * no values, because the content holds personal and bank data (research R11).
 *
 * @param policyholder the insured person
 * @param address the address of the policyholder
 * @param directDebit whether a direct debit mandate exists
 * @param bankAccount the bank account, exactly when {@code directDebit}
 * @param validFrom start of the insurance
 * @param memberSince membership date, optional
 * @param publicNote public remark, optional
 * @param internalNote internal remark, optional
 * @param vatDeductible whether VAT is deductible; {@code null} means no statement
 * @param insuredSums the nine insured sums; the sums 1 to 4 ({@link InsuredSums#POSITION_SUMS}) are
 *     the totals of their positions, 0.00 without positions (017 FR-001)
 * @param positions the insurance positions (spec 010), empty if none; missing in content stored
 *     before 010
 * @param groups the position groups (spec 015), empty if none; missing in content stored before
 *     015. After construction those under the household contents are ordered per building (spec
 *     016)
 * @param buildings the buildings under the household contents in their order (spec 016), at least
 *     one after construction; missing in content stored before 016
 * @param commercialOperation whether the insured farm is commercial (019 FR-003); {@code null} and
 *     {@code false} mean no
 * @param policyholderChanges the changes of the policyholder (042), oldest first; missing in
 *     content stored before 042
 */
public record MandateContent(
    Policyholder policyholder,
    Address address,
    boolean directDebit,
    @Nullable BankAccount bankAccount,
    LocalDate validFrom,
    @Nullable LocalDate memberSince,
    @Nullable String publicNote,
    @Nullable String internalNote,
    @Nullable Boolean vatDeductible,
    InsuredSums insuredSums,
    @Nullable List<Position> positions,
    @Nullable List<PositionGroup> groups,
    @Nullable List<Building> buildings,
    @Nullable Boolean commercialOperation,
    @Nullable List<PolicyholderChange> policyholderChanges) {

  /**
   * Checks the bank account rule, keeps the lists unmodifiable and normalizes the household
   * structure (spec 016, {@link HouseholdStructure}): every content has at least one building,
   * every building its two standard groups, every position under the household contents a group.
   *
   * @throws IllegalArgumentException if bank account and direct debit do not match, or a group
   *     refers to a building that does not exist
   */
  public MandateContent {
    // „Nein“ and no statement are the same, so that saving unchanged records no change (019).
    commercialOperation = Boolean.TRUE.equals(commercialOperation) ? Boolean.TRUE : null;
    if (directDebit != (bankAccount != null)) {
      throw new IllegalArgumentException("Bank account exactly with direct debit (FR-070)");
    }
    HouseholdStructure structure =
        HouseholdStructure.of(
            buildings,
            groups == null ? List.of() : groups,
            positions == null ? List.of() : positions);
    positions = structure.positions();
    groups = structure.groups();
    buildings = structure.buildings();
    policyholderChanges =
        policyholderChanges == null ? List.of() : List.copyOf(policyholderChanges);
  }

  /**
   * Content without change of the policyholder, as entered or stored before 042.
   *
   * @param policyholder the insured person
   * @param address the address of the policyholder
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly when {@code directDebit}
   * @param validFrom start of the insurance
   * @param memberSince membership date, optional
   * @param publicNote public remark, optional
   * @param internalNote internal remark, optional
   * @param vatDeductible whether VAT is deductible; {@code null} means no statement
   * @param insuredSums the nine insured sums
   * @param positions the positions
   * @param groups the groups
   * @param buildings the buildings
   * @param commercialOperation whether the insured farm is commercial
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate
  public MandateContent(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount,
      LocalDate validFrom,
      @Nullable LocalDate memberSince,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      InsuredSums insuredSums,
      @Nullable List<Position> positions,
      @Nullable List<PositionGroup> groups,
      @Nullable List<Building> buildings,
      @Nullable Boolean commercialOperation) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        groups,
        buildings,
        commercialOperation,
        List.of());
  }

  /**
   * Content as stored before 019, without the statement whether the farm is commercial.
   *
   * @param policyholder the insured person
   * @param address the address of the policyholder
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly when {@code directDebit}
   * @param validFrom start of the insurance
   * @param memberSince membership date, optional
   * @param publicNote public remark, optional
   * @param internalNote internal remark, optional
   * @param vatDeductible whether VAT is deductible; {@code null} means no statement
   * @param insuredSums the nine insured sums
   * @param positions the positions
   * @param groups the groups
   * @param buildings the buildings
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate
  public MandateContent(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount,
      LocalDate validFrom,
      @Nullable LocalDate memberSince,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      InsuredSums insuredSums,
      @Nullable List<Position> positions,
      @Nullable List<PositionGroup> groups,
      @Nullable List<Building> buildings) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        groups,
        buildings,
        null);
  }

  /**
   * Whether the insured farm is commercial (019 FR-003).
   *
   * @return {@code true} only if stated so
   */
  public boolean isCommercial() {
    return Boolean.TRUE.equals(commercialOperation);
  }

  /**
   * Content as stored before 016, without buildings; the normalization adds the first building.
   *
   * @param policyholder the insured person
   * @param address the address of the policyholder
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly when {@code directDebit}
   * @param validFrom start of the insurance
   * @param memberSince membership date, optional
   * @param publicNote public remark, optional
   * @param internalNote internal remark, optional
   * @param vatDeductible whether VAT is deductible; {@code null} means no statement
   * @param insuredSums the nine insured sums
   * @param positions the positions
   * @param groups the groups
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate
  public MandateContent(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount,
      LocalDate validFrom,
      @Nullable LocalDate memberSince,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      InsuredSums insuredSums,
      @Nullable List<Position> positions,
      @Nullable List<PositionGroup> groups) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        groups,
        null);
  }

  /**
   * Content with positions but without groups.
   *
   * @param policyholder the insured person
   * @param address the address of the policyholder
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly when {@code directDebit}
   * @param validFrom start of the insurance
   * @param memberSince membership date, optional
   * @param publicNote public remark, optional
   * @param internalNote internal remark, optional
   * @param vatDeductible whether VAT is deductible; {@code null} means no statement
   * @param insuredSums the nine insured sums
   * @param positions the positions
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate
  public MandateContent(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount,
      LocalDate validFrom,
      @Nullable LocalDate memberSince,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      InsuredSums insuredSums,
      @Nullable List<Position> positions) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        List.of());
  }

  /**
   * Content without positions, as entered in the mandate form.
   *
   * @param policyholder the insured person
   * @param address the address of the policyholder
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account, exactly when {@code directDebit}
   * @param validFrom start of the insurance
   * @param memberSince membership date, optional
   * @param publicNote public remark, optional
   * @param internalNote internal remark, optional
   * @param vatDeductible whether VAT is deductible; {@code null} means no statement
   * @param insuredSums the nine insured sums
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate form
  public MandateContent(
      Policyholder policyholder,
      Address address,
      boolean directDebit,
      @Nullable BankAccount bankAccount,
      LocalDate validFrom,
      @Nullable LocalDate memberSince,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      InsuredSums insuredSums) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        List.of(),
        List.of());
  }

  /**
   * The positions; never null after construction.
   *
   * @return the positions, possibly empty
   */
  @Override
  public List<Position> positions() {
    return positions == null ? List.of() : positions;
  }

  /**
   * The groups; never null after construction.
   *
   * @return the groups, possibly empty
   */
  @Override
  public List<PositionGroup> groups() {
    return groups == null ? List.of() : groups;
  }

  /**
   * The buildings in their order; never empty after construction (016 FR-001, FR-006a).
   *
   * @return the buildings, the first one first
   */
  @Override
  public List<Building> buildings() {
    return buildings == null ? List.of() : buildings;
  }

  /**
   * Returns the content with other buildings, groups and positions in one step (016, for buildings
   * and the order of the household contents); the sums follow from the positions.
   *
   * @param newBuildings the buildings in their order
   * @param newGroups the groups
   * @param newPositions the positions
   * @return the changed content
   * @throws IllegalArgumentException if a position refers to a group of another sum or none, or a
   *     group to a building that does not exist
   */
  public MandateContent withBuildings(
      List<Building> newBuildings, List<PositionGroup> newGroups, List<Position> newPositions) {
    for (Position position : newPositions) {
      String groupId = position.groupId();
      if (groupId != null
          && newGroups.stream()
              .noneMatch(
                  g -> g.id().equals(groupId) && g.insuredSum().equals(position.insuredSum()))) {
        throw new IllegalArgumentException("Position refers to a group of another sum or none");
      }
    }
    return new MandateContent(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        PositionSums.apply(insuredSums, newPositions),
        newPositions,
        newGroups,
        newBuildings,
        commercialOperation,
        policyholderChanges);
  }

  /**
   * Returns the content with a new order of the household contents (016 FR-006a, FR-006b; research
   * R13): the buildings in the new order, each with its rooms in the new order. A room listed under
   * another building than before moves there with its positions. Standard groups, groups of other
   * sums and positions stay.
   *
   * @param order the new order; names exactly the buildings and the rooms of this content, checked
   *     by {@link MandateHouseholdOrder}
   * @return the changed content
   * @throws IllegalArgumentException if the order names a building or room that does not exist
   */
  public MandateContent withHouseholdOrder(HouseholdOrder order) {
    Map<String, Building> buildingsById = new LinkedHashMap<>();
    buildings().forEach(building -> buildingsById.put(building.id(), building));
    Map<String, PositionGroup> roomsById = new LinkedHashMap<>();
    groups().stream().filter(PositionGroup::isRoom).forEach(room -> roomsById.put(room.id(), room));
    List<Building> newBuildings = new ArrayList<>();
    List<PositionGroup> newGroups = new ArrayList<>();
    groups().stream().filter(group -> !group.isRoom()).forEach(newGroups::add);
    for (HouseholdOrder.BuildingRooms entry : order.buildings()) {
      Building building = buildingsById.get(entry.buildingId());
      if (building == null) {
        throw new IllegalArgumentException("Order names a building that does not exist");
      }
      newBuildings.add(building);
      for (String roomId : entry.roomIds()) {
        PositionGroup room = roomsById.get(roomId);
        if (room == null) {
          throw new IllegalArgumentException("Order names a room that does not exist");
        }
        newGroups.add(room.inBuilding(building.id()));
      }
    }
    return withBuildings(newBuildings, newGroups, positions());
  }

  /**
   * Returns the content with other groups and positions (015); the sums follow from the positions.
   *
   * @param newGroups the groups
   * @param newPositions the positions
   * @return the changed content
   * @throws IllegalArgumentException if a position refers to a group of another sum or none
   */
  public MandateContent withGroups(List<PositionGroup> newGroups, List<Position> newPositions) {
    return withBuildings(buildings(), newGroups, newPositions);
  }

  /**
   * Field paths of the insurance certificate besides positions, groups, rooms and buildings (020
   * FR-003): only changeable in an open version.
   */
  public static final List<String> CERTIFICATE_FIELDS =
      List.of(
          "policyholder.company",
          "policyholder.firstName",
          "policyholder.lastName",
          "publicNote",
          "vatDeductible",
          "commercialOperation",
          "insuredSums.precautionaryCover",
          "insuredSums.fireBrigadeCosts",
          "insuredSums.clearanceAndSalvageCosts");

  /**
   * The changes of the policyholder; never null after construction.
   *
   * @return the changes, oldest first, possibly empty
   */
  @Override
  public List<PolicyholderChange> policyholderChanges() {
    return policyholderChanges == null ? List.of() : policyholderChanges;
  }

  /**
   * Everything that belongs to the policyholder and changes with them (042 FR-006).
   *
   * @return name, contact, address and bank account
   */
  public PolicyholderChange.Holder holder() {
    return new PolicyholderChange.Holder(policyholder, address, directDebit, bankAccount);
  }

  /**
   * Returns this content with another policyholder and list of changes (042); everything else
   * stays.
   *
   * @param holder the data of the policyholder
   * @param changes the changes, oldest first
   * @return the changed content
   */
  public MandateContent withHolder(
      PolicyholderChange.Holder holder, List<PolicyholderChange> changes) {
    return new MandateContent(
        holder.policyholder(),
        holder.address(),
        holder.directDebit(),
        holder.bankAccount(),
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        groups,
        buildings,
        commercialOperation,
        changes);
  }

  /**
   * Returns this content with the policyholder of a version (042 FR-006; research R2): a later
   * change is left out, and the data of the previous policyholder it kept count again. Called
   * before the certificate of an earlier version is taken, so that data of two persons never mix.
   *
   * @param versionNumber the version
   * @return this content without the changes of later versions
   */
  public MandateContent asOfVersion(int versionNumber) {
    List<PolicyholderChange> kept =
        policyholderChanges().stream()
            .filter(change -> change.versionNumber() <= versionNumber)
            .toList();
    return kept.size() == policyholderChanges().size()
        ? this
        : withHolder(policyholderChanges().get(kept.size()).previous(), kept);
  }

  /**
   * The last change of the policyholder.
   *
   * @return the change, or null without any
   */
  public @Nullable PolicyholderChange lastPolicyholderChange() {
    List<PolicyholderChange> changes = policyholderChanges();
    return changes.isEmpty() ? null : changes.getLast();
  }

  /**
   * Whether a version of the insurance certificate names a new policyholder (042 FR-007).
   *
   * @param versionNumber the version
   * @return true if a change belongs to it
   */
  public boolean policyholderChangedIn(int versionNumber) {
    return policyholderChanges().stream()
        .anyMatch(change -> change.versionNumber() == versionNumber);
  }

  /**
   * Returns this content with the handover of a version whose policyholder changed (042 FR-008,
   * FR-010).
   *
   * @param versionNumber the version
   * @param handover the handover
   * @return the changed content
   */
  public MandateContent withPolicyholderHandover(int versionNumber, LocalDate handover) {
    return withHolder(
        holder(),
        policyholderChanges().stream()
            .map(change ->
                change.versionNumber() == versionNumber ? change.withHandover(handover) : change)
            .toList());
  }

  /**
   * Returns this content with the insurance certificate of another one (020 FR-003, FR-004): the
   * master data of this content stay, positions, groups, rooms, buildings, the sums, name of the
   * policyholder, public note, „optierend“ and „gewerblich“ come from the other. Used to discard a
   * version and to compose the effective state (FR-017, FR-018). Address and bank account of this
   * content must belong to the policyholder of the other; {@link #asOfVersion} sees to that.
   *
   * @param certificate the content whose certificate is taken
   * @return the combined content
   */
  public MandateContent withCertificateOf(MandateContent certificate) {
    return new MandateContent(
        certificate.policyholder().withContact(policyholder.contact()),
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        certificate.publicNote(),
        internalNote,
        certificate.vatDeductible(),
        certificate.insuredSums(),
        certificate.positions(),
        certificate.groups(),
        certificate.buildings(),
        certificate.commercialOperation(),
        policyholderChanges);
  }

  /**
   * Returns this content after a previous policyholder revoked their direct debit authorisation
   * (042 FR-014).
   *
   * @param versionNumber the version of the change that replaced this policyholder
   * @return the content without their bank account; equal to this one if there was none
   */
  public MandateContent withoutDirectDebitBefore(int versionNumber) {
    return withHolder(
        holder(),
        policyholderChanges().stream()
            .map(change ->
                change.versionNumber() == versionNumber
                    ? change.withPrevious(change.previous().withoutDirectDebit())
                    : change)
            .toList());
  }

  /**
   * Returns this content after the revocation of the direct debit authorisation (027 FR-024): the
   * bank account goes with it, everything else stays.
   *
   * @return the changed content
   */
  public MandateContent withoutDirectDebit() {
    return new MandateContent(
        policyholder,
        address,
        false,
        null,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        positions,
        groups,
        buildings,
        commercialOperation,
        policyholderChanges);
  }

  /**
   * Returns the content with other positions and the sums that follow from them (010 FR-005).
   *
   * @param newPositions the positions
   * @return the changed content
   */
  public MandateContent withPositions(List<Position> newPositions) {
    return new MandateContent(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        PositionSums.apply(insuredSums, newPositions),
        newPositions,
        groups,
        buildings,
        commercialOperation,
        policyholderChanges);
  }

  /**
   * Returns the content without positions and with all nine insured sums at 0.00 (045 FR-003);
   * groups, rooms, buildings, remarks and master data stay.
   *
   * @return the changed content
   */
  public MandateContent withoutInsuredValues() {
    return new MandateContent(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        publicNote,
        internalNote,
        vatDeductible,
        InsuredSums.NONE,
        List.of(),
        groups,
        buildings,
        commercialOperation,
        policyholderChanges);
  }

  /**
   * Lists all values by field path of contracts/openapi.yaml for the change log; missing optional
   * values are left out.
   *
   * @return field path to value as text, in contract order
   */
  public Map<String, String> values() {
    Map<String, String> values = new LinkedHashMap<>();
    putIfPresent(values, "policyholder.company", policyholder.company());
    putIfPresent(values, "policyholder.firstName", policyholder.firstName());
    putIfPresent(values, "policyholder.lastName", policyholder.lastName());
    Contact contact = policyholder.contact();
    if (contact != null) {
      putIfPresent(values, "policyholder.contact.phone", contact.phone());
      putIfPresent(values, "policyholder.contact.mobile", contact.mobile());
      putIfPresent(values, "policyholder.contact.email", contact.email());
    }
    values.put("address.street", address.street());
    values.put("address.houseNumber", address.houseNumber());
    values.put("address.postalCode", address.postalCode());
    values.put("address.city", address.city());
    values.put("directDebit", Boolean.toString(directDebit));
    if (bankAccount != null) {
      values.put("bankAccount.accountHolder", bankAccount.accountHolder());
      values.put("bankAccount.iban", bankAccount.iban());
    }
    values.put("validFrom", validFrom.toString());
    putIfPresent(values, "memberSince", memberSince == null ? null : memberSince.toString());
    putIfPresent(values, "publicNote", publicNote);
    putIfPresent(values, "internalNote", internalNote);
    putIfPresent(values, "vatDeductible", vatDeductible == null ? null : vatDeductible.toString());
    putIfPresent(
        values,
        "commercialOperation",
        commercialOperation == null ? null : commercialOperation.toString());
    insuredSums.byField().forEach((field, sum) -> values.put("insuredSums." + field, plain(sum)));
    positions().forEach(position -> position.putValues(values));
    groups().forEach(group -> group.putValues(values));
    new HouseholdStructure(buildings(), groups(), positions()).putValues(values);
    PolicyholderChange change = lastPolicyholderChange();
    if (change != null) {
      // Only the last one: name, address and bank account before and after are in the entries of
      // these fields.
      values.put("policyholderChange.reason", change.reason().name());
      values.put("policyholderChange.effectiveOn", change.effectiveOn().toString());
      putIfPresent(
          values,
          "policyholderChange.knownOn",
          change.knownOn() == null ? null : change.knownOn().toString());
      putIfPresent(
          values,
          "policyholderChange.documentsHandedOverOn",
          change.documentsHandedOverOn() == null
              ? null
              : change.documentsHandedOverOn().toString());
      values.put(
          "policyholderChange.previousDirectDebit",
          Boolean.toString(change.previous().directDebit()));
    }
    return values;
  }

  /**
   * Writes an amount with two decimal places and without exponent.
   *
   * @param amount the amount
   * @return for example {@code 1234.50}
   */
  public static String plain(BigDecimal amount) {
    return amount.setScale(2).toPlainString();
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "MandateContent[redacted]";
  }

  /**
   * Adds a value if present.
   *
   * @param values the target
   * @param field the field path
   * @param value the value, or null
   */
  private static void putIfPresent(
      Map<String, String> values, String field, @Nullable String value) {
    if (value != null) {
      values.put(field, value);
    }
  }

  /**
   * The insured person or company (028 FR-022): a company, a person or both.
   *
   * @param company company, {@code null} for a person
   * @param firstName first name, only together with a last name
   * @param lastName last name, required without a company
   * @param contact contact data, {@code null} if none is given
   */
  public record Policyholder(
      @Nullable String company,
      @Nullable String firstName,
      @Nullable String lastName,
      @Nullable Contact contact) {

    /**
     * Rejects a policyholder without a name. Content stored before 028 has only {@code name}, which
     * Jackson skips; it must count as unreadable instead of nameless (028 research R8).
     *
     * @throws IllegalArgumentException without company and last name, or with a first name only
     */
    public Policyholder {
      if (lastName == null && (company == null || firstName != null)) {
        throw new IllegalArgumentException("policyholder without company or last name");
      }
    }

    /**
     * The name as shown everywhere (028 FR-023), for example {@code Huber GbR, Hans Huber}.
     *
     * @return the name, never empty
     */
    public String displayName() {
      return displayName(company, firstName, lastName);
    }

    /**
     * The name as shown everywhere, also for input that is not complete yet.
     *
     * @param company company
     * @param firstName first name
     * @param lastName last name
     * @return the name from the given parts, empty without any
     */
    public static String displayName(
        @Nullable String company, @Nullable String firstName, @Nullable String lastName) {
      String person = join(" ", firstName, lastName);
      return join(", ", company, person.isEmpty() ? null : person);
    }

    /**
     * Joins the texts that are present.
     *
     * @param separator the text between them
     * @param texts the texts
     * @return the joined text
     */
    private static String join(String separator, @Nullable String... texts) {
      return Arrays.stream(texts).filter(Objects::nonNull).collect(Collectors.joining(separator));
    }

    /**
     * The same policyholder with other contact data.
     *
     * @param newContact the contact data
     * @return the changed policyholder
     */
    public Policyholder withContact(@Nullable Contact newContact) {
      return new Policyholder(company, firstName, lastName, newContact);
    }

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Policyholder[redacted]";
    }
  }

  /**
   * Contact data of the policyholder; at least one value is present.
   *
   * @param phone phone number
   * @param mobile mobile number
   * @param email e-mail address
   */
  public record Contact(@Nullable String phone, @Nullable String mobile, @Nullable String email) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Contact[redacted]";
    }
  }

  /**
   * Postal address.
   *
   * @param street street
   * @param houseNumber house number
   * @param postalCode five digits
   * @param city city
   */
  public record Address(String street, String houseNumber, String postalCode, String city) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Address[redacted]";
    }
  }

  /**
   * Bank account for the direct debit.
   *
   * @param accountHolder account holder
   * @param iban IBAN in upper case without spaces, checksum verified
   */
  public record BankAccount(String accountHolder, String iban) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "BankAccount[redacted]";
    }
  }

  /**
   * The nine insured sums, each from 0 to 999999999.99 with two decimal places.
   *
   * @param harvestValue Erntewert
   * @param deadStock Totes Inventar
   * @param deadStockCommercial Totes Inventar Gewerbebetrieb
   * @param deadStockSingleItems Totes Inventar Einzelstücke
   * @param livestock Lebendes Inventar
   * @param householdContents Häusliches Inventar
   * @param precautionaryCover Vorsorgeversicherung
   * @param fireBrigadeCosts Feuerwehrkosten
   * @param clearanceAndSalvageCosts Aufräumungs- und Rettungskosten
   */
  public record InsuredSums(
      BigDecimal harvestValue,
      BigDecimal deadStock,
      BigDecimal deadStockCommercial,
      BigDecimal deadStockSingleItems,
      BigDecimal livestock,
      BigDecimal householdContents,
      BigDecimal precautionaryCover,
      BigDecimal fireBrigadeCosts,
      BigDecimal clearanceAndSalvageCosts) {

    /** Amount of a sum that insures nothing. */
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /** All nine sums at 0.00 (045 FR-003). */
    static final InsuredSums NONE =
        new InsuredSums(ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO);

    /**
     * Lists the sums by field name of contracts/openapi.yaml.
     *
     * @return field name to amount, in contract order
     */
    public Map<String, BigDecimal> byField() {
      Map<String, BigDecimal> sums = new LinkedHashMap<>();
      sums.put("harvestValue", harvestValue);
      sums.put("deadStock", deadStock);
      sums.put("deadStockCommercial", deadStockCommercial);
      sums.put("deadStockSingleItems", deadStockSingleItems);
      sums.put("livestock", livestock);
      sums.put("householdContents", householdContents);
      sums.put("precautionaryCover", precautionaryCover);
      sums.put("fireBrigadeCosts", fireBrigadeCosts);
      sums.put("clearanceAndSalvageCosts", clearanceAndSalvageCosts);
      return sums;
    }

    /** Field names of the nine sums, in contract order. */
    public static final List<String> FIELDS =
        List.of(
            "harvestValue",
            "deadStock",
            "deadStockCommercial",
            "deadStockSingleItems",
            "livestock",
            "householdContents",
            "precautionaryCover",
            "fireBrigadeCosts",
            "clearanceAndSalvageCosts");

    /**
     * Field names of the sums 1 to 4, which always follow from their positions: amount times
     * quantity, 0.00 without positions; never entered by hand (spec 017 FR-001, FR-002). Together
     * with {@link #SINGLE_VALUES} they make up {@link #FIELDS}.
     */
    public static final Set<String> POSITION_SUMS =
        Set.of(
            "harvestValue",
            "deadStock",
            "deadStockCommercial",
            "deadStockSingleItems",
            "livestock",
            "householdContents");

    /**
     * Field names of the sums that are single values: only a manually entered amount, no positions
     * (spec 012 FR-005, spec 017 FR-004).
     */
    public static final Set<String> SINGLE_VALUES =
        Set.of("precautionaryCover", "fireBrigadeCosts", "clearanceAndSalvageCosts");

    /** Field name of the sum Erntewerte, which takes only harvest value positions (014 FR-001). */
    public static final String HARVEST_VALUE = "harvestValue";

    /**
     * Field name of the sum Häusliches Inventar, the only one with buildings and standard groups
     * (016).
     */
    public static final String HOUSEHOLD_CONTENTS = "householdContents";

    /**
     * Builds the sums from a map by field name.
     *
     * @param byField amount per field name of {@link #FIELDS}
     * @return the sums
     * @throws IllegalArgumentException if a field is missing
     */
    public static InsuredSums of(Map<String, BigDecimal> byField) {
      return new InsuredSums(
          get(byField, "harvestValue"),
          get(byField, "deadStock"),
          get(byField, "deadStockCommercial"),
          get(byField, "deadStockSingleItems"),
          get(byField, "livestock"),
          get(byField, "householdContents"),
          get(byField, "precautionaryCover"),
          get(byField, "fireBrigadeCosts"),
          get(byField, "clearanceAndSalvageCosts"));
    }

    /**
     * Reads a required amount from the map.
     *
     * @param byField the map
     * @param field the field name
     * @return the amount
     */
    private static BigDecimal get(Map<String, BigDecimal> byField, String field) {
      BigDecimal amount = byField.get(field);
      if (amount == null) {
        throw new IllegalArgumentException("Missing insured sum " + field);
      }
      return amount;
    }

    /**
     * Adds the nine sums exactly (FR-018).
     *
     * @return the total with two decimal places
     */
    public BigDecimal total() {
      return byField().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
  }
}
