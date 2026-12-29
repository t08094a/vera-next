/**
 * Notices to the office of the association about new, changed, terminated and deleted mandates
 * (feature 046; docs/adr/0041).
 *
 * <p>Owns the notices and their progress, but no contents of mandates: it hears of a change through
 * the events of {@code mandate} in the transaction of the change, and reads what it shows through
 * {@link de.vera.next.mandate.ReportedMandates} and {@link de.vera.next.mandate.OfficeQueries}.
 * Publishes nothing for other modules.
 */
@ApplicationModule(
    displayName = "Office",
    allowedDependencies = {"shared", "audit", "identity", "mandate", "trustedperson"})
@NullMarked
package de.vera.next.office;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
