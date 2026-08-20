package com.javasystemslab.systemdesign.feed;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main news feed service orchestrating post creation, feed retrieval,
 * user following, likes, and comments.
 * <p>
 * Uses {@link FanoutService} for post distribution and maintains
 * the user follow graph.
 */
public class NewsFeedService {

    private final FanoutService fanoutService;
    private final ConcurrentHashMap<String, FeedPost> allPosts;

    /**
     * Creates a new NewsFeedService.
     */
    public NewsFeedService() {
        this.fanoutService = new FanoutService();
        this.allPosts = new ConcurrentHashMap<>();
    }

    /**
     * Creates a new post and fans it out to the author's followers.
     *
     * @param authorId the author's user ID
     * @param content  the post content
     * @return the created FeedPost
     */
    public FeedPost createPost(String authorId, String content) {
        return createPost(authorId, content, null);
    }

    /**
     * Creates a new post with media URLs and fans it out to the author's followers.
     *
     * @param authorId the author's user ID
     * @param content  the post content
     * @param mediaUrls optional media URLs
     * @return the created FeedPost
     */
    public FeedPost createPost(String authorId, String content, List<String> mediaUrls) {
        Objects.requireNonNull(authorId, "Author ID must not be null");
        Objects.requireNonNull(content, "Content must not be null");

        // Ensure author is registered
        fanoutService.registerUser(authorId);

        var post = new FeedPost(authorId, content, mediaUrls);
        allPosts.put(post.postId().toString(), post);

        // Fanout-on-write: push to all followers
        Set<String> followers = fanoutService.getFollowers(authorId);
        if (!followers.isEmpty()) {
            fanoutService.fanoutOnWrite(post, followers);
        }

        System.out.printf("[NewsFeedService] %s created post %s%n",
                authorId, post.postId().toString().substring(0, 8));
        return post;
    }

    /**
     * Retrieves a paginated feed for a user.
     * Uses fanout-on-read to merge posts from followed users.
     *
     * @param userId   the user requesting their feed
     * @param page     page number (0-indexed)
     * @param pageSize number of posts per page
     * @return list of FeedPost for the requested page
     */
    public List<FeedPost> getFeed(String userId, int page, int pageSize) {
        return fanoutService.fanoutOnRead(userId, page, pageSize);
    }

    /**
     * Retrieves the first page of a user's feed (10 posts per page).
     */
    public List<FeedPost> getFeed(String userId) {
        return getFeed(userId, 0, 10);
    }

    /**
     * Makes one user follow another.
     *
     * @param followerId  the user who wants to follow
     * @param followeeId  the user to be followed
     */
    public void followUser(String followerId, String followeeId) {
        Objects.requireNonNull(followerId, "Follower ID must not be null");
        Objects.requireNonNull(followeeId, "Followee ID must not be null");

        if (followerId.equals(followeeId)) {
            throw new IllegalArgumentException("Users cannot follow themselves");
        }

        fanoutService.registerUser(followerId);
        fanoutService.registerUser(followeeId);
        fanoutService.addFollowRelationship(followerId, followeeId);
    }

    /**
     * Makes one user unfollow another.
     *
     * @param followerId  the user who wants to unfollow
     * @param followeeId  the user to be unfollowed
     */
    public void unfollowUser(String followerId, String followeeId) {
        fanoutService.removeFollowRelationship(followerId, followeeId);
    }

    /**
     * Retrieves a specific post by ID.
     *
     * @param postId the post ID
     * @return the FeedPost, or empty if not found
     */
    public Optional<FeedPost> getPost(String postId) {
        return Optional.ofNullable(allPosts.get(postId));
    }

    /**
     * Likes a post.
     *
     * @param postId the post ID to like
     * @return the new like count
     * @throws NoSuchElementException if post not found
     */
    public int likePost(String postId) {
        FeedPost post = allPosts.get(postId);
        if (post == null) {
            throw new NoSuchElementException("Post not found: " + postId);
        }
        int newCount = post.incrementLikes();
        System.out.printf("[NewsFeedService] Post %s liked (total: %d)%n",
                postId.substring(0, Math.min(8, postId.length())), newCount);
        return newCount;
    }

    /**
     * Adds a comment to a post.
     *
     * @param postId   the post ID to comment on
     * @param authorId the commenter's user ID
     * @param content  the comment text
     * @return the created Comment
     * @throws NoSuchElementException if post not found
     */
    public FeedPost.Comment addComment(String postId, String authorId, String content) {
        FeedPost post = allPosts.get(postId);
        if (post == null) {
            throw new NoSuchElementException("Post not found: " + postId);
        }
        FeedPost.Comment comment = post.addComment(authorId, content);
        System.out.printf("[NewsFeedService] %s commented on post %s%n",
                authorId, postId.substring(0, Math.min(8, postId.length())));
        return comment;
    }

    /**
     * Returns the follow graph for a user (who they follow).
     *
     * @param userId the user ID
     * @return unmodifiable set of followed user IDs
     */
    public Set<String> getFollowing(String userId) {
        return fanoutService.getFollowing(userId);
    }

