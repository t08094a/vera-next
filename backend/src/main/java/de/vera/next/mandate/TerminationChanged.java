package de.vera.next.mandate;

import java.time.Instant;

/**
 * The termination of a mandate with a closed version was recorded, changed or lifted (046 FR-006;
 * research R8). Published synchronously in the transaction that stores the change. A letter that is
 * only added to a termination publishes nothing.
 *
 * @param mandateId the mandate
 * @param versionNumber the last closed version
 * @param terminated whether a termination or exclusion applies now
 * @param changedAt when it was stored
 */
public record TerminationChanged(
    String mandateId, int versionNumber, boolean terminated, Instant changedAt) {}
