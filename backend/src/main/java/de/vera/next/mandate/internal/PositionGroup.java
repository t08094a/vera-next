package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A group of positions under one insured sum, such as a room or a stable (spec 015 FR-001, FR-002;
 * data-model.md: PositionGroup), part of the encrypted content. Under the household contents every
 * group belongs to a building (spec 016 FR-005); the standard groups of a building have a fixed
 * name and an ID derived from building and kind (research R3). {@link #toString()} names no values.
 *
 * @param id the ID, 22 characters Base64url
 * @param insuredSum the field name of the insured sum the group belongs to
 * @param kind the kind, allowed for the sum
 * @param name the name, unique under the sum, under the household contents per building, without
 *     regard to case
 * @param sortOrder the sort order, optional; always empty under the household contents after the
 *     normalization of {@link MandateContent}
 * @param createdAt time of creation, for the order on equal sort keys
 * @param buildingId the building of a group under the household contents (016); empty under other
 *     sums and in content stored before 016
 */
public record PositionGroup(
    String id,
    String insuredSum,
    GroupKind kind,
    String name,
    @Nullable Integer sortOrder,
    Instant createdAt,
    @Nullable String buildingId) {

  /** Most groups of a mandate without the standard groups (015 FR-010, 016 FR-013). */
  public static final int MAX_GROUPS = 50;

  /** Bytes of a derived ID, as many as of a random ID: 128 bits. */
  private static final int ID_BYTES = 16;

  /**
   * Checks that the kind fits the sum and that only groups under the household contents have a
   * building.
   *
   * @throws IllegalArgumentException if not
   */
  public PositionGroup {
    if (!kind.allowedFor(insuredSum)) {
      throw new IllegalArgumentException("Group kind not allowed for the sum");
    }
    if (buildingId != null && !InsuredSums.HOUSEHOLD_CONTENTS.equals(insuredSum)) {
      throw new IllegalArgumentException("Only household groups belong to a building");
    }
  }

  /**
   * A group without building, as under every sum but the household contents and as stored by 015.
   *
   * @param id the ID
   * @param insuredSum the field name of the sum
   * @param kind the kind
   * @param name the name
   * @param sortOrder the sort order, optional
   * @param createdAt time of creation
   */
  public PositionGroup(
      String id,
      String insuredSum,
      GroupKind kind,
      String name,
      @Nullable Integer sortOrder,
      Instant createdAt) {
    this(id, insuredSum, kind, name, sortOrder, createdAt, null);
  }

  /**
   * The standard group of a kind for a building (016 FR-001, FR-002): fixed name, no sort order,
   * the derived ID of {@link #standardGroupId}.
   *
   * @param buildingId the building
   * @param kind a standard kind
   * @return the group
   * @throws IllegalArgumentException if the kind is not a standard kind
   */
  public static PositionGroup standard(String buildingId, GroupKind kind) {
    if (!kind.isStandard()) {
      throw new IllegalArgumentException("Not a standard kind");
    }
    return new PositionGroup(
        standardGroupId(buildingId, kind),
        InsuredSums.HOUSEHOLD_CONTENTS,
        kind,
        kind.standardName(),
        null,
        Instant.EPOCH,
        buildingId);
  }

  /**
   * The ID of a standard group, derived from building and kind (research R3): the first 16 bytes of
   * SHA-256 over both, as Base64url. A standard group added on reading therefore has the same ID on
   * every read. The derivation is no secret; IDs are resolved only inside the own mandate.
   *
   * @param buildingId the building
   * @param kind the kind
   * @return 22 characters Base64url
   */
  public static String standardGroupId(String buildingId, GroupKind kind) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest((buildingId + "/" + kind.name()).getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(hash, ID_BYTES));
    } catch (NoSuchAlgorithmException e) {
      // Every Java platform has SHA-256 (MessageDigest specification).
      throw new IllegalStateException("SHA-256 missing", e);
    }
  }

  /**
   * Whether the group is a room under the household contents, that is not a standard group.
   *
   * @return true for a room
   */
  public boolean isRoom() {
    return InsuredSums.HOUSEHOLD_CONTENTS.equals(insuredSum) && !kind.isStandard();
  }

  /**
   * The same group with another building and without sort order, for the normalization.
   *
   * @param newBuildingId the building
   * @return the group
   */
  public PositionGroup inBuilding(String newBuildingId) {
    return new PositionGroup(id, insuredSum, kind, name, null, createdAt, newBuildingId);
  }

  /**
   * Adds the values for the change log.
   *
   * @param values the target
   */
  void putValues(Map<String, String> values) {
    String prefix = "groups." + id + ".";
    values.put(prefix + "insuredSum", insuredSum);
    values.put(prefix + "kind", kind.name());
    values.put(prefix + "name", name);
    if (sortOrder != null) {
      values.put(prefix + "sortOrder", sortOrder.toString());
    }
    if (buildingId != null) {
      values.put(prefix + "buildingId", buildingId);
    }
  }

  /**
   * Hides all values.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "PositionGroup[id=" + id + "]";
  }
}
