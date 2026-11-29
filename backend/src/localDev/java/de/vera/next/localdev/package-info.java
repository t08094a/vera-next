/**
 * Development-only helpers that are never part of the production artifact (FR-059).
 *
 * <p>Contains the generator for the local {@code .env} file. Test accounts and the local password
 * blocklist live in the {@code localDev} source set of their modules.
 */
@NullMarked
package de.vera.next.localdev;

import org.jspecify.annotations.NullMarked;
