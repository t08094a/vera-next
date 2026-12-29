/**
 * The annexes of the application for insurance (041; docs/adr/0036): product information,
 * consultation record, receipt, privacy notice and SEPA direct debit mandate.
 *
 * <p>Owns the texts of the association in unchangeable versions and creates the PDFs from them.
 * {@code mandate} uses {@link de.vera.next.annex.Annexes} and hands over the details to fill in.
 * The port {@link de.vera.next.annex.AnnexCreditor} is implemented by {@code contribution}.
 */
@ApplicationModule(
    displayName = "Annex",
    allowedDependencies = {"shared", "audit", "identity", "organisation"})
@NullMarked
package de.vera.next.annex;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
