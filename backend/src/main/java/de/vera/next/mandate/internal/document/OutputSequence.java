package de.vera.next.mandate.internal.document;

import de.vera.next.trustedperson.OutputPart;
import de.vera.next.trustedperson.OutputProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** The order of the pages of an output by profile (036 FR-010 to FR-012; data-model.md). */
final class OutputSequence {

  /** Stands for a blank page; the pages of the stored document count from 1. */
  static final int BLANK = 0;

  /** Not instantiable. */
  private OutputSequence() {}

  /**
   * The pages to output. With blank pages every copy starts on a front side: a copy after an odd
   * number of pages gets a blank page before it, so nothing follows the last copy (FR-011).
   *
   * @param profile the profile
   * @param certificatePages pages of the certificate at the beginning of the stored document
   * @param pageCount pages of the stored document
   * @return the numbers of the stored pages, {@link #BLANK} for a blank page
   */
  static List<Integer> of(OutputProfile profile, int certificatePages, int pageCount) {
    List<Integer> pages = new ArrayList<>();
    for (OutputPart part : profile.parts()) {
      List<Integer> document =
          switch (part.document()) {
            case CERTIFICATE -> IntStream.rangeClosed(1, certificatePages).boxed().toList();
            case CONTENTS ->
                IntStream.rangeClosed(certificatePages + 1, pageCount).boxed().toList();
          };
      for (int copy = 0; copy < part.copies(); copy++) {
        if (profile.blankPages() && pages.size() % 2 == 1) {
          pages.add(BLANK);
        }
        pages.addAll(document);
      }
    }
    return pages;
  }

  /**
   * Whether an output is the stored document itself (FR-012).
   *
   * @param pages the pages to output
   * @param pageCount pages of the stored document
   * @return {@code true} for exactly 1 to {@code pageCount}
   */
  static boolean unchanged(List<Integer> pages, int pageCount) {
    return pages.equals(IntStream.rangeClosed(1, pageCount).boxed().toList());
  }
}
