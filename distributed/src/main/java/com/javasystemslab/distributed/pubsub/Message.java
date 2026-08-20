package com.javasystemslab.distributed.pubsub;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable message in the pub-sub system.
 * Each message has a unique ID, topic, payload, timestamp, and optional headers.
 */
public final class Message {

    private final UUID messageId;
    private final String topic;
    private final String payload;
    private final LocalDateTime timestamp;
    private final Map<String, String> headers;

    /**
     * Creates a new message with auto-generated UUID and current timestamp.
     *
     * @param topic   the topic this message belongs to
     * @param payload the message payload
     */
    public Message(String topic, String payload) {
        this(topic, payload, Map.of());
    }

    /**
     * Creates a new message with headers.
     *
     * @param topic   the topic this message belongs to
     * @param payload the message payload
     * @param headers optional key-value metadata
     */
    public Message(String topic, String payload, Map<String, String> headers) {
        this.messageId = UUID.randomUUID();
        this.topic = topic;
        this.payload = payload;
        this.timestamp = LocalDateTime.now();
        this.headers = Map.copyOf(headers);
    }

    /**
     * Creates a message with explicit timestamp (for testing/replay).
     *
     * @param messageId the message UUID
     * @param topic     the topic
     * @param payload   the payload
     * @param timestamp the timestamp
     * @param headers   the headers
     */
    public Message(UUID messageId, String topic, String payload,
                   LocalDateTime timestamp, Map<String, String> headers) {
        this.messageId = messageId;
        this.topic = topic;
        this.payload = payload;
        this.timestamp = timestamp;
        this.headers = Map.copyOf(headers);
    }

    /**
     * Returns the unique message identifier.
     */
    public UUID getMessageId() {
        return messageId;
    }

    /**
     * Returns the topic this message belongs to.
     */
    public String getTopic() {
        return topic;
    }

    /**
     * Returns the message payload.
     */
    public String getPayload() {
        return payload;
    }

    /**
     * Returns the timestamp when the message was created.
     */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * Returns an unmodifiable view of the message headers.
     */
    public Map<String, String> getHeaders() {
        return headers;
    }

    /**
     * Returns a specific header value, or null if not present.
     *
     * @param key the header key
     * @return the header value
     */
    public String getHeader(String key) {
        return headers.get(key);
    }

    @Override
    public String toString() {
        return String.format("Message{id=%s, topic='%s', payload='%s', time=%s, headers=%s}",
                messageId.toString().substring(0, 8), topic,
                payload.length() > 30 ? payload.substring(0, 30) + "..." : payload,
                timestamp, headers);
    }
}
