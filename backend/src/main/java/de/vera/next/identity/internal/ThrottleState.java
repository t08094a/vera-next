package de.vera.next.identity.internal;

import java.time.Instant;

/**
 * Counter of failed attempts on one path of one account (data-model.md: login_throttles).
 *
 * @param id account key and path, {@code <key>:<path>}
 * @param failures consecutive failures
 * @param lastFailureAt time of the last failure
 * @param nextAllowedAt earliest time of the next attempt ({@code login_throttles.nextAllowedAt})
 * @param expireAt expiry by TTL, 24 hours after the last failure (FR-003)
 */
public record ThrottleState(
    String id, int failures, Instant lastFailureAt, Instant nextAllowedAt, Instant expireAt) {}
