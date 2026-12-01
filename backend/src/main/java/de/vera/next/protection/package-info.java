/**
 * Application-side encryption (FR-030, FR-040, research R7, R20).
 *
 * <p>Public API: {@link de.vera.next.protection.DataProtector}, {@link
 * de.vera.next.protection.WrappedDataKey} and {@link de.vera.next.protection.ProtectionContext}.
 * The organisation key comes from the environment or a secret service; without it the application
 * does not start.
 */
@ApplicationModule(displayName = "Protection", allowedDependencies = "shared")
@NullMarked
package de.vera.next.protection;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
