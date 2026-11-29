/**
 * Accounts, login with password and passkey, sessions and access rules (FR-001 to FR-008, FR-038,
 * FR-039, FR-049 to FR-055, FR-062; docs/adr/0004).
 */
@ApplicationModule(
    displayName = "Identity",
    allowedDependencies = {"shared", "audit"})
@NullMarked
package de.vera.next.identity;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
