/**
 * Change log and security events (FR-033 to FR-037, FR-045, research R9).
 *
 * <p>Both are append-only for the application. The change log is written in the same transaction as
 * the business change; security events are written on their own so that they survive a rollback.
 */
@ApplicationModule(
    displayName = "Audit",
    allowedDependencies = {"shared", "protection"})
@NullMarked
package de.vera.next.audit;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
