/**
 * Metrics for the operator (feature 035; docs/adr/0032): the protected endpoint for Prometheus on
 * its own port, its settings and the counters of the downloads.
 *
 * <p>Nothing is published. Metrics carry numbers and fixed names only, never users, addresses,
 * mandates or input (035 FR-004).
 */
@ApplicationModule(
    displayName = "Monitoring",
    allowedDependencies = {"shared"})
@NullMarked
package de.vera.next.monitoring;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
