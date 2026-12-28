/**
 * The catalog of position templates (037; docs/adr/0034): predefined positions per sum, room and
 * stable, maintained by administrators and offered to every trusted person of the instance.
 *
 * <p>Owns the templates and the history of their changes. The rules for templates come from {@code
 * mandate.TemplateRules}. Publishes nothing for other modules; {@code mandate} does not know this
 * module.
 */
@ApplicationModule(
    displayName = "Catalog",
    allowedDependencies = {"shared", "audit", "mandate"})
@NullMarked
package de.vera.next.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