    /**
     * Returns the followers of a user.
     *
     * @param userId the user ID
     * @return unmodifiable set of follower user IDs
     */
    public Set<String> getFollowers(String userId) {
        return fanoutService.getFollowers(userId);
    }

    /**
     * Returns the total number of posts in the system.
     */
    public int getTotalPostCount() {
        return allPosts.size();
    }

    public static void main(String[] args) {
        System.out.println("=== NewsFeedService Demo ===\n");

        var service = new NewsFeedService();

        // --- Register Users by Following ---
        System.out.println("--- Setting Up Users ---");
        String alice = "alice", bob = "bob", carol = "carol",
                dave = "dave", eve = "eve", frank = "frank";

        // Create follow relationships
        service.followUser(bob, alice);      // bob follows alice
        service.followUser(carol, alice);    // carol follows alice
        service.followUser(dave, alice);     // dave follows alice
        service.followUser(alice, bob);      // alice follows bob
        service.followUser(eve, bob);        // eve follows bob
        service.followUser(eve, carol);      // eve follows carol
        service.followUser(frank, alice);    // frank follows alice
        service.followUser(frank, bob);      // frank follows bob
        System.out.println();

        // --- Create Posts ---
        System.out.println("--- Creating Posts ---");
        var post1 = service.createPost(alice,
                "Just published my guide to Java virtual threads! #java #concurrency");
        var post2 = service.createPost(bob,
                "Hot take: records are the best feature in modern Java.");
        var post3 = service.createPost(carol,
                "Working on a new open-source project. Stay tuned!",
                List.of("https://example.com/preview.png"));
        var post4 = service.createPost(dave,
                "Great talk at JVMLS today about Project Loom.");

        System.out.printf("  Total posts: %d%n%n", service.getTotalPostCount());

        // --- Get Feeds ---
        System.out.println("--- Eve's Feed ---");
        List<FeedPost> eveFeed = service.getFeed(eve, 0, 10);
        System.out.printf("  Eve sees %d posts:%n", eveFeed.size());
        eveFeed.forEach(p -> System.out.printf("    [%s] %s: %s (likes: %d)%n",
                p.createdAt(), p.authorId(), p.content(), p.likes()));

        System.out.println("\n--- Frank's Feed ---");
        List<FeedPost> frankFeed = service.getFeed(frank, 0, 10);
        System.out.printf("  Frank sees %d posts:%n", frankFeed.size());
        frankFeed.forEach(p -> System.out.printf("    [%s] %s: %s (likes: %d)%n",
                p.createdAt(), p.authorId(), p.content(), p.likes()));

        // --- Interactions ---
        System.out.println("\n--- Likes and Comments ---");
        service.likePost(post1.postId().toString());
        service.likePost(post1.postId().toString());
        service.likePost(post1.postId().toString());
        service.addComment(post1.postId().toString(), bob, "Great guide, Alice!");
        service.addComment(post1.postId().toString(), carol, "Very helpful, thanks!");

        service.likePost(post2.postId().toString());
        service.addComment(post2.postId().toString(), eve, "Couldn't agree more!");

        // --- Updated Feed ---
        System.out.println("\n--- Eve's Feed After Interactions ---");
        eveFeed = service.getFeed(eve, 0, 10);
        eveFeed.forEach(p -> System.out.printf("    [%s] %s: %s (likes: %d, comments: %d)%n",
                p.createdAt(), p.authorId(), p.content(), p.likes(), p.commentCount()));

        // --- Pagination ---
        System.out.println("\n--- Pagination: Frank's Feed (page 0, size 2) ---");
        List<FeedPost> page0 = service.getFeed(frank, 0, 2);
        page0.forEach(p -> System.out.printf("    %s: %s%n", p.authorId(), p.content()));

        List<FeedPost> page1 = service.getFeed(frank, 1, 2);
        System.out.println("\n--- Pagination: Frank's Feed (page 1, size 2) ---");
        page1.forEach(p -> System.out.printf("    %s: %s%n", p.authorId(), p.content()));

        // --- Unfollow ---
        System.out.println("\n--- Unfollow: Eve unfollows Bob ---");
        service.unfollowUser(eve, bob);
        System.out.printf("  Eve's following: %s%n", service.getFollowing(eve));

        eveFeed = service.getFeed(eve, 0, 10);
        System.out.printf("  Eve's feed now has %d posts%n", eveFeed.size());

        // --- Error Handling ---
        System.out.println("\n--- Error Handling ---");
        try {
            service.likePost("nonexistent-post-id");
        } catch (NoSuchElementException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        try {
            service.followUser(alice, alice);
        } catch (IllegalArgumentException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        // --- Stats ---
        System.out.println("\n--- System Stats ---");
        System.out.printf("  Total posts: %d%n", service.getTotalPostCount());
        System.out.printf("  Alice's followers: %s%n", service.getFollowers(alice));
        System.out.printf("  Bob's followers:   %s%n", service.getFollowers(bob));
        System.out.printf("  Eve's following:   %s%n", service.getFollowing(eve));
    }
}
