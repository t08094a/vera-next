package de.vera.next.organisation;

/** The letterhead and fixed texts of the insurance certificate in force (021 FR-011). */
public interface Letterhead {

  /**
   * Returns the letterhead now in force.
   *
   * @return the values; the defaults until an administrator changes them
   */
  LetterheadValues current();
}
