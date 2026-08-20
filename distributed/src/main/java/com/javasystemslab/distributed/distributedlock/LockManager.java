package com.javasystemslab.distributed.distributedlock;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Distributed lock manager simulation.
 * Manages lock acquisition, release, and automatic lease expiration.
 * Uses ConcurrentHashMap for lock storage and a ReadWriteLock for internal consistency.
 * A scheduled cleanup task periodically removes expired leases.
 */
public class LockManager {

    private final ConcurrentHashMap<String, LockInfo> locks;
    private final ReadWriteLock internalLock;
    private final ScheduledExecutorService cleanupScheduler;

    /**
     * Creates a lock manager with default settings.
     * Starts a background cleanup thread that checks for expired leases every 5 seconds.
     */
    public LockManager() {
        this.locks = new ConcurrentHashMap<>();
        this.internalLock = new ReentrantReadWriteLock();
        this.cleanupScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "lock-cleanup");
            t.setDaemon(true);
            return t;
        });
        this.cleanupScheduler.scheduleAtFixedRate(
                this::cleanupExpiredLocks, 5, 5, TimeUnit.SECONDS);
    }

    /**
     * Attempts to acquire a lock on the given path for the specified client.
     *
     * @param lockPath the resource path to lock
     * @param clientId the client requesting the lock
     * @param lease    the lease duration for this lock
     * @return the LockInfo if the lock was acquired, or null if already locked by another client
     */
    public LockInfo acquireLock(String lockPath, String clientId, Duration lease) {
        internalLock.writeLock().lock();
        try {
            LockInfo existing = locks.get(lockPath);
            if (existing != null && !existing.isExpired()) {
                // Already locked and not expired
                if (existing.getClientId().equals(clientId)) {
                    return existing; // Re-entrant: same client already holds it
                }
                return null; // Locked by another client
            }
            // Lock is free or expired — acquire it
            String lockId = UUID.randomUUID().toString();
            LockInfo lockInfo = new LockInfo(lockId, clientId, lockPath,
                    LocalDateTime.now(), lease);
            locks.put(lockPath, lockInfo);
            return lockInfo;
        } finally {
            internalLock.writeLock().unlock();
        }
    }

    /**
     * Releases a lock if held by the specified client.
     *
     * @param lockPath the resource path
     * @param clientId the client releasing the lock
     * @return true if the lock was successfully released
     */
    public boolean releaseLock(String lockPath, String clientId) {
        internalLock.writeLock().lock();
        try {
            LockInfo lockInfo = locks.get(lockPath);
            if (lockInfo == null) {
                return false;
            }
            if (!lockInfo.getClientId().equals(clientId)) {
                return false; // Not the lock holder
            }
            locks.remove(lockPath);
            return true;
        } finally {
            internalLock.writeLock().unlock();
        }
    }

    /**
     * Checks if a lock path is currently locked (and not expired).
     *
     * @param lockPath the resource path
     * @return true if locked by a non-expired lease
     */
    public boolean isLocked(String lockPath) {
        internalLock.readLock().lock();
        try {
            LockInfo lockInfo = locks.get(lockPath);
            return lockInfo != null && !lockInfo.isExpired();
        } finally {
            internalLock.readLock().unlock();
        }
    }

    /**
     * Returns the current lock info for a given path, or null if not locked.
     *
     * @param lockPath the resource path
     * @return the LockInfo, or null
     */
    public LockInfo getLockInfo(String lockPath) {
        internalLock.readLock().lock();
        try {
            LockInfo info = locks.get(lockPath);
            if (info != null && info.isExpired()) {
                return null;
            }
            return info;
        } finally {
            internalLock.readLock().unlock();
        }
    }

    /**
     * Returns the total number of active (non-expired) locks.
     */
    public int getActiveLockCount() {
        internalLock.readLock().lock();
        try {
            int count = 0;
            for (LockInfo info : locks.values()) {
                if (!info.isExpired()) count++;
            }
            return count;
        } finally {
            internalLock.readLock().unlock();
        }
    }

    /**
     * Removes expired locks from the store.
     */
    private void cleanupExpiredLocks() {
        internalLock.writeLock().lock();
        try {
            locks.entrySet().removeIf(entry -> entry.getValue().isExpired());
        } finally {
            internalLock.writeLock().unlock();
        }
    }

    /**
     * Shuts down the cleanup scheduler.
     */
    public void shutdown() {
        cleanupScheduler.shutdown();
        try {
            if (!cleanupScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                cleanupScheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            cleanupScheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Demonstrates the lock manager with concurrent acquisition attempts.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== Distributed LockManager Demo ===\n");
        LockManager manager = new LockManager();

        String lockPath = "/resource/database-write";
        Duration leaseDuration = Duration.ofSeconds(10);

        // Client 1 acquires the lock
        LockInfo lock1 = manager.acquireLock(lockPath, "client-A", leaseDuration);
        System.out.println("Client-A acquired: " + (lock1 != null));
        System.out.println("Lock info: " + manager.getLockInfo(lockPath));
        System.out.println("Is locked: " + manager.isLocked(lockPath));

        // Client 2 tries to acquire the same lock
        LockInfo lock2 = manager.acquireLock(lockPath, "client-B", leaseDuration);
        System.out.println("\nClient-B acquired: " + (lock2 != null));

        // Client 1 releases
        boolean released = manager.releaseLock(lockPath, "client-A");
        System.out.println("\nClient-A released: " + released);
        System.out.println("Is locked after release: " + manager.isLocked(lockPath));

        // Client 2 acquires after release
        LockInfo lock3 = manager.acquireLock(lockPath, "client-B", leaseDuration);
        System.out.println("Client-B acquired after release: " + (lock3 != null));

        // Concurrent test
        System.out.println("\n--- Concurrent Lock Test ---");
        String sharedPath = "/resource/shared";
        int[] successCount = {0};
        int[] failCount = {0};

        Thread[] threads = new Thread[10];
        for (int i = 0; i < threads.length; i++) {
            final String clientId = "thread-" + i;
            threads[i] = new Thread(() -> {
                LockInfo result = manager.acquireLock(sharedPath, clientId, Duration.ofSeconds(5));
                if (result != null) {
                    successCount[0]++;
                } else {
                    failCount[0]++;
                }
            });
        }

        for (Thread t : threads) t.start();
        for (Thread t : threads) t.join();

        System.out.printf("Concurrent attempts: %d acquired, %d rejected%n",
                successCount[0], failCount[0]);
        System.out.println("Active locks: " + manager.getActiveLockCount());

        manager.shutdown();
        System.out.println("\nLock manager shut down.");
    }
}
