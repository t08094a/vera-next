/**
 * Reference values for harvest values (feature 014 US3; research R6 to R10; docs/adr/0016): yields
 * per hectare from Destatis GENESIS-Online and prices from the monthly LfL-Preistelegramm, fetched,
 * checked and stored by VERA itself. The values are only shown as orientation and never stored in
 * mandates (014 FR-014, FR-020).
 *
 * <p>Nothing is published: the frontend reads the values over the endpoints of this module.
 */
@ApplicationModule(
    displayName = "Referenzwerte",
    allowedDependencies = {"shared", "audit"})
@NullMarked
package de.vera.next.reference;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
