package com.javasystemslab.distributed.distributedlock;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;

/**
 * Higher-level abstraction over LockManager that implements the standard {@link Lock} interface.
 * Provides lock(), tryLock(), unlock(), and isHeld() operations using a LockManager backend.
 */
public class DistributedLock implements Lock {

    private final LockManager lockManager;
    private final String lockPath;
    private final String clientId;
    private final Duration leaseDuration;
    private volatile LockInfo currentLock;

    /**
     * Creates a distributed lock for the given path and client.
     *
     * @param lockManager   the backing lock manager
     * @param lockPath      the resource path to lock
     * @param clientId      the client identifier
     * @param leaseDuration the lease duration for acquired locks
     */
    public DistributedLock(LockManager lockManager, String lockPath,
                           String clientId, Duration leaseDuration) {
        this.lockManager = lockManager;
        this.lockPath = lockPath;
        this.clientId = clientId;
        this.leaseDuration = leaseDuration;
    }

    /**
     * Acquires the lock, blocking until it is available.
     * Polls every 50ms to check if the lock can be acquired.
     */
    @Override
    public void lock() {
        while (true) {
            LockInfo acquired = lockManager.acquireLock(lockPath, clientId, leaseDuration);
            if (acquired != null) {
                this.currentLock = acquired;
                return;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Interrupted while waiting for lock", e);
            }
        }
    }

    /**
     * Acquires the lock, blocking until it is available or the thread is interrupted.
     *
     * @throws InterruptedException if interrupted while waiting
     */
    @Override
    public void lockInterruptibly() throws InterruptedException {
        while (!Thread.currentThread().isInterrupted()) {
            LockInfo acquired = lockManager.acquireLock(lockPath, clientId, leaseDuration);
            if (acquired != null) {
                this.currentLock = acquired;
                return;
            }
            Thread.sleep(50);
        }
        throw new InterruptedException("Thread interrupted while waiting for lock");
    }

    /**
     * Attempts to acquire the lock, waiting up to the specified timeout.
     *
     * @param timeout the maximum time to wait
     * @param unit    the time unit
     * @return true if the lock was acquired
     * @throws InterruptedException if interrupted while waiting
     */
    @Override
    public boolean tryLock(long timeout, TimeUnit unit) throws InterruptedException {
        long deadline = System.nanoTime() + unit.toNanos(timeout);
        while (System.nanoTime() < deadline) {
            LockInfo acquired = lockManager.acquireLock(lockPath, clientId, leaseDuration);
            if (acquired != null) {
                this.currentLock = acquired;
                return true;
            }
            Thread.sleep(50);
        }
        return false;
    }

    /**
     * Attempts to acquire the lock immediately without waiting.
     *
     * @return true if the lock was acquired
     */
    @Override
    public boolean tryLock() {
        LockInfo acquired = lockManager.acquireLock(lockPath, clientId, leaseDuration);
        if (acquired != null) {
            this.currentLock = acquired;
            return true;
        }
        return false;
    }

    /**
     * Releases the lock held by this client.
     */
    @Override
    public void unlock() {
        lockManager.releaseLock(lockPath, clientId);
        this.currentLock = null;
    }

    /**
     * Returns whether this client currently holds the lock.
     *
     * @return true if held and not expired
     */
    public boolean isHeld() {
        if (currentLock == null) return false;
        return !currentLock.isExpired();
    }

    /**
     * Returns the current lock info, or null if not held.
     */
    public LockInfo getCurrentLockInfo() {
        return currentLock;
    }

    /**
     * Returns a new Condition instance bound to this lock.
     * Note: Conditions on distributed locks are simulated locally.
     */
    @Override
    public Condition newCondition() {
        throw new UnsupportedOperationException(
                "Conditions are not supported on distributed locks");
    }

    /**
     * Demonstrates DistributedLock usage with concurrent threads.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== DistributedLock Demo ===\n");

        LockManager manager = new LockManager();
        String resource = "/resource/payment";
        int threadCount = 5;

        Thread[] threads = new Thread[threadCount];
        for (int i = 0; i < threadCount; i++) {
            final int id = i;
            threads[i] = new Thread(() -> {
                DistributedLock lock = new DistributedLock(
                        manager, resource, "worker-" + id, Duration.ofSeconds(5));

                System.out.printf("[worker-%d] Trying to acquire lock...%n", id);
                lock.lock();
                try {
                    System.out.printf("[worker-%d] Lock acquired! Processing...%n", id);
                    Thread.sleep(200); // Simulate work
                    System.out.printf("[worker-%d] Work complete. isHeld=%b%n", id, lock.isHeld());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    lock.unlock();
                    System.out.printf("[worker-%d] Lock released.%n", id);
                }
            }, "worker-" + i);
        }

        for (Thread t : threads) t.start();
        for (Thread t : threads) t.join();

        System.out.println("\n--- TryLock with Timeout ---");
        DistributedLock lock1 = new DistributedLock(manager, resource, "timeout-client-1",
                Duration.ofSeconds(10));
        DistributedLock lock2 = new DistributedLock(manager, resource, "timeout-client-2",
                Duration.ofSeconds(10));

        lock1.lock();
        System.out.println("Client-1 locked: " + lock1.isHeld());

        boolean acquired = lock2.tryLock(2, TimeUnit.SECONDS);
        System.out.println("Client-2 tryLock(2s): " + acquired);

        lock1.unlock();
        acquired = lock2.tryLock(2, TimeUnit.SECONDS);
        System.out.println("Client-2 tryLock(2s) after release: " + acquired);
        lock2.unlock();

        manager.shutdown();
        System.out.println("\nDone.");
    }
}
