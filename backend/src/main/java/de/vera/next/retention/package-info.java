/**
 * Retention and deletion of mandates and protocols (feature 004, FR-001 to FR-021; ADR 0010).
 *
 * <p>Owns deletion holds, approvals of retention runs, runs, observations and deletion records. The
 * retention run itself is a separate process ({@link de.vera.next.retention.RetentionApplication})
 * with its own database role {@code veraRetention}; the web application only offers the
 * administration of holds and approvals, the confirmation after a restore and the monitoring of the
 * runs. Reaches mandates and the change log only through {@code mandate.MandateRetention};
 * publishes nothing for other modules.
 */
@ApplicationModule(
    displayName = "Retention",
    allowedDependencies = {"shared", "audit", "identity", "mandate"})
@NullMarked
package de.vera.next.retention;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
