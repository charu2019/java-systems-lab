package com.javasystemslab.systemdesign.urlshortener;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Represents a shortened URL entry with metadata.
 * Click counting is thread-safe via {@link AtomicLong}.
 */
public final class ShortURL {

    private final String shortCode;
    private final String originalUrl;
    private final LocalDateTime createdAt;
    private final LocalDateTime expiryDate;
    private final AtomicLong clickCount;
    private final String creatorIp;

    /**
     * Creates a new ShortURL.
     *
     * @param shortCode   the unique short code
     * @param originalUrl the original destination URL
     * @param createdAt   creation timestamp
     * @param expiryDate  expiry timestamp (null means never expires)
     * @param creatorIp   IP address of the creator
     */
    public ShortURL(String shortCode, String originalUrl, LocalDateTime createdAt,
                    LocalDateTime expiryDate, String creatorIp) {
        this.shortCode = Objects.requireNonNull(shortCode, "shortCode");
        this.originalUrl = Objects.requireNonNull(originalUrl, "originalUrl");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiryDate = expiryDate;
        this.clickCount = new AtomicLong(0);
        this.creatorIp = creatorIp;
    }

    /**
     * Creates a ShortURL that never expires.
     */
    public ShortURL(String shortCode, String originalUrl, LocalDateTime createdAt, String creatorIp) {
        this(shortCode, originalUrl, createdAt, null, creatorIp);
    }

    /** Returns the short code. */
    public String shortCode() { return shortCode; }

    /** Returns the original URL. */
    public String originalUrl() { return originalUrl; }

    /** Returns the creation timestamp. */
    public LocalDateTime createdAt() { return createdAt; }

    /** Returns the expiry date, or null if it never expires. */
    public LocalDateTime expiryDate() { return expiryDate; }

    /** Returns the creator's IP address. */
    public String creatorIp() { return creatorIp; }

    /** Returns the current click count. */
    public long clickCount() { return clickCount.get(); }

    /**
     * Atomically increments the click counter by one.
     *
     * @return the new click count after increment
     */
    public long incrementClicks() {
        return clickCount.incrementAndGet();
    }

    /**
     * Atomically increments the click counter by the given amount.
     *
     * @param amount number of clicks to add
     * @return the new click count after increment
     */
    public long incrementClicks(long amount) {
        return clickCount.addAndGet(amount);
    }

    /**
     * Checks whether this short URL has expired.
     *
     * @return true if the expiry date is set and is in the past
     */
    public boolean isExpired() {
        return expiryDate != null && LocalDateTime.now().isAfter(expiryDate);
    }

    /**
     * Checks whether this short URL is still active (not expired).
     *
     * @return true if the URL has not expired
     */
    public boolean isActive() {
        return !isExpired();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ShortURL other)) return false;
        return shortCode.equals(other.shortCode);
    }

    @Override
    public int hashCode() {
        return shortCode.hashCode();
    }

    @Override
    public String toString() {
        return "ShortURL{code='%s', url='%s', clicks=%d, created=%s, expires=%s}"
                .formatted(shortCode, originalUrl, clickCount.get(), createdAt, expiryDate);
    }

    public static void main(String[] args) {
        System.out.println("=== ShortURL Demo ===");

        var now = LocalDateTime.now();
        var expiry = now.plusDays(7);

        var shortUrl = new ShortURL("abc123", "https://example.com/long/path", now, expiry, "192.168.1.1");
        var permanent = new ShortURL("xyz789", "https://example.com/permanent", now, null, "10.0.0.1");

        System.out.println("Short URL:     " + shortUrl);
        System.out.println("Permanent URL: " + permanent);

        System.out.println("\nShort URL expired?  " + shortUrl.isExpired());
        System.out.println("Permanent expired?  " + permanent.isExpired());

        System.out.println("\nSimulating clicks:");
        for (int i = 0; i < 5; i++) {
            System.out.printf("  Click %d -> total: %d%n", i + 1, shortUrl.incrementClicks());
        }

        System.out.println("\nBatch increment by 10:");
        System.out.printf("  Total after batch: %d%n", shortUrl.incrementClicks(10));

        System.out.println("\nIdentity test:");
        System.out.printf("  shortUrl == shortUrl: %b%n", shortUrl.equals(shortUrl));
        System.out.printf("  shortUrl == permanent: %b%n", shortUrl.equals(permanent));
    }
}
