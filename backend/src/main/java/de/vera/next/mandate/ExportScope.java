package de.vera.next.mandate;

import de.vera.next.shared.UserId;
import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Scope of an export (005 FR-007; data-model.md: exports.scope).
 *
 * @param type all mandates, those of one trusted person or those of a period
 * @param owner the trusted person, only for {@link Type#TRUSTED_PERSON}
 * @param from first day of the period, only for {@link Type#PERIOD}
 * @param to last day of the period, only for {@link Type#PERIOD}
 */
public record ExportScope(
    Type type, @Nullable UserId owner, @Nullable LocalDate from, @Nullable LocalDate to) {

  /** Types of scope. */
  public enum Type {
    /** All mandates. */
    ALL,
    /** The mandates a trusted person is responsible for. */
    TRUSTED_PERSON,
    /** The mandates valid on at least one day of the period. */
    PERIOD
  }

  /**
   * Checks that only the values of the type are set.
   *
   * @param type the type
   * @param owner the trusted person
   * @param from first day
   * @param to last day
   */
  public ExportScope {
    Objects.requireNonNull(type, "type");
    boolean ownerSet = owner != null;
    boolean noPeriod = from == null && to == null;
    boolean valid =
        switch (type) {
          case ALL -> !ownerSet && noPeriod;
          case TRUSTED_PERSON -> ownerSet && noPeriod;
          case PERIOD -> !ownerSet && from != null && to != null && !from.isAfter(to);
        };
    if (!valid) {
      throw new IllegalArgumentException("scope values do not match the type");
    }
  }

  /**
   * All mandates.
   *
   * @return the scope
   */
  public static ExportScope all() {
    return new ExportScope(Type.ALL, null, null, null);
  }

  /**
   * The mandates of one trusted person.
   *
   * @param owner the trusted person
   * @return the scope
   */
  public static ExportScope trustedPerson(UserId owner) {
    return new ExportScope(Type.TRUSTED_PERSON, owner, null, null);
  }

  /**
   * The mandates of a period.
   *
   * @param from first day
   * @param to last day
   * @return the scope
   */
  public static ExportScope period(LocalDate from, LocalDate to) {
    return new ExportScope(Type.PERIOD, null, from, to);
  }
}
