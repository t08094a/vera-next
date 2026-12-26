/**
 * Mandates of the trusted persons (FR-010 to FR-029, FR-063 to FR-072).
 *
 * <p>Access over HTTP filters every data access by the responsible trusted person. Other modules
 * use only the interfaces of this package, each published for one module. The port {@link
 * de.vera.next.mandate.ContributionCutoffs} is implemented by {@code contribution}.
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
