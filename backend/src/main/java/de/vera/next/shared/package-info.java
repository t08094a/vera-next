/**
 * Shared kernel: small, stable types used by several modules (contracts/modules.md).
 *
 * <p>Contains the user ID and principal type, the names of role and login factors, the business
 * exceptions that the web layer maps to HTTP answers, and the interface of the usage limits
 * (FR-056). It depends on no other module and holds no data.
 */
@ApplicationModule(
    displayName = "Shared kernel",
    allowedDependencies = {})
@NullMarked
package de.vera.next.shared;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
