package de.vera.next.organisation;

import org.jspecify.annotations.Nullable;

/**
 * Contact for questions about access (006 FR-005): whom trusted persons ask when they cannot log
 * in. Public (FR-009).
 *
 * @param label designation, for example "Geschäftsstelle"
 * @param email e-mail address, or {@code null}
 * @param phone telephone number, or {@code null}; at least one of e-mail and telephone is set
 */
public record AccessContact(String label, @Nullable String email, @Nullable String phone) {}
