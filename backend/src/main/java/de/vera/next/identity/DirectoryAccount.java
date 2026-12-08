package de.vera.next.identity;

import de.vera.next.shared.UserId;

/**
 * An account in the directory for an export: ID and user name only (005 FR-007).
 *
 * @param id the account
 * @param username the user name
 */
public record DirectoryAccount(UserId id, String username) {}
