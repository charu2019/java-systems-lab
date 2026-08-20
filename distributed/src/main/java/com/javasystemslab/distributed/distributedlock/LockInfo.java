package com.javasystemslab.distributed.distributedlock;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Immutable information about a distributed lock.
 * Tracks the lock identity, holder, path, timing, and lease details.
 */
public class LockInfo {

    private final String lockId;
    private final String clientId;
    private final String lockPath;
    private final LocalDateTime acquiredAt;
    private final Duration leaseDuration;

    /**
     * Creates a new lock info instance.
     *
     * @param lockId         unique identifier for this lock instance
     * @param clientId       the client holding the lock
     * @param lockPath       the resource path protected by the lock
     * @param acquiredAt     when the lock was acquired
     * @param leaseDuration  how long the lease is valid
     */
    public LockInfo(String lockId, String clientId, String lockPath,
                    LocalDateTime acquiredAt, Duration leaseDuration) {
        this.lockId = lockId;
        this.clientId = clientId;
        this.lockPath = lockPath;
        this.acquiredAt = acquiredAt;
        this.leaseDuration = leaseDuration;
    }

    /**
     * Returns the unique lock identifier.
     */
    public String getLockId() {
        return lockId;
    }

    /**
     * Returns the client identifier holding this lock.
     */
    public String getClientId() {
        return clientId;
    }

    /**
     * Returns the resource path protected by this lock.
     */
    public String getLockPath() {
        return lockPath;
    }

    /**
     * Returns the time the lock was acquired.
     */
    public LocalDateTime getAcquiredAt() {
        return acquiredAt;
    }

    /**
     * Returns the lease duration.
     */
    public Duration getLeaseDuration() {
        return leaseDuration;
    }

    /**
     * Checks whether the lock lease has expired relative to the given point in time.
     *
     * @param now the current time
     * @return true if the lease has expired
     */
    public boolean isExpired(LocalDateTime now) {
        return acquiredAt.plus(leaseDuration).isBefore(now);
    }

    /**
     * Checks whether the lock lease has expired relative to the current time.
     *
     * @return true if the lease has expired
     */
    public boolean isExpired() {
        return isExpired(LocalDateTime.now());
    }

    /**
     * Returns the remaining lease time as a Duration.
     *
     * @param now the current time
     * @return the remaining duration, or Duration.ZERO if expired
     */
    public Duration remainingLease(LocalDateTime now) {
        LocalDateTime expiresAt = acquiredAt.plus(leaseDuration);
        Duration remaining = Duration.between(now, expiresAt);
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }

    @Override
    public String toString() {
        return String.format("LockInfo{lockId='%s', client='%s', path='%s', acquired=%s, lease=%s, expired=%b}",
                lockId, clientId, lockPath, acquiredAt, leaseDuration, isExpired());
    }
}
