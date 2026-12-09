/**
 * IBAN rules per SEPA country and the bank sort code directory of the Deutsche Bundesbank (feature
 * 007; docs/adr/0013).
 *
 * <p>Published: {@link de.vera.next.banking.IbanRules}, {@link de.vera.next.banking.IbanViolation}.
 * Everything else is internal.
 */
@ApplicationModule(
    displayName = "Banking",
    allowedDependencies = {"shared", "audit"})
@NullMarked
package de.vera.next.banking;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
