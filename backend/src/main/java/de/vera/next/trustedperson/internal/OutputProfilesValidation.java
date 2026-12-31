package de.vera.next.trustedperson.internal;

import de.vera.next.shared.TextCharacters;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.internal.OutputProfileSettings.OwnProfile;
import de.vera.next.trustedperson.internal.OutputProfileSettings.ProfileList;
import de.vera.next.trustedperson.internal.OutputProfilesInput.ListInput;
import de.vera.next.trustedperson.internal.OutputProfilesInput.OwnInput;
import de.vera.next.trustedperson.internal.OutputProfilesInput.PartInput;
import de.vera.next.trustedperson.internal.PredefinedProfiles.PredefinedProfile;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Checks the profiles of a trusted person at the boundary of the module (036 FR-004, FR-032;
 * data-model.md „Prüfregeln“). Errors are field errors without the entered values; nothing but
 * white space around a name is corrected. The limits are technical protection limits and therefore
 * fixed (FR-004).
 *
 * <p>One instance checks one list and collects its errors.
 */
final class OutputProfilesValidation {

  /** Own profiles per list. */
  private static final int MAX_PROFILES = 20;

  /** Characters of a name. */
  private static final int MAX_NAME = 60;

  /** Entries of a profile. */
  private static final int MAX_PARTS = 10;

  /** Copies of an entry. */
  private static final int MAX_COPIES = 9;

  /** Copies of all entries of a profile together. */
  private static final int MAX_TOTAL_COPIES = 20;

  private final String prefix;
  private final List<PredefinedProfile> predefined;
  private final Set<String> storedIds;
  private final Set<String> usedIds = new HashSet<>();
  private final Set<String> usedNames = new HashSet<>();
  private final List<FieldError> errors = new ArrayList<>();

  /**
   * Prepares the check of one list.
   *
   * @param prefix the field of the list
   * @param kind the list
   * @param stored the stored list
   */
  private OutputProfilesValidation(String prefix, OutputKind kind, ProfileList stored) {
    this.prefix = prefix;
    this.predefined = PredefinedProfiles.of(kind);
    this.storedIds = stored.own().stream().map(OwnProfile::id).collect(Collectors.toSet());
    predefined.forEach(profile -> usedNames.add(comparable(profile.name())));
  }

  /**
   * Checks the input against the stored profiles.
   *
   * @param input the unchecked input
   * @param stored the stored profiles, whose IDs the input may use
   * @return the checked profiles with the version of the stored ones; new profiles have an ID
   * @throws ValidationFailedException with all field errors
   */
  static OutputProfileSettings validate(OutputProfilesInput input, OutputProfileSettings stored) {
    OutputProfilesValidation print =
        new OutputProfilesValidation("print", OutputKind.PRINT, stored.print());
    OutputProfilesValidation pdf =
        new OutputProfilesValidation("pdf", OutputKind.PDF, stored.pdf());
    ProfileList printList = print.list(input.print());
    ProfileList pdfList = pdf.list(input.pdf());
    if (printList == null || pdfList == null) {
      List<FieldError> all = new ArrayList<>(print.errors);
      all.addAll(pdf.errors);
      throw new ValidationFailedException(all);
    }
    return new OutputProfileSettings(stored.version(), printList, pdfList);
  }

  /**
   * Checks the list.
   *
   * @param input the unchecked list
   * @return the checked list, or {@code null} with collected errors
   */
  private @Nullable ProfileList list(@Nullable ListInput input) {
    if (input == null) {
      errors.add(new FieldError(prefix, "REQUIRED"));
      return null;
    }
    List<OwnProfile> own = own(input.own());
    List<String> blankPages = blankPages(input.blankPages());
    String favourite = favourite(input.favouriteId());
    if (!errors.isEmpty() || favourite == null) {
      return null;
    }
    return new ProfileList(favourite, blankPages, own);
  }

  /**
   * Checks the own profiles.
   *
   * @param input the unchecked profiles
   * @return the valid ones
   */
  private List<OwnProfile> own(@Nullable List<@Nullable OwnInput> input) {
    List<OwnProfile> own = new ArrayList<>();
    if (input == null) {
      error(".own", "REQUIRED");
      return own;
    }
    if (input.size() > MAX_PROFILES) {
      error(".own", "TOO_MANY");
      return own;
    }
    for (int i = 0; i < input.size(); i++) {
      OwnProfile profile = profile(".own[" + i + "]", input.get(i));
      if (profile != null) {
        own.add(profile);
      }
    }
    return own;
  }

  /**
   * Checks an own profile.
   *
   * @param field the field of the profile
   * @param input the unchecked profile
   * @return the profile, or {@code null} with collected errors
   */
  private @Nullable OwnProfile profile(String field, @Nullable OwnInput input) {
    if (input == null) {
      error(field, "REQUIRED");
      return null;
    }
    String id = id(field + ".id", input.id());
    String name = name(field + ".name", input.name());
    Boolean blankPages = input.blankPages();
    if (blankPages == null) {
      error(field + ".blankPages", "REQUIRED");
    }
    List<OutputPart> parts = parts(field + ".parts", input.parts());
    if (id == null || name == null || blankPages == null) {
      return null;
    }
    return new OwnProfile(id, name, blankPages, parts);
  }

