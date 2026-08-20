package com.javasystemslab.distributed.pubsub;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * In-memory message broker managing topics, subscribers, and asynchronous message delivery.
 * Uses ConcurrentHashMap for topic storage and an ExecutorService for async delivery.
 */
public class MessageBroker {

    private final ConcurrentHashMap<String, Topic> topics;
    private final ExecutorService executorService;
    private volatile boolean running;

    /**
     * Creates a message broker with a fixed thread pool for async delivery.
     *
     * @param poolSize the number of threads in the delivery pool
     */
    public MessageBroker(int poolSize) {
        this.topics = new ConcurrentHashMap<>();
        this.executorService = Executors.newFixedThreadPool(poolSize, r -> {
            Thread t = new Thread(r, "broker-delivery");
            t.setDaemon(true);
            return t;
        });
        this.running = true;
    }

    /**
     * Creates a new topic with the given name.
     *
     * @param topicName the topic name
     * @return true if the topic was created, false if it already exists
     */
    public boolean createTopic(String topicName) {
        Topic topic = new Topic(topicName);
        return topics.putIfAbsent(topicName, topic) == null;
    }

    /**
     * Deletes a topic and removes all its subscribers.
     *
     * @param topicName the topic name
     * @return true if the topic existed and was removed
     */
    public boolean deleteTopic(String topicName) {
        return topics.remove(topicName) != null;
    }

    /**
     * Publishes a message to the specified topic asynchronously.
     *
     * @param topicName the topic name
     * @param message   the message to publish
     * @throws IllegalArgumentException if the topic does not exist
     */
    public void publish(String topicName, Message message) {
        Topic topic = topics.get(topicName);
        if (topic == null) {
            throw new IllegalArgumentException("Topic '" + topicName + "' does not exist");
        }
        executorService.submit(() -> topic.publish(message));
    }

    /**
     * Synchronously publishes a message to the specified topic.
     *
     * @param topicName the topic name
     * @param message   the message to publish
     */
    public void publishSync(String topicName, Message message) {
        Topic topic = topics.get(topicName);
        if (topic == null) {
            throw new IllegalArgumentException("Topic '" + topicName + "' does not exist");
        }
        topic.publish(message);
    }

    /**
     * Subscribes a subscriber to the specified topic.
     *
     * @param topicName  the topic name
     * @param subscriber the subscriber
     * @throws IllegalArgumentException if the topic does not exist
     */
    public void subscribe(String topicName, Subscriber subscriber) {
        Topic topic = topics.get(topicName);
        if (topic == null) {
            throw new IllegalArgumentException("Topic '" + topicName + "' does not exist");
        }
        topic.subscribe(subscriber);
    }

    /**
     * Unsubscribes a subscriber from the specified topic.
     *
     * @param topicName  the topic name
     * @param subscriber the subscriber
     * @return true if the subscriber was removed
     */
    public boolean unsubscribe(String topicName, Subscriber subscriber) {
        Topic topic = topics.get(topicName);
        if (topic == null) return false;
        return topic.unsubscribe(subscriber);
    }

    /**
     * Returns an unmodifiable set of all topic names.
     */
    public Set<String> getTopics() {
        return Set.copyOf(topics.keySet());
    }

    /**
     * Returns the topic object for the given name, or null.
     *
     * @param topicName the topic name
     * @return the Topic, or null
     */
    public Topic getTopic(String topicName) {
        return topics.get(topicName);
    }

    /**
     * Returns the total number of topics.
     */
    public int getTopicCount() {
        return topics.size();
    }

    /**
     * Shuts down the broker and its executor service.
     */
    public void shutdown() {
        running = false;
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Demonstrates the pub-sub message broker.
     */
    public static void main(String[] args) throws InterruptedException {
        System.out.println("=== MessageBroker Pub-Sub Demo ===\n");

        MessageBroker broker = new MessageBroker(4);

        // Create topics
        broker.createTopic("orders");
        broker.createTopic("notifications");
        broker.createTopic("metrics");
        System.out.println("Topics created: " + broker.getTopics());

        // Create subscribers as anonymous implementations
        Subscriber orderLogger = new Subscriber() {
            @Override
            public void onMessage(Message message) {
                System.out.printf("  [OrderLogger] %s: %s%n", message.getTopic(), message.getPayload());
            }
            @Override
            public String getSubscriberId() { return "order-logger"; }
            @Override
            public Set<String> getTopics() { return Set.of("orders"); }
        };

        Subscriber dashboardMetrics = new Subscriber() {
            @Override
            public void onMessage(Message message) {
                System.out.printf("  [Dashboard] %s: %s%n", message.getTopic(), message.getPayload());
            }
            @Override
            public String getSubscriberId() { return "dashboard"; }
            @Override
            public Set<String> getTopics() { return Set.of("orders", "metrics"); }
        };

        Subscriber smsNotifier = new Subscriber() {
            @Override
            public void onMessage(Message message) {
                System.out.printf("  [SMS] %s: %s%n", message.getTopic(), message.getPayload());
            }
            @Override
            public String getSubscriberId() { return "sms-notifier"; }
            @Override
            public Set<String> getTopics() { return Set.of("notifications"); }
        };

        // Subscribe
        broker.subscribe("orders", orderLogger);
        broker.subscribe("orders", dashboardMetrics);
        broker.subscribe("notifications", smsNotifier);
        broker.subscribe("metrics", dashboardMetrics);

        System.out.println("\n--- Publishing Messages (sync) ---");
        broker.publishSync("orders",
                new Message("orders", "ORDER-001: Widget x10 placed"));
        broker.publishSync("orders",
                new Message("orders", "ORDER-002: Gadget x5 placed"));
        broker.publishSync("notifications",
                new Message("notifications", "User 1001 logged in from new device"));
        broker.publishSync("metrics",
                new Message("metrics", "cpu-usage: 73%"));

        System.out.println("\n--- Publishing Messages (async) ---");
        for (int i = 0; i < 3; i++) {
            broker.publish("orders",
                    new Message("orders", "ASYNC-ORDER-" + i + ": Item x" + (i + 1)));
        }
        Thread.sleep(500); // Allow async delivery

        System.out.println("\n--- Topic Stats ---");
        for (String topicName : broker.getTopics()) {
            Topic topic = broker.getTopic(topicName);
            System.out.printf("  %s%n", topic);
        }

        System.out.println("\n--- Unsubscribe & Publish ---");
        broker.unsubscribe("orders", orderLogger);
        broker.publishSync("orders",
                new Message("orders", "ORDER-003: Only dashboard should see this"));
        Thread.sleep(200);

        broker.shutdown();
        System.out.println("\nBroker shut down.");
    }
}
