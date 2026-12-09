package de.vera.next.organisation.internal;

import de.vera.next.identity.InvitationPrerequisite;
import org.springframework.stereotype.Component;

/** Answers {@link InvitationPrerequisite} of {@code identity} (006 FR-004, research R8). */
@Component
class OrganisationPresence implements InvitationPrerequisite {

  private final OrganisationStore store;

  /**
   * Creates the component.
   *
   * @param store the organisation
   */
  OrganisationPresence(OrganisationStore store) {
    this.store = store;
  }

  /**
   * Tells whether the organisation exists; read from the database at every call.
   *
   * @return {@code true} if created
   */
  @Override
  public boolean organisationPresent() {
    return store.present();
  }
}
