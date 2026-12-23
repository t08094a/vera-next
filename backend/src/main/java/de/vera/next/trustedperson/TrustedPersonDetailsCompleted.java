package de.vera.next.trustedperson;

import de.vera.next.shared.UserId;

/**
 * Published after the commit when name and phone of a trusted person are stored for the first time,
 * or again after they were missing (023 FR-008, research R5). {@code mandate} then creates the
 * documents that were waiting for the details.
 *
 * @param accountId the account of the trusted person
 */
public record TrustedPersonDetailsCompleted(UserId accountId) {}
