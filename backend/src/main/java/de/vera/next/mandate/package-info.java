/**
 * Mandates of the trusted persons (FR-010 to FR-029, FR-063 to FR-072).
 *
 * <p>No Java API for other modules; access only over HTTP. Every data access filters by the
 * responsible trusted person.
 */
@ApplicationModule(
    displayName = "Mandate",
    allowedDependencies = {
      "shared",
      "protection",
      "audit",
      "banking",
      "organisation",
      "identity",
      "trustedperson"
    })
@NullMarked
package de.vera.next.mandate;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
