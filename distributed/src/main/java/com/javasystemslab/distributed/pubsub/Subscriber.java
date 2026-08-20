package com.javasystemslab.distributed.pubsub;

import java.util.Set;

/**
 * Interface for message subscribers in the pub-sub system.
 * Implementations receive messages via the {@link #onMessage(Message)} callback.
 */
public interface Subscriber {

    /**
     * Called when a message is delivered to this subscriber.
     *
     * @param message the received message
     */
    void onMessage(Message message);

    /**
     * Returns the unique identifier for this subscriber.
     *
     * @return the subscriber ID
     */
    String getSubscriberId();

    /**
     * Returns the set of topics this subscriber is interested in.
     *
     * @return an unmodifiable set of topic names
     */
    Set<String> getTopics();
}
