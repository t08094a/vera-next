/**
 * Export of mandate data for a tax audit and for a change of system (feature 005, FR-001 to FR-025;
 * ADR 0011).
 *
 * <p>Owns the export jobs ({@code exports}) and the export files in a directory outside the
 * database. Reads mandates only through {@code mandate.MandateExport}, already reduced to the
 * fields of the kind of export, and accounts only through {@code identity.AccountDirectory}. Never
 * decrypts itself; encrypts the archive with a one-time password. Publishes nothing for other
 * modules.
 */
@ApplicationModule(
    displayName = "Export",
    allowedDependencies = {"shared", "audit", "identity", "mandate"})
@NullMarked
package de.vera.next.export;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
