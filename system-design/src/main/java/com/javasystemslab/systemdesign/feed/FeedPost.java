package com.javasystemslab.systemdesign.feed;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents a post in a social media feed.
 * Thread-safe like/comment counting via atomic types.
 */
public final class FeedPost {

    /** Represents a comment on a feed post. */
    public record Comment(
            String commentId,
            String authorId,
            String content,
            LocalDateTime createdAt
    ) {
        public Comment {
            Objects.requireNonNull(commentId, "commentId");
            Objects.requireNonNull(authorId, "authorId");
            Objects.requireNonNull(content, "content");
            Objects.requireNonNull(createdAt, "createdAt");
        }

        @Override
        public String toString() {
            return "Comment{id='%s', author='%s', content='%s'}"
                    .formatted(commentId.substring(0, Math.min(8, commentId.length())),
                            authorId, content.length() > 50
                                    ? content.substring(0, 50) + "..." : content);
        }
    }

    private final UUID postId;
    private final String authorId;
    private final String content;
    private final List<String> mediaUrls;
    private final AtomicInteger likes;
    private final List<Comment> comments;
    private final LocalDateTime createdAt;

    /**
     * Creates a new FeedPost.
     *
     * @param postId    unique post ID
     * @param authorId  the author's user ID
     * @param content   the post text content
     * @param mediaUrls optional media URLs (images, videos)
     */
    public FeedPost(UUID postId, String authorId, String content, List<String> mediaUrls) {
        this.postId = Objects.requireNonNull(postId, "postId");
        this.authorId = Objects.requireNonNull(authorId, "authorId");
        this.content = Objects.requireNonNull(content, "content");
        this.mediaUrls = mediaUrls != null ? List.copyOf(mediaUrls) : List.of();
        this.likes = new AtomicInteger(0);
        this.comments = Collections.synchronizedList(new ArrayList<>());
        this.createdAt = LocalDateTime.now();
    }

    /** Creates a FeedPost with a random UUID. */
    public FeedPost(String authorId, String content) {
        this(UUID.randomUUID(), authorId, content, null);
    }

    /** Creates a FeedPost with media URLs. */
    public FeedPost(String authorId, String content, List<String> mediaUrls) {
        this(UUID.randomUUID(), authorId, content, mediaUrls);
    }

    /** Returns the post ID. */
    public UUID postId() { return postId; }

    /** Returns the author's user ID. */
    public String authorId() { return authorId; }

    /** Returns the post content. */
    public String content() { return content; }

    /** Returns the media URLs (unmodifiable). */
    public List<String> mediaUrls() { return mediaUrls; }

    /** Returns the current like count. */
    public int likes() { return likes.get(); }

    /** Returns a snapshot of all comments. */
    public List<Comment> comments() { return List.copyOf(comments); }

    /** Returns the creation timestamp. */
    public LocalDateTime createdAt() { return createdAt; }

    /**
     * Atomically increments the like count.
     *
     * @return the new like count
     */
    public int incrementLikes() {
        return likes.incrementAndGet();
    }

    /**
     * Atomically decrements the like count (unlike).
     * The count will not go below zero.
     *
     * @return the new like count
     */
    public int decrementLikes() {
        int current;
        do {
            current = likes.get();
            if (current <= 0) return 0;
        } while (!likes.compareAndSet(current, current - 1));
        return current - 1;
    }

    /**
     * Adds a comment to this post.
     *
     * @param authorId the commenter's user ID
     * @param content  the comment text
     * @return the created Comment
     */
    public Comment addComment(String authorId, String content) {
        var comment = new Comment(
                UUID.randomUUID().toString(),
                authorId,
                content,
                LocalDateTime.now()
        );
        comments.add(comment);
        return comment;
    }

    /**
     * Removes a comment by its ID.
     *
     * @param commentId the comment ID to remove
     * @return true if the comment was found and removed
     */
    public boolean removeComment(String commentId) {
        return comments.removeIf(c -> c.commentId().equals(commentId));
    }

    /**
     * Returns the number of comments.
     */
    public int commentCount() {
        return comments.size();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeedPost other)) return false;
        return postId.equals(other.postId);
    }

    @Override
    public int hashCode() {
        return postId.hashCode();
    }

    @Override
    public String toString() {
        return "FeedPost{id=%s, author='%s', content='%s', likes=%d, comments=%d, created=%s}"
                .formatted(
                        postId.toString().substring(0, 8),
                        authorId,
                        content.length() > 40 ? content.substring(0, 40) + "..." : content,
                        likes.get(),
                        comments.size(),
                        createdAt);
    }

    public static void main(String[] args) {
        System.out.println("=== FeedPost Demo ===\n");

        var post = new FeedPost(
                UUID.randomUUID(),
                "user-alice",
                "Just published my new Java concurrency guide! Check it out.",
                List.of("https://example.com/image1.jpg", "https://example.com/video.mp4")
        );

        System.out.println("Created post: " + post);
        System.out.printf("  Media URLs: %d items%n", post.mediaUrls().size());

        // Likes
        System.out.println("\n--- Likes ---");
        for (int i = 0; i < 15; i++) {
            post.incrementLikes();
        }
        System.out.printf("  After 15 likes: %d%n", post.likes());

        post.decrementLikes();
        post.decrementLikes();
        System.out.printf("  After 2 unlikes: %d%n", post.likes());

        post.decrementLikes();
        post.decrementLikes();
        post.decrementLikes(); // won't go below 0
        System.out.printf("  After 3 more unlikes: %d%n", post.likes());

        // Comments
        System.out.println("\n--- Comments ---");
        var comment1 = post.addComment("user-bob", "Great article! Very helpful.");
        var comment2 = post.addComment("user-carol", "Looking forward to part 2!");
        var comment3 = post.addComment("user-dave", "The examples are really clear.");

        System.out.printf("  Total comments: %d%n", post.commentCount());
        post.comments().forEach(c -> System.out.printf("    %s%n", c));

        // Remove a comment
        post.removeComment(comment2.commentId());
        System.out.printf("  After removing comment: %d comments%n", post.commentCount());

        // Simple post without media
        System.out.println("\n--- Simple Post ---");
        var simplePost = new FeedPost("user-eve", "Hello world!");
        System.out.println("  " + simplePost);

        // Thread safety test
        System.out.println("\n--- Thread Safety Test ---");
        var threadSafePost = new FeedPost("user-frank", "Testing concurrency");
        var executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var latch = new java.util.concurrent.CountDownLatch(1000);
            for (int i = 0; i < 1000; i++) {
                executor.submit(() -> {
                    try {
                        threadSafePost.incrementLikes();
                        threadSafePost.addComment("user-x", "comment");
                    } finally {
                        latch.countDown();
                    }
                });
            }
            latch.await();
            System.out.printf("  Likes after 1000 increments: %d (expected: 1000)%n", threadSafePost.likes());
            System.out.printf("  Comments after 1000 adds: %d (expected: 1000)%n", threadSafePost.commentCount());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdown();
        }
    }
}
