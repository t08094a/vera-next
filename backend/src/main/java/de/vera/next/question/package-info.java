/**
 * Questions of the trusted persons to the office and their answers (feature 050; docs/adr/0045).
 *
 * <p>Owns the questions with their texts, encrypted with a data key per question. Of a mandate it
 * stores only ID and number, checked through {@link de.vera.next.mandate.ReportedMandates}, and
 * removes its questions when {@link de.vera.next.mandate.MandateRemoved} is published. Publishes
 * only the key maintenance for the maintenance tool.
 */
@ApplicationModule(
    displayName = "Question",
    allowedDependencies = {"shared", "protection", "audit", "identity", "trustedperson", "mandate"})
@NullMarked
package de.vera.next.question;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
