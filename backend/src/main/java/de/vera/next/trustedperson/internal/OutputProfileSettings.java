package de.vera.next.trustedperson.internal;

import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputPart;
import java.util.List;

/**
 * What a trusted person has chosen for printing and PDF (036 data-model.md).
 *
 * @param version the version, 0 if nothing is stored
 * @param print the list for printing
 * @param pdf the list for PDF
 */
record OutputProfileSettings(long version, ProfileList print, ProfileList pdf) {

  /**
   * The settings of a person who has never changed anything (FR-005).
   *
   * @return version 0 with the first given profile of each list as favourite
   */
  static OutputProfileSettings initial() {
    return new OutputProfileSettings(0, initial(OutputKind.PRINT), initial(OutputKind.PDF));
  }

  /**
   * A list without own profiles.
   *
   * @param kind the list
   * @return the list with the first given profile as favourite
   */
  private static ProfileList initial(OutputKind kind) {
    return new ProfileList(PredefinedProfiles.of(kind).getFirst().id(), List.of(), List.of());
  }

  /**
   * One of the two lists.
   *
   * @param kind the list
   * @return the list
   */
  ProfileList list(OutputKind kind) {
    return switch (kind) {
      case PRINT -> print;
      case PDF -> pdf;
    };
  }

  /**
   * The choices in one list.
   *
   * @param favouriteId the ID of the favourite
   * @param blankPages the IDs of the given profiles with blank pages
   * @param own the own profiles in the order they were created
   */
  record ProfileList(String favouriteId, List<String> blankPages, List<OwnProfile> own) {}

  /**
   * An own profile.
   *
   * @param id the ID, assigned by the server
   * @param name the name
   * @param blankPages whether blank pages are inserted
   * @param parts the documents
   */
  record OwnProfile(String id, String name, boolean blankPages, List<OutputPart> parts) {

    @Override
    public String toString() {
      return "OwnProfile[id=" + id + "]";
    }
  }
}
