/**
 * The one organisation of the instance: creation and change by administrators, public name and
 * access contact, change history (006; docs/adr/0012). Implements the ports {@link
 * de.vera.next.identity.InvitationPrerequisite} and {@link de.vera.next.identity.ContextWordSource}
 * of {@code identity}.
 */
@ApplicationModule(
    displayName = "Organisation",
    allowedDependencies = {"shared", "audit", "identity", "banking"})
@NullMarked
package de.vera.next.organisation;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
