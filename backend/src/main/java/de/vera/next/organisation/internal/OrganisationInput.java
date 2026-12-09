package de.vera.next.organisation.internal;

import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for creating or changing the organisation (006 contracts/openapi.yaml:
 * OrganisationInput, OrganisationChange). Unknown fields are refused by the JSON reader; all values
 * are checked by {@link OrganisationValidation} before any business logic runs.
 *
 * @param name full name
 * @param shortName short name
 * @param accessContact contact for questions about access
 * @param version the version the change is based on; only for a change
 */
public record OrganisationInput(
    @Nullable String name,
    @Nullable String shortName,
    @Nullable ContactInput accessContact,
    @Nullable Long version) {

  /**
   * Input of the access contact.
   *
   * @param label designation
   * @param email e-mail address
   * @param phone telephone number
   */
  public record ContactInput(
      @Nullable String label, @Nullable String email, @Nullable String phone) {

    /**
     * Hides the values, which may be personal data, from logs.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "ContactInput[…]";
    }
  }

  /**
   * Hides the values from logs (006 FR-013, plan T-O8).
   *
   * @return the type name and version only
   */
  @Override
  public String toString() {
    return "OrganisationInput[version=" + version + "]";
  }
}
