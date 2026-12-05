package de.vera.next.identity.internal;

import java.time.Instant;

/**
 * The last ended lock of an account, without note and actor (003 data-model.md: accounts.lastLock,
 * FR-017, FR-020).
 *
 * @param lockedAt start of the lock
 * @param unlockedAt end of the lock
 */
public record LockPeriod(Instant lockedAt, Instant unlockedAt) {}
