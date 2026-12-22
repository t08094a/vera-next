package de.vera.next.organisation.internal;

import de.vera.next.organisation.Letterhead;
import de.vera.next.organisation.LetterheadValues;
import org.springframework.stereotype.Service;

/** Reads the letterhead in force from the stored setting or the defaults (021 FR-011). */
@Service
class LetterheadService implements Letterhead {

  private final OrganisationStore store;

  /**
   * Creates the service.
   *
   * @param store the stored settings
   */
  LetterheadService(OrganisationStore store) {
    this.store = store;
  }

  @Override
  public LetterheadValues current() {
    return store.letterhead().values();
  }
}
