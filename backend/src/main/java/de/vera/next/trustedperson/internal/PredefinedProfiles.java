package de.vera.next.trustedperson.internal;

import static de.vera.next.trustedperson.OutputDocument.CERTIFICATE;
import static de.vera.next.trustedperson.OutputDocument.CONTENTS;

import de.vera.next.trustedperson.OutputKind;
import de.vera.next.trustedperson.OutputPart;
import java.util.List;

/**
 * The profiles VERA gives to every trusted person (036 FR-002; data-model.md). Their IDs are stored
 * as favourite and must not change. The first of each list is the favourite until the person
 * chooses another one (FR-005).
 */
final class PredefinedProfiles {

  private static final List<PredefinedProfile> PRINT =
      List.of(
          new PredefinedProfile(
              "complete",
              "Gesamtausdruck",
              List.of(new OutputPart(CERTIFICATE, 3), new OutputPart(CONTENTS, 2))),
          new PredefinedProfile(
              "single",
              "Einzeldruck",
              List.of(new OutputPart(CERTIFICATE, 1), new OutputPart(CONTENTS, 1))),
          new PredefinedProfile(
              "member-and-trusted-person",
              "Mandant und Vertrauensperson",
              List.of(
                  new OutputPart(CERTIFICATE, 1),
                  new OutputPart(CONTENTS, 1),
                  new OutputPart(CERTIFICATE, 1),
                  new OutputPart(CONTENTS, 1))));

  private static final List<PredefinedProfile> PDF =
      List.of(
          new PredefinedProfile(
              "certificate-and-contents",
              "Versicherungsschein und Inhalt",
              List.of(new OutputPart(CERTIFICATE, 1), new OutputPart(CONTENTS, 1))));

  /** Not instantiable. */
  private PredefinedProfiles() {}

  /**
   * The given profiles of a list.
   *
   * @param kind the list
   * @return the profiles in their order
   */
  static List<PredefinedProfile> of(OutputKind kind) {
    return switch (kind) {
      case PRINT -> PRINT;
      case PDF -> PDF;
    };
  }

  /**
   * A given profile. Whether it has blank pages is chosen by the trusted person (FR-003).
   *
   * @param id the fixed ID
   * @param name the name
   * @param parts the documents
   */
  record PredefinedProfile(String id, String name, List<OutputPart> parts) {}
}
