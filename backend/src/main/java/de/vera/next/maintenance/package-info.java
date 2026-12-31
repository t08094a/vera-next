/**
 * Maintenance tool of the operator, started without web server (FR-046, FR-055; research R7).
 *
 * <p>Ends sessions of one or all accounts and re-encrypts all mandates and their change log values
 * after a compromised key. Uses only the published interfaces of {@code identity}, {@code mandate}
 * and {@code audit}; never reads mandate content outside the re-encryption and never shows it. Runs
 * with its own database role {@code veraMaintenance}.
 */
@ApplicationModule(
    displayName = "Maintenance",
    allowedDependencies = {"shared", "identity", "mandate", "audit", "trustedperson", "question"})
@NullMarked
package de.vera.next.maintenance;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
