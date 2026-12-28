package de.vera.next.trustedperson.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Unchecked profiles as sent by the trusted person (036 contracts/api.md: OutputProfilesInput).
 * Checked only by {@link OutputProfilesValidation}.
 *
 * @param version the version read before
 * @param print the list for printing
 * @param pdf the list for PDF
 */
public record OutputProfilesInput(
    @Nullable Long version, @Nullable ListInput print, @Nullable ListInput pdf) {

  /**
   * An unchecked list.
   *
   * @param favouriteId the ID of the favourite
   * @param blankPages the IDs of the given profiles with blank pages
   * @param own the own profiles
   */
  public record ListInput(
      @Nullable String favouriteId,
      @Nullable List<@Nullable String> blankPages,
      @Nullable List<@Nullable OwnInput> own) {

    @Override
    public String toString() {
      return "ListInput[redacted]";
    }
  }

  /**
   * An unchecked own profile.
   *
   * @param id the ID of a stored profile, or {@code null} for a new one
   * @param name the name
   * @param blankPages whether blank pages are inserted
   * @param parts the documents
   */
  public record OwnInput(
      @Nullable String id,
      @Nullable String name,
      @Nullable Boolean blankPages,
      @Nullable List<@Nullable PartInput> parts) {

    @Override
    public String toString() {
      return "OwnInput[redacted]";
    }
  }

  /**
   * An unchecked entry.
   *
   * @param document the name of the document
   * @param copies the number of copies
   */
  public record PartInput(@Nullable String document, @Nullable Integer copies) {}
}
