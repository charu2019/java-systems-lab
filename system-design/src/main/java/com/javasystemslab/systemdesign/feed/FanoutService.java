package com.javasystemslab.systemdesign.feed;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implements fanout-on-write and fanout-on-read strategies for social feed distribution.
 * <p>
 * <b>Fanout-on-Write:</b> When a post is created, it is immediately pushed to all followers' feeds.
 * Best for read-heavy workloads with fewer followers per user.
 * <p>
 * <b>Fanout-on-Read:</b> When a user's feed is requested, posts from followed users are pulled
 * and merged. Best for write-heavy workloads or users with many followers (celebrities).
 */
public class FanoutService {

    /** Maps user ID to their personalized feed. */
    private final ConcurrentHashMap<String, UserFeed> userFeeds;

    /** Maps user ID to the set of user IDs they follow. */
    private final ConcurrentHashMap<String, Set<String>> followGraph;

    /** Maps user ID to the set of user IDs that follow them (followers). */
    private final ConcurrentHashMap<String, Set<String>> followersGraph;

    /**
     * Creates a new FanoutService.
     */
    public FanoutService() {
        this.userFeeds = new ConcurrentHashMap<>();
        this.followGraph = new ConcurrentHashMap<>();
        this.followersGraph = new ConcurrentHashMap<>();
    }

    /**
     * Registers a user in the fanout system.
     *
     * @param userId the user ID to register
     */
    public void registerUser(String userId) {
        userFeeds.putIfAbsent(userId, new UserFeed(userId));
        followGraph.putIfAbsent(userId, ConcurrentHashMap.newKeySet());
        followersGraph.putIfAbsent(userId, ConcurrentHashMap.newKeySet());
    }

    /**
     * Executes fanout-on-write: pushes a new post to all followers' feeds.
     *
     * @param post       the new post to distribute
     * @param followerIds the set of follower user IDs to receive the post
     * @return the number of followers who received the post
     */
    public int fanoutOnWrite(FeedPost post, Set<String> followerIds) {
        Objects.requireNonNull(post, "Post must not be null");
        Objects.requireNonNull(followerIds, "Follower IDs must not be null");

        int count = 0;
        for (String followerId : followerIds) {
            UserFeed feed = userFeeds.computeIfAbsent(followerId, UserFeed::new);
            feed.addPost(post);
            count++;
        }

        System.out.printf("[FanoutService] Fanout-on-write: post %s pushed to %d followers%n",
                post.postId().toString().substring(0, 8), count);
        return count;
    }

    /**
     * Executes fanout-on-read: pulls posts from followed users and merges into a paginated feed.
     *
     * @param userId    the user requesting their feed
     * @param page      the page number (0-indexed)
     * @param pageSize  the number of posts per page
     * @return list of posts for the requested page
     */
    public List<FeedPost> fanoutOnRead(String userId, int page, int pageSize) {
        Set<String> following = followGraph.getOrDefault(userId, Collections.emptySet());

        var allPosts = new ArrayList<FeedPost>();

        // Add posts from the user's own feed (fanout-on-write results)
        UserFeed userFeed = userFeeds.get(userId);
        if (userFeed != null) {
            allPosts.addAll(userFeed.getAllPosts());
        }

        // Pull posts from followed users' recent activity
        for (String followedUserId : following) {
            UserFeed followedFeed = userFeeds.get(followedUserId);
            if (followedFeed != null) {
                followedFeed.getAllPosts().stream()
                        .filter(p -> p.authorId().equals(followedUserId))
                        .forEach(allPosts::add);
            }
        }

        // Sort by creation time (newest first) and paginate
        allPosts.sort(Comparator.comparing(FeedPost::createdAt).reversed());

        int start = page * pageSize;
        if (start >= allPosts.size()) {
            return Collections.emptyList();
        }
        int end = Math.min(start + pageSize, allPosts.size());
        return List.copyOf(allPosts.subList(start, end));
    }

    /**
     * Executes fanout-on-read with default page size of 10.
     */
    public List<FeedPost> fanoutOnRead(String userId, int page) {
        return fanoutOnRead(userId, page, 10);
    }

    /**
     * Records a follow relationship.
     *
     * @param followerId  the user who follows
     * @param followeeId  the user being followed
     */
    public void addFollowRelationship(String followerId, String followeeId) {
        followGraph
                .computeIfAbsent(followerId, k -> ConcurrentHashMap.newKeySet())
                .add(followeeId);
        followersGraph
                .computeIfAbsent(followeeId, k -> ConcurrentHashMap.newKeySet())
                .add(followerId);
        System.out.printf("[FanoutService] %s now follows %s%n", followerId, followeeId);
    }

    /**
     * Removes a follow relationship.
     *
     * @param followerId  the user who unfollows
     * @param followeeId  the user being unfollowed
     */
    public void removeFollowRelationship(String followerId, String followeeId) {
        Set<String> following = followGraph.get(followerId);
        if (following != null) {
            following.remove(followeeId);
        }
        Set<String> followers = followersGraph.get(followeeId);
        if (followers != null) {
            followers.remove(followerId);
        }
        System.out.printf("[FanoutService] %s unfollowed %s%n", followerId, followeeId);
    }

