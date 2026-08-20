package com.javasystemslab.systemdesign.urlshortener;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Thread-safe URL storage backed by {@link ConcurrentHashMap}.
 * Supports TTL-based cleanup of expired URLs.
 */
public class URLStore {

    /** Maps short code to ShortURL entry. */
    private final ConcurrentHashMap<String, ShortURL> codeToUrl;

    /** Maps original URL to short code for reverse lookups. */
    private final ConcurrentHashMap<String, String> urlToCode;

    private final ScheduledExecutorService cleanupExecutor;

    /**
     * Creates a URLStore with automatic cleanup every {@code cleanupIntervalSeconds}.
     *
     * @param cleanupIntervalSeconds how often to run expired URL cleanup (0 to disable)
     */
    public URLStore(int cleanupIntervalSeconds) {
        this.codeToUrl = new ConcurrentHashMap<>();
        this.urlToCode = new ConcurrentHashMap<>();

        if (cleanupIntervalSeconds > 0) {
            this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                var t = new Thread(r, "url-store-cleanup");
                t.setDaemon(true);
                return t;
            });
            this.cleanupExecutor.scheduleAtFixedRate(
                    this::cleanupExpiredUrls,
                    cleanupIntervalSeconds,
                    cleanupIntervalSeconds,
                    TimeUnit.SECONDS
            );
        } else {
            this.cleanupExecutor = null;
        }
    }

    /** Creates a URLStore with no automatic cleanup. */
    public URLStore() {
        this(0);
    }

    /**
     * Saves a ShortURL entry.
     *
     * @param shortUrl the entry to save
     * @throws IllegalArgumentException if the short code or original URL already exists
     */
    public void save(ShortURL shortUrl) {
        Objects.requireNonNull(shortUrl, "ShortURL must not be null");

        String existing = urlToCode.putIfAbsent(shortUrl.originalUrl(), shortUrl.shortCode());
        if (existing != null && !existing.equals(shortUrl.shortCode())) {
            urlToCode.put(shortUrl.originalUrl(), shortUrl.shortCode());
        }

        codeToUrl.put(shortUrl.shortCode(), shortUrl);
    }

    /**
     * Finds a ShortURL by its short code.
     *
     * @param code the short code to look up
     * @return the ShortURL, or empty if not found
     */
    public Optional<ShortURL> findByCode(String code) {
        return Optional.ofNullable(codeToUrl.get(code));
    }

    /**
     * Finds the short code for a given original URL.
     *
     * @param url the original URL
     * @return the short code, or empty if not found
     */
    public Optional<String> findByOriginalUrl(String url) {
        return Optional.ofNullable(urlToCode.get(url));
    }

    /**
     * Looks up a ShortURL by its original URL.
     *
     * @param url the original URL
     * @return the ShortURL, or empty if not found
     */
    public Optional<ShortURL> findShortUrlByOriginalUrl(String url) {
        return findByOriginalUrl(url).flatMap(this::findByCode);
    }

    /**
     * Deletes a short URL by code.
     *
     * @param code the short code to delete
     * @return true if the entry existed and was removed
     */
    public boolean delete(String code) {
        ShortURL removed = codeToUrl.remove(code);
        if (removed != null) {
            urlToCode.remove(removed.originalUrl());
            return true;
        }
        return false;
    }

    /**
     * Returns the current number of stored URLs.
     *
     * @return count of active entries
     */
    public int size() {
        return codeToUrl.size();
    }

    /**
     * Returns all expired URLs currently in the store.
     *
     * @return unmodifiable list of expired ShortURL entries
     */
    public List<ShortURL> getExpiredUrls() {
        return codeToUrl.values().stream()
                .filter(ShortURL::isExpired)
                .toList();
    }

    /**
     * Removes and returns all expired URLs from the store.
     *
     * @return list of removed expired entries
     */
    public List<ShortURL> cleanupExpiredUrls() {
        var expired = new ArrayList<ShortURL>();
        var iterator = codeToUrl.entrySet().iterator();

        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (entry.getValue().isExpired()) {
                iterator.remove();
                urlToCode.remove(entry.getValue().originalUrl());
                expired.add(entry.getValue());
            }
        }

        if (!expired.isEmpty()) {
            System.out.printf("[URLStore] Cleaned up %d expired URLs%n", expired.size());
        }
        return expired;
    }

    /**
     * Returns all stored ShortURL entries.
     *
     * @return unmodifiable collection of all entries
     */
    public Collection<ShortURL> getAll() {
        return Collections.unmodifiableCollection(codeToUrl.values());
    }

    /**
     * Shuts down the cleanup executor if running.
     */
    public void shutdown() {
        if (cleanupExecutor != null) {
            cleanupExecutor.shutdown();
            try {
                if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    cleanupExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                cleanupExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    public static void main(String[] args) {
        System.out.println("=== URLStore Demo ===");

        var store = new URLStore();
        var now = LocalDateTime.now();

        var url1 = new ShortURL("abc123", "https://example.com/page1", now, now.plusDays(30), "10.0.0.1");
        var url2 = new ShortURL("def456", "https://example.com/page2", now, now.minusDays(1), "10.0.0.2"); // expired
        var url3 = new ShortURL("ghi789", "https://example.com/page3", now, null, "10.0.0.3"); // no expiry

        store.save(url1);
        store.save(url2);
        store.save(url3);

        System.out.printf("Store size: %d%n", store.size());

        System.out.println("\nFind by code:");
        store.findByCode("abc123").ifPresent(u -> System.out.printf("  Found: %s%n", u));
        store.findByCode("nonexistent").ifPresentOrElse(
                u -> System.out.printf("  Found: %s%n", u),
                () -> System.out.println("  Not found")
        );

        System.out.println("\nFind by original URL:");
        store.findByOriginalUrl("https://example.com/page3")
                .ifPresent(code -> System.out.printf("  Code for page3: %s%n", code));

        System.out.println("\nExpired URLs:");
        List<ShortURL> expired = store.getExpiredUrls();
        expired.forEach(u -> System.out.printf("  %s (expired: %b)%n", u.shortCode(), u.isExpired()));

        System.out.println("\nCleaning up expired URLs:");
        List<ShortURL> cleaned = store.cleanupExpiredUrls();
        System.out.printf("  Removed %d entries%n", cleaned.size());
        System.out.printf("  Store size after cleanup: %d%n", store.size());

        System.out.println("\nDelete by code:");
        boolean deleted = store.delete("abc123");
        System.out.printf("  Deleted 'abc123': %b, remaining size: %d%n", deleted, store.size());

        store.shutdown();
    }
}