  /**
   * Checks the ID of an own profile: a stored one of this list, once, or none for a new profile.
   *
   * @param field the field
   * @param id the ID
   * @return the ID, a new one for a new profile, or {@code null} with a collected error
   */
  private @Nullable String id(String field, @Nullable String id) {
    if (id == null) {
      return UUID.randomUUID().toString();
    }
    if (!storedIds.contains(id) || !usedIds.add(id)) {
      error(field, "NOT_ALLOWED");
      return null;
    }
    return id;
  }

  /**
   * Checks a name: printable characters, not too long, unique in the list regardless of case.
   *
   * @param field the field
   * @param value the name
   * @return the trimmed name, or {@code null} with a collected error
   */
  private @Nullable String name(String field, @Nullable String value) {
    String name = value == null ? "" : value.strip();
    if (name.isEmpty()) {
      error(field, "REQUIRED");
    } else if (!name.codePoints().allMatch(TextCharacters::printable)) {
      error(field, "INVALID_CHARACTERS");
    } else if (name.codePointCount(0, name.length()) > MAX_NAME) {
      error(field, "LENGTH");
    } else if (!usedNames.add(comparable(name))) {
      error(field, "DUPLICATE");
    } else {
      return name;
    }
    return null;
  }

  /**
   * Checks the entries of a profile.
   *
   * @param field the field
   * @param input the unchecked entries
   * @return the valid entries
   */
  private List<OutputPart> parts(String field, @Nullable List<@Nullable PartInput> input) {
    List<OutputPart> parts = new ArrayList<>();
    if (input == null || input.isEmpty()) {
      error(field, "REQUIRED");
      return parts;
    }
    if (input.size() > MAX_PARTS) {
      error(field, "TOO_MANY");
      return parts;
    }
    for (int i = 0; i < input.size(); i++) {
      OutputPart part = part(field + "[" + i + "]", input.get(i));
      if (part != null) {
        parts.add(part);
      }
    }
    if (parts.stream().mapToInt(OutputPart::copies).sum() > MAX_TOTAL_COPIES) {
      error(field, "TOO_MANY");
    }
    return parts;
  }

  /**
   * Checks an entry.
   *
   * @param field the field of the entry
   * @param input the unchecked entry
   * @return the entry, or {@code null} with collected errors
   */
  private @Nullable OutputPart part(String field, @Nullable PartInput input) {
    if (input == null) {
      error(field, "REQUIRED");
      return null;
    }
    OutputDocument document = document(field + ".document", input.document());
    Integer copies = input.copies();
    if (copies == null) {
      error(field + ".copies", "REQUIRED");
    } else if (copies < 1 || copies > MAX_COPIES) {
      error(field + ".copies", "RANGE");
      return null;
    }
    return document == null || copies == null ? null : new OutputPart(document, copies);
  }

  /**
   * Checks the name of a document.
   *
   * @param field the field
   * @param name the name
   * @return the document, or {@code null} with a collected error
   */
  private @Nullable OutputDocument document(String field, @Nullable String name) {
    if (name == null) {
      error(field, "REQUIRED");
      return null;
    }
    for (OutputDocument document : OutputDocument.values()) {
      if (document.name().equals(name)) {
        return document;
      }
    }
    error(field, "NOT_ALLOWED");
    return null;
  }

  /**
   * Checks the given profiles with blank pages: only given ones of this list, each once.
   *
   * @param ids the IDs
   * @return the IDs
   */
  private List<String> blankPages(@Nullable List<@Nullable String> ids) {
    List<String> checked = new ArrayList<>();
    if (ids == null) {
      error(".blankPages", "REQUIRED");
      return checked;
    }
    for (String id : ids) {
      if (id == null || !predefined(id) || checked.contains(id)) {
        error(".blankPages", "NOT_ALLOWED");
        return checked;
      }
      checked.add(id);
    }
    return checked;
  }

  /**
   * Checks the favourite: a given profile or an own one that stays stored.
   *
   * @param id the ID
   * @return the ID, or {@code null} with a collected error
   */
  private @Nullable String favourite(@Nullable String id) {
    if (id == null) {
      error(".favouriteId", "REQUIRED");
      return null;
    }
    if (!predefined(id) && !usedIds.contains(id)) {
      error(".favouriteId", "NOT_ALLOWED");
      return null;
    }
    return id;
  }

  /**
   * Whether an ID belongs to a given profile of this list.
   *
   * @param id the ID
   * @return {@code true} if it does
   */
  private boolean predefined(String id) {
    return predefined.stream().anyMatch(profile -> profile.id().equals(id));
  }

  /**
   * Collects an error of a field of the list.
   *
   * @param field the field below the list
   * @param code the code
   */
  private void error(String field, String code) {
    errors.add(new FieldError(prefix + field, code));
  }

  /**
   * A name for the comparison regardless of case.
   *
   * @param name the name
   * @return the comparable name
   */
  private static String comparable(String name) {
    return name.toLowerCase(Locale.GERMAN);
  }
}