    /**
     * Returns the set of users that the given user follows.
     *
     * @param userId the user ID
     * @return unmodifiable set of followed user IDs
     */
    public Set<String> getFollowing(String userId) {
        return Collections.unmodifiableSet(
                followGraph.getOrDefault(userId, Collections.emptySet()));
    }

    /**
     * Returns the set of followers for the given user.
     *
     * @param userId the user ID
     * @return unmodifiable set of follower user IDs
     */
    public Set<String> getFollowers(String userId) {
        return Collections.unmodifiableSet(
                followersGraph.getOrDefault(userId, Collections.emptySet()));
    }

    /**
     * Returns the user's feed object.
     *
     * @param userId the user ID
     * @return the UserFeed, or empty if not registered
     */
    public Optional<UserFeed> getUserFeed(String userId) {
        return Optional.ofNullable(userFeeds.get(userId));
    }

    /**
     * Returns the total number of registered users.
     */
    public int getRegisteredUserCount() {
        return userFeeds.size();
    }

    public static void main(String[] args) {
        System.out.println("=== FanoutService Demo ===\n");

        var fanout = new FanoutService();

        // Register users
        System.out.println("--- Registering Users ---");
        String alice = "user-alice", bob = "user-bob", carol = "user-carol",
                dave = "user-dave", eve = "user-eve";
        fanout.registerUser(alice);
        fanout.registerUser(bob);
        fanout.registerUser(carol);
        fanout.registerUser(dave);
        fanout.registerUser(eve);
        System.out.printf("  Registered %d users%n%n", fanout.getRegisteredUserCount());

        // Set up follow relationships
        System.out.println("--- Setting Up Follow Graph ---");
        fanout.addFollowRelationship(bob, alice);    // bob follows alice
        fanout.addFollowRelationship(carol, alice);  // carol follows alice
        fanout.addFollowRelationship(dave, alice);   // dave follows alice
        fanout.addFollowRelationship(alice, bob);    // alice follows bob
        fanout.addFollowRelationship(eve, bob);      // eve follows bob
        fanout.addFollowRelationship(eve, carol);    // eve follows carol
        System.out.println();

        System.out.printf("  Alice's followers: %s%n", fanout.getFollowers(alice));
        System.out.printf("  Alice's following: %s%n", fanout.getFollowing(alice));
        System.out.printf("  Bob's followers:   %s%n", fanout.getFollowers(bob));
        System.out.printf("  Eve's following:   %s%n", fanout.getFollowing(eve));

        // Fanout-on-Write: Alice creates a post
        System.out.println("\n--- Fanout-on-Write: Alice Posts ---");
        var alicePost = new FeedPost(alice, "Excited to announce our new Java concurrency workshop!");
        Set<String> aliceFollowers = fanout.getFollowers(alice);
        fanout.fanoutOnWrite(alicePost, aliceFollowers);

        // Fanout-on-Write: Bob creates a post
        System.out.println("\n--- Fanout-on-Write: Bob Posts ---");
        var bobPost = new FeedPost(bob, "Just finished reading 'Effective Java'. Highly recommend!");
        Set<String> bobFollowers = fanout.getFollowers(bob);
        fanout.fanoutOnWrite(bobPost, bobFollowers);

        // Fanout-on-Read: Eve reads her feed
        System.out.println("\n--- Fanout-on-Read: Eve's Feed ---");
        List<FeedPost> eveFeed = fanout.fanoutOnRead(eve, 0, 10);
        System.out.printf("  Eve sees %d posts:%n", eveFeed.size());
        eveFeed.forEach(p -> System.out.printf("    [%s] %s: %s%n",
                p.createdAt(), p.authorId(), p.content()));

        // Fanout-on-Read: Carol reads her feed
        System.out.println("\n--- Fanout-on-Read: Carol's Feed ---");
        List<FeedPost> carolFeed = fanout.fanoutOnRead(carol, 0, 10);
        System.out.printf("  Carol sees %d posts:%n", carolFeed.size());
        carolFeed.forEach(p -> System.out.printf("    [%s] %s: %s%n",
                p.createdAt(), p.authorId(), p.content()));

        // Unfollow
        System.out.println("\n--- Unfollow: Dave unfollows Alice ---");
        fanout.removeFollowRelationship(dave, alice);
        System.out.printf("  Dave's following: %s%n", fanout.getFollowing(dave));

        // Dave's feed after unfollow
        System.out.println("\n--- Dave's Feed After Unfollow ---");
        List<FeedPost> daveFeed = fanout.fanoutOnRead(dave, 0, 10);
        System.out.printf("  Dave sees %d posts (should not include future Alice posts)%n", daveFeed.size());
    }
}
