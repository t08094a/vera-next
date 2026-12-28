/**
 * The details of a trusted person (023, docs/adr/0023): name, phone, address, mobile, e-mail and
 * bank account, maintained only by the person herself, stored encrypted with a data key of their
 * own and recorded in the change log. Also her profiles for printing and PDF (036, docs/adr/0033),
 * offered to {@code mandate} by {@link de.vera.next.trustedperson.OutputProfiles}. Publishes {@link
 * de.vera.next.trustedperson.TrustedPersonContact} for the insurance certificate and the lock in
 * {@code mandate}, and implements the port {@link de.vera.next.identity.AccountContactSource} of
 * {@code identity}.
 */
@ApplicationModule(
    displayName = "Trusted person",
    allowedDependencies = {"shared", "audit", "protection", "identity", "banking"})
@NullMarked
package de.vera.next.trustedperson;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
