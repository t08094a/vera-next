/**
 * Collection of the yearly contribution by SEPA direct debit (feature 009; docs/adr/0014).
 *
 * <p>Owns the settings of the collection (creditor, fiscal year, premium rates, remittance text,
 * validity of the format versions), the notice after a change of the creditor details and the
 * records of the generated files. Reads mandates only through {@code mandate.ContributionMandates};
 * never stores a generated file. Publishes nothing for other modules; implements the ports {@link
 * de.vera.next.mandate.ContributionCutoffs} of {@code mandate} and {@link
 * de.vera.next.annex.AnnexCreditor} of {@code annex}.
 */
@ApplicationModule(
    displayName = "Contribution",
    allowedDependencies = {"shared", "audit", "identity", "mandate", "banking", "annex"})
@NullMarked
package de.vera.next.contribution;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
