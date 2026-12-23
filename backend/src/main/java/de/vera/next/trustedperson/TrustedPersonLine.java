package de.vera.next.trustedperson;

import org.jspecify.annotations.Nullable;

/**
 * What the insurance certificate shows of the trusted person (023 FR-003): name and phone, and
 * mobile and e-mail if filled. Address and bank account never leave the module this way.
 *
 * @param name the name
 * @param phone the phone number
 * @param mobile the mobile number, or {@code null}
 * @param email the e-mail address, or {@code null}
 */
public record TrustedPersonLine(
    String name, String phone, @Nullable String mobile, @Nullable String email) {

  /**
   * Checks the required parts.
   *
   * @throws IllegalArgumentException if name or phone is blank
   */
  public TrustedPersonLine {
    if (name.isBlank() || phone.isBlank()) {
      throw new IllegalArgumentException("Name and phone are required");
    }
  }

  @Override
  public String toString() {
    return "TrustedPersonLine[redacted]";
  }
}
