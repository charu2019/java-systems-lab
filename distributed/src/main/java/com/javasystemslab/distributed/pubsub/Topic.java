package com.javasystemslab.distributed.pubsub;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents a named topic in the pub-sub system.
 * Maintains a list of subscribers and an in-memory message queue.
 * Thread-safe using CopyOnWriteArrayList for subscribers and LinkedBlockingQueue for messages.
 */
public class Topic {

    private final String name;
    private final CopyOnWriteArrayList<Subscriber> subscribers;
    private final LinkedBlockingQueue<Message> messageQueue;
    private final AtomicInteger messageCount;

    /**
     * Creates a new topic with the given name and unbounded message queue.
     *
     * @param name the topic name
     */
    public Topic(String name) {
        this.name = name;
        this.subscribers = new CopyOnWriteArrayList<>();
        this.messageQueue = new LinkedBlockingQueue<>();
        this.messageCount = new AtomicInteger(0);
    }

    /**
     * Returns the topic name.
     */
    public String getName() {
        return name;
    }

    /**
     * Adds a subscriber to this topic.
     *
     * @param subscriber the subscriber to add
     */
    public void subscribe(Subscriber subscriber) {
        if (subscriber != null && !subscribers.contains(subscriber)) {
            subscribers.add(subscriber);
        }
    }

    /**
     * Removes a subscriber from this topic.
     *
     * @param subscriber the subscriber to remove
     * @return true if the subscriber was present and removed
     */
    public boolean unsubscribe(Subscriber subscriber) {
        return subscribers.remove(subscriber);
    }

    /**
     * Publishes a message to this topic.
     * The message is added to the queue and delivered to all current subscribers.
     *
     * @param message the message to publish
     */
    public void publish(Message message) {
        messageQueue.offer(message);
        messageCount.incrementAndGet();
        deliverToSubscribers(message);
    }

    /**
     * Delivers a message to all current subscribers.
     *
     * @param message the message to deliver
     */
    private void deliverToSubscribers(Message message) {
        for (Subscriber subscriber : subscribers) {
            try {
                subscriber.onMessage(message);
            } catch (Exception e) {
                System.err.printf("[Topic:%s] Error delivering to %s: %s%n",
                        name, subscriber.getSubscriberId(), e.getMessage());
            }
        }
    }

    /**
     * Returns the current number of subscribers.
     */
    public int getSubscriberCount() {
        return subscribers.size();
    }

    /**
     * Returns the total number of messages published to this topic.
     */
    public int getMessageCount() {
        return messageCount.get();
    }

    /**
     * Returns the number of messages currently in the queue.
     */
    public int getQueueSize() {
        return messageQueue.size();
    }

    /**
     * Polls a message from the queue (non-blocking).
     *
     * @return the next message, or null if the queue is empty
     */
    public Message pollMessage() {
        return messageQueue.poll();
    }

    /**
     * Returns an unmodifiable view of the current subscribers.
     */
    public List<Subscriber> getSubscribers() {
        return List.copyOf(subscribers);
    }

    @Override
    public String toString() {
        return String.format("Topic{name='%s', subscribers=%d, messages=%d, queued=%d}",
                name, subscribers.size(), messageCount.get(), messageQueue.size());
    }
}
