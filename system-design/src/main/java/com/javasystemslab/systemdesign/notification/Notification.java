package com.javasystemslab.systemdesign.notification;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a notification instance with delivery tracking.
 * Each notification has a unique ID, target user, channel, and delivery status.
 */
public final class Notification {

    /** Delivery status of a notification. */
    public enum Status {
        /** Notification is queued and awaiting processing. */
        PENDING,
        /** Notification has been sent to the delivery channel. */
        SENT,
        /** Notification has been confirmed as delivered. */
        DELIVERED,
        /** Notification delivery failed. */
        FAILED
    }

    private final UUID notificationId;
    private final String userId;
    private final NotificationChannel channel;
    private final NotificationTemplate template;
    private final String renderedContent;
    private volatile Status status;
    private final LocalDateTime createdAt;
    private volatile LocalDateTime sentAt;
    private volatile LocalDateTime deliveredAt;
    private String failureReason;

    /**
     * Creates a new Notification.
     *
     * @param userId          the target user ID
     * @param channel         the delivery channel
     * @param template        the source template
     * @param renderedContent the fully rendered notification content
     */
    public Notification(String userId, NotificationChannel channel,
                        NotificationTemplate template, String renderedContent) {
        this.notificationId = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId, "userId");
        this.channel = Objects.requireNonNull(channel, "channel");
        this.template = Objects.requireNonNull(template, "template");
        this.renderedContent = Objects.requireNonNull(renderedContent, "renderedContent");
        this.status = Status.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    /** Returns the notification ID. */
    public UUID notificationId() { return notificationId; }

    /** Returns the target user ID. */
    public String userId() { return userId; }

    /** Returns the delivery channel. */
    public NotificationChannel channel() { return channel; }

    /** Returns the source template. */
    public NotificationTemplate template() { return template; }

    /** Returns the rendered content. */
    public String renderedContent() { return renderedContent; }

    /** Returns the current delivery status. */
    public Status status() { return status; }

    /** Returns the creation timestamp. */
    public LocalDateTime createdAt() { return createdAt; }

    /** Returns the send timestamp, or null if not yet sent. */
    public LocalDateTime sentAt() { return sentAt; }

    /** Returns the delivery confirmation timestamp, or null if not yet delivered. */
    public LocalDateTime deliveredAt() { return deliveredAt; }

    /** Returns the failure reason, or null if not failed. */
    public String failureReason() { return failureReason; }

    /**
     * Marks this notification as sent.
     *
     * @throws IllegalStateException if status is not PENDING
     */
    public void markSent() {
        if (status != Status.PENDING) {
            throw new IllegalStateException("Cannot mark as sent from status: " + status);
        }
        this.status = Status.SENT;
        this.sentAt = LocalDateTime.now();
    }

    /**
     * Marks this notification as delivered.
     *
     * @throws IllegalStateException if status is not SENT
     */
    public void markDelivered() {
        if (status != Status.SENT) {
            throw new IllegalStateException("Cannot mark as delivered from status: " + status);
        }
        this.status = Status.DELIVERED;
        this.deliveredAt = LocalDateTime.now();
    }

    /**
     * Marks this notification as failed.
     *
     * @param reason the failure reason
     */
    public void markFailed(String reason) {
        this.status = Status.FAILED;
        this.failureReason = reason;
    }

    /**
     * Checks if this notification was successfully delivered.
     *
     * @return true if status is DELIVERED
     */
    public boolean isDelivered() {
        return status == Status.DELIVERED;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Notification other)) return false;
        return notificationId.equals(other.notificationId);
    }

    @Override
    public int hashCode() {
        return notificationId.hashCode();
    }

    @Override
    public String toString() {
        return "Notification{id=%s, user='%s', channel=%s, status=%s, created=%s}"
                .formatted(
                        notificationId.toString().substring(0, 8),
                        userId, channel, status, createdAt);
    }

    public static void main(String[] args) {
        System.out.println("=== Notification Demo ===\n");

        var template = new NotificationTemplate(
                "order-confirmation",
                NotificationChannel.EMAIL,
                "Order #{{orderId}} Confirmed",
                "Hi {{customerName}}, your order #{{orderId}} for {{amount}} has been confirmed."
        );

        var variables = Map.of(
                "orderId", "ORD-2024-789",
                "customerName", "Alice Smith",
                "amount", "$149.99"
        );

        var rendered = template.render(variables);
        System.out.println("Rendered content: " + rendered.body());

        var notification = new Notification(
                "user-42",
                NotificationChannel.EMAIL,
                template,
                rendered.body()
        );

        System.out.println("\nNotification created: " + notification);
        System.out.printf("  ID: %s%n", notification.notificationId());
        System.out.printf("  Status: %s%n", notification.status());

        // Lifecycle transitions
        System.out.println("\n--- Delivery Lifecycle ---");
        notification.markSent();
        System.out.printf("  After markSent(): %s (sentAt: %s)%n", notification.status(), notification.sentAt());

        notification.markDelivered();
        System.out.printf("  After markDelivered(): %s (deliveredAt: %s)%n",
                notification.status(), notification.deliveredAt());

        System.out.printf("  Is delivered: %b%n", notification.isDelivered());

        // Failed notification
        System.out.println("\n--- Failed Notification ---");
        var failedNotif = new Notification(
                "user-99",
                NotificationChannel.SMS,
                new NotificationTemplate("otp-sms", NotificationChannel.SMS, null, "Code: {{code}}"),
                "Code: 123456"
        );
        failedNotif.markSent();
        failedNotif.markFailed("Invalid phone number");
        System.out.printf("  Failed notification: %s, reason: %s%n",
                failedNotif.status(), failedNotif.failureReason());

        // Error case
        System.out.println("\n--- Error Case ---");
        try {
            var errorNotif = new Notification(
                    "user-1",
                    NotificationChannel.PUSH,
                    template,
                "test"
            );
            errorNotif.markDelivered(); // skip markSent
        } catch (IllegalStateException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }
    }
}
