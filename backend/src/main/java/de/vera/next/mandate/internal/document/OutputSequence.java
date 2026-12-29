package de.vera.next.mandate.internal.document;

import de.vera.next.trustedperson.OutputDocument;
import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The order of the pages of an output by profile (036 FR-010, FR-011; data-model.md). */
final class OutputSequence {

  /** Not instantiable. */
  private OutputSequence() {}

  /**
   * The pages to output. With blank pages every copy starts on a front side: a copy after an odd
   * number of pages gets a blank page before it, so nothing follows the last copy (FR-011). A
   * document without pages does not apply to the mandate and is left out (041 FR-022).
   *
   * @param <P> the type of a page
   * @param profile the profile
   * @param documents the pages of each document that applies
   * @param blank stands for a blank page
   * @return the pages in order
   */
  static <P> List<P> of(OutputProfile profile, Map<OutputDocument, List<P>> documents, P blank) {
    List<P> pages = new ArrayList<>();
    for (OutputPart part : profile.parts()) {
      List<P> document = documents.getOrDefault(part.document(), List.of());
      if (document.isEmpty()) {
        continue;
      }
      for (int copy = 0; copy < part.copies(); copy++) {
        if (profile.blankPages() && pages.size() % 2 == 1) {
          pages.add(blank);
        }
        pages.addAll(document);
      }
    }
    return pages;
  }
}
