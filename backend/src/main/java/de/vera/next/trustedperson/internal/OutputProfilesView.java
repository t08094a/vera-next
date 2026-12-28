package de.vera.next.trustedperson.internal;

import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.internal.OutputProfileSettings.OwnProfile;
import de.vera.next.trustedperson.internal.OutputProfileSettings.ProfileList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The given and own profiles as answered (036 contracts/api.md: OutputProfiles).
 *
 * @param version the version
 * @param print the profiles for printing
 * @param pdf the profiles for PDF
 */
public record OutputProfilesView(long version, ListView print, ListView pdf) {

  /**
   * Joins the given profiles with the choices of the person.
   *
   * @param settings the settings
   * @return the view
   */
  static OutputProfilesView of(OutputProfileSettings settings) {
    return new OutputProfilesView(
        settings.version(), list(OutputKind.PRINT, settings), list(OutputKind.PDF, settings));
  }

  /**
   * The given profiles of a list first, then the own ones.
   *
   * @param kind the list
   * @param settings the settings
   * @return the list
   */
  static ListView list(OutputKind kind, OutputProfileSettings settings) {
    ProfileList chosen = settings.list(kind);
    Stream<ProfileView> predefined =
        PredefinedProfiles.of(kind).stream()
            .map(given ->
                new ProfileView(
                    given.id(),
                    given.name(),
                    true,
                    chosen.blankPages().contains(given.id()),
                    given.parts()));
    return new ListView(
        chosen.favouriteId(),
        Stream.concat(predefined, chosen.own().stream().map(ProfileView::of)).toList());
  }

  /**
   * One list.
   *
   * @param favouriteId the ID of the favourite
   * @param profiles the profiles
   */
  public record ListView(String favouriteId, List<ProfileView> profiles) {}

  /**
   * One profile.
   *
   * @param id the ID
   * @param name the name
   * @param predefined whether VERA gives it, so only the blank pages can be changed
   * @param blankPages whether blank pages are inserted
   * @param parts the documents
   */
  public record ProfileView(
      String id, String name, boolean predefined, boolean blankPages, List<OutputPart> parts) {

    /**
     * An own profile.
     *
     * @param own the profile
     * @return the view
     */
    static ProfileView of(OwnProfile own) {
      return new ProfileView(own.id(), own.name(), false, own.blankPages(), own.parts());
    }

    @Override
    public String toString() {
      return "ProfileView[id=" + id + "]";
    }
  }
}
