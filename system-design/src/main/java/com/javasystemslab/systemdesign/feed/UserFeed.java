package com.javasystemslab.systemdesign.feed;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents a user's personalized feed containing posts from followed users.
 * Uses CopyOnWriteArrayList for thread-safe iteration during reads.
 */
public final class UserFeed {

    private final String userId;
    private final CopyOnWriteArrayList<FeedPost> posts;
    private volatile LocalDateTime lastUpdated;

    /**
     * Creates a new empty UserFeed.
     *
     * @param userId the owner's user ID
     */
    public UserFeed(String userId) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.posts = new CopyOnWriteArrayList<>();
        this.lastUpdated = LocalDateTime.now();
    }

    /** Returns the user ID. */
    public String userId() { return userId; }

    /** Returns the last update timestamp. */
    public LocalDateTime lastUpdated() { return lastUpdated; }

    /**
     * Returns the number of posts in this feed.
     */
    public int size() {
        return posts.size();
    }

    /**
     * Adds a post to the feed.
     * Maintains chronological order (newest at the end).
     *
     * @param post the post to add
     */
    public void addPost(FeedPost post) {
        Objects.requireNonNull(post, "Post must not be null");
        posts.add(post);
        lastUpdated = LocalDateTime.now();
    }

    /**
     * Adds multiple posts to the feed.
     *
     * @param newPosts the posts to add
     */
    public void addPosts(Collection<FeedPost> newPosts) {
        if (newPosts == null || newPosts.isEmpty()) return;
        posts.addAll(newPosts);
        lastUpdated = LocalDateTime.now();
    }

    /**
     * Removes a post from the feed by its ID.
     *
     * @param postId the post ID to remove
     * @return true if the post was found and removed
     */
    public boolean removePost(UUID postId) {
        boolean removed = posts.removeIf(p -> p.postId().equals(postId));
        if (removed) {
            lastUpdated = LocalDateTime.now();
        }
        return removed;
    }

    /**
     * Checks if a specific post is in this feed.
     *
     * @param postId the post ID to check
     * @return true if the post exists in this feed
     */
    public boolean containsPost(UUID postId) {
        return posts.stream().anyMatch(p -> p.postId().equals(postId));
    }

    /**
     * Returns the latest N posts from the feed, ordered by creation time (newest first).
     *
     * @param count maximum number of posts to return
     * @return unmodifiable list of the latest posts
     * @throws IllegalArgumentException if count is negative
     */
    public List<FeedPost> getLatestPosts(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Count must not be negative: " + count);
        }
        return posts.stream()
                .sorted(Comparator.comparing(FeedPost::createdAt).reversed())
                .limit(count)
                .toList();
    }

    /**
     * Returns all posts in the feed, ordered by creation time (newest first).
     *
     * @return unmodifiable list of all posts
     */
    public List<FeedPost> getAllPosts() {
        return posts.stream()
                .sorted(Comparator.comparing(FeedPost::createdAt).reversed())
                .toList();
    }

    /**
     * Returns posts in a page, ordered by creation time (newest first).
     *
     * @param page     the page number (0-indexed)
     * @param pageSize the number of posts per page
     * @return unmodifiable list of posts for the requested page
     */
    public List<FeedPost> getPostsPaginated(int page, int pageSize) {
        if (page < 0 || pageSize <= 0) {
            throw new IllegalArgumentException(
                    "Invalid pagination parameters: page=%d, pageSize=%d".formatted(page, pageSize));
        }
        return posts.stream()
                .sorted(Comparator.comparing(FeedPost::createdAt).reversed())
                .skip((long) page * pageSize)
                .limit(pageSize)
                .toList();
    }

    /**
     * Removes all posts from this feed.
     */
    public void clear() {
        posts.clear();
        lastUpdated = LocalDateTime.now();
    }

    /**
     * Checks if the feed is empty.
     *
     * @return true if there are no posts
     */
    public boolean isEmpty() {
        return posts.isEmpty();
    }

    @Override
    public String toString() {
        return "UserFeed{userId='%s', posts=%d, lastUpdated=%s}"
                .formatted(userId, posts.size(), lastUpdated);
    }

    public static void main(String[] args) {
        System.out.println("=== UserFeed Demo ===\n");

        var feed = new UserFeed("user-alice");
        System.out.println("Created feed: " + feed);

        // Add posts
        System.out.println("\n--- Adding Posts ---");
        var post1 = new FeedPost("user-bob", "First post from Bob!");
        var post2 = new FeedPost("user-carol", "Carol's amazing photo", List.of("https://example.com/photo.jpg"));
        var post3 = new FeedPost("user-dave", "Dave's thoughts on Java 21");
        var post4 = new FeedPost("user-eve", "Eve's recipe for success");
        var post5 = new FeedPost("user-frank", "Frank's travel diary");

        feed.addPost(post1);
        feed.addPost(post2);
        feed.addPost(post3);
        feed.addPost(post4);
        feed.addPost(post5);

        System.out.println("Feed: " + feed);
        System.out.printf("  Contains post1: %b%n", feed.containsPost(post1.postId()));

        // Get latest posts
        System.out.println("\n--- Latest 3 Posts ---");
        feed.getLatestPosts(3).forEach(p ->
                System.out.printf("  [%s] %s: %s%n", p.createdAt(), p.authorId(), p.content()));

        // Pagination
        System.out.println("\n--- Pagination (2 posts per page) ---");
        for (int page = 0; page < 3; page++) {
            List<FeedPost> pagePosts = feed.getPostsPaginated(page, 2);
            System.out.printf("  Page %d: %d posts%n", page, pagePosts.size());
            pagePosts.forEach(p -> System.out.printf("    - %s: %s%n", p.authorId(), p.content()));
        }

        // Remove a post
        System.out.println("\n--- Remove Post ---");
        feed.removePost(post2.postId());
        System.out.printf("  Removed post2. Feed size: %d%n", feed.size());

        // Add multiple posts
        System.out.println("\n--- Add Multiple Posts ---");
        var morePosts = List.of(
                new FeedPost("user-grace", "Grace's tutorial"),
                new FeedPost("user-henry", "Henry's update")
        );
        feed.addPosts(morePosts);
        System.out.printf("  After adding batch: %d posts%n", feed.size());

        // Clear
        System.out.println("\n--- Clear Feed ---");
        feed.clear();
        System.out.printf("  After clear: %d posts, empty: %b%n", feed.size(), feed.isEmpty());

        // Thread safety test
        System.out.println("\n--- Thread Safety Test ---");
        var threadFeed = new UserFeed("user-test");
        var executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var latch = new java.util.concurrent.CountDownLatch(500);
            for (int i = 0; i < 500; i++) {
                final int idx = i;
                executor.submit(() -> {
                    try {
                        threadFeed.addPost(new FeedPost("user-" + idx, "Post " + idx));
                    } finally {
                        latch.countDown();
                    }
                });
            }
            latch.await();
            System.out.printf("  Posts after 500 concurrent adds: %d%n", threadFeed.size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }
    }
}
