package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.SearchMandates.ClosedVersion;
import de.vera.next.mandate.internal.SearchMandates.SearchableMandate;
import de.vera.next.mandate.internal.VersionChanges;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * How a found position differs from the insurance valid today (026 FR-010; data-model.md:
 * Kennzeichnung). A wrong mark could lead to a wrong answer about the insurance, so every row of
 * that table has a test.
 *
 * @param kind the mark
 * @param version the version the mark names, if any
 * @param date the date the mark names, if any
 */
public record HitState(Kind kind, @Nullable Integer version, @Nullable LocalDate date) {

  /** The marks, named as in contracts/openapi.yaml: PositionHitState. */
  public enum Kind {
    /** As insured today. */
    CURRENT,
    /** Only in the open version. */
    DRAFT_ADDED,
    /** Changed in the open version. */
    DRAFT_CHANGED,
    /** Removed in the open version. */
    DRAFT_REMOVED,
    /** Applies only from a later date on. */
    VALID_FROM,
    /** Insured today, removed by a version that applies later. */
    ENDS_ON,
    /** Insured today, changed by a version that applies later. */
    CHANGES_ON,
    /** Was insured by an earlier version only. */
    NO_LONGER_INSURED,
    /** Still insured, but found in an earlier state. */
    EARLIER_VERSION
  }

  private static final HitState CURRENT = new HitState(Kind.CURRENT, null, null);

  /**
   * Compares the found state of a position with the other states of its mandate.
   *
   * @param mandate the mandate with all closed versions from the found one or the one valid today
   *     on
   * @param source the closed version the position was found in, or null for the draft
   * @param positionId the position
   * @param today the current day in Berlin
   * @return the mark
   */
  static HitState of(
      SearchableMandate mandate,
      @Nullable ClosedVersion source,
      String positionId,
      LocalDate today) {
    MandateContent draft = mandate.draft();
    if (source == null) {
      return ofDraft(mandate, Objects.requireNonNull(draft), positionId, today);
    }
    Map<String, String> found = fields(source.content(), positionId).orElseThrow();
    List<ClosedVersion> ascending = mandate.closed().reversed();
    ClosedVersion valid = validOn(ascending, today);
    if (valid != null && source.number() < valid.number()) {
      Optional<Map<String, String>> validFields = fields(valid.content(), positionId);
      if (validFields.isEmpty()) {
        return noLongerInsured(ascending, source, positionId);
      }
      if (!validFields.get().equals(found)) {
        return new HitState(Kind.EARLIER_VERSION, source.number(), null);
      }
    }
    return ofValidOrLater(ascending, valid, source, positionId, found)
        .orElseGet(() -> draft == null ? CURRENT : comparedWithDraft(draft, positionId, found));
  }

  /**
   * The mark of a position found in the draft.
   *
   * @param mandate the mandate
   * @param draft the draft
   * @param positionId the position
   * @param today the current day
   * @return the mark
   */
  private static HitState ofDraft(
      SearchableMandate mandate, MandateContent draft, String positionId, LocalDate today) {
    if (mandate.closed().isEmpty()) {
      return new HitState(Kind.DRAFT_ADDED, null, null);
    }
    ClosedVersion latest = mandate.closed().getFirst();
    Optional<Map<String, String>> closed = fields(latest.content(), positionId);
    if (closed.isEmpty()) {
      return new HitState(Kind.DRAFT_ADDED, null, null);
    }
    if (!closed.equals(fields(draft, positionId))) {
      return new HitState(Kind.DRAFT_CHANGED, null, null);
    }
    // Unchanged in the draft: it counts like the latest closed version.
    return of(mandate, latest, positionId, today);
  }

