/**
 * The catalog of position templates (037; docs/adr/0034): predefined positions per sum, room and
 * stable, maintained by administrators and offered to every trusted person of the instance.
 *
 * <p>Since 048 (docs/adr/0043) also the proposals of trusted persons, the evaluation of all
 * positions without a template and their assignment to templates.
 *
 * <p>Owns the templates, the proposals, the assignments and the history of their changes. The rules
 * for templates come from {@code mandate.TemplateRules}, the positions from {@code
 * mandate.FreePositions}, the names of those who proposed from {@code trustedperson} and {@code
 * identity}. Publishes nothing for other modules; {@code mandate} does not know this module.
 */
@ApplicationModule(
    displayName = "Catalog",
    allowedDependencies = {"shared", "audit", "identity", "mandate", "trustedperson"})
@NullMarked
package de.vera.next.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