  /**
   * The mark that follows from the closed versions that apply later.
   *
   * @param ascending the closed versions by number
   * @param valid the version valid today, or null if all apply later
   * @param source the version the position was found in
   * @param positionId the position
   * @param found its fields there
   * @return the mark, empty if no later version differs
   */
  private static Optional<HitState> ofValidOrLater(
      List<ClosedVersion> ascending,
      @Nullable ClosedVersion valid,
      ClosedVersion source,
      String positionId,
      Map<String, String> found) {
    List<ClosedVersion> later =
        ascending.stream()
            .filter(version -> valid == null || version.number() > valid.number())
            .toList();
    boolean insuredToday =
        valid != null && fields(valid.content(), positionId).filter(found::equals).isPresent();
    if (!insuredToday) {
      LocalDate from =
          later.stream()
              .filter(version ->
                  fields(version.content(), positionId).filter(found::equals).isPresent())
              .findFirst()
              .orElse(source)
              .validFrom();
      return Optional.of(new HitState(Kind.VALID_FROM, null, from));
    }
    Optional<ClosedVersion> removing =
        later.stream()
            .filter(version -> fields(version.content(), positionId).isEmpty())
            .findFirst();
    if (removing.isPresent()) {
      return Optional.of(new HitState(Kind.ENDS_ON, null, removing.get().validFrom()));
    }
    return later.stream()
        .filter(version -> fields(version.content(), positionId).filter(found::equals).isEmpty())
        .findFirst()
        .map(version -> new HitState(Kind.CHANGES_ON, null, version.validFrom()));
  }

  /**
   * The mark of a position insured today that the draft may remove or change.
   *
   * @param draft the draft
   * @param positionId the position
   * @param found its fields today
   * @return the mark
   */
  private static HitState comparedWithDraft(
      MandateContent draft, String positionId, Map<String, String> found) {
    Optional<Map<String, String>> drafted = fields(draft, positionId);
    if (drafted.isEmpty()) {
      return new HitState(Kind.DRAFT_REMOVED, null, null);
    }
    return drafted.get().equals(found) ? CURRENT : new HitState(Kind.DRAFT_CHANGED, null, null);
  }

  /**
   * The mark of a position that a version up to today removed.
   *
   * @param ascending the closed versions by number
   * @param source the version the position was found in
   * @param positionId the position
   * @return the mark with the last version that had it and the date it ended
   */
  private static HitState noLongerInsured(
      List<ClosedVersion> ascending, ClosedVersion source, String positionId) {
    ClosedVersion last = source;
    for (ClosedVersion version : ascending) {
      if (version.number() > source.number()) {
        if (fields(version.content(), positionId).isEmpty()) {
          return new HitState(Kind.NO_LONGER_INSURED, last.number(), version.validFrom());
        }
        last = version;
      }
    }
    throw new IllegalStateException("A later version without the position is expected");
  }

  /**
   * The closed version valid on a day: the latest whose valid-from date is reached (020 FR-018).
   *
   * @param ascending the closed versions by number
   * @param day the day
   * @return the version, or null if all apply later
   */
  static @Nullable ClosedVersion validOn(List<ClosedVersion> ascending, LocalDate day) {
    ClosedVersion valid = null;
    for (ClosedVersion version : ascending) {
      if (!version.validFrom().isAfter(day)) {
        valid = version;
      }
    }
    return valid;
  }

  /**
   * The fields of a position that count as content of the certificate, by the same rules as the
   * summary of a version (020 FR-011): photo and sort order do not count.
   *
   * @param content the state
   * @param positionId the position
   * @return field to value, empty if the state lacks the position
   */
  private static Optional<Map<String, String>> fields(MandateContent content, String positionId) {
    Position position = null;
    for (Position candidate : content.positions()) {
      if (candidate.id().equals(positionId)) {
        position = candidate;
        break;
      }
    }
    if (position == null) {
      return Optional.empty();
    }
    Map<String, String> groupNames = new HashMap<>();
    for (PositionGroup group : content.groups()) {
      groupNames.put(group.id(), group.name());
    }
    return Optional.of(VersionChanges.fieldsOf(position, groupNames));
  }
}
