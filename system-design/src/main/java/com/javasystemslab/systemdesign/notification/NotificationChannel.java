package com.javasystemslab.systemdesign.notification;

/**
 * Enumerates the supported notification delivery channels.
 */
public enum NotificationChannel {

    /** Email delivery via SMTP or email service provider. */
    EMAIL("Email", "email@example.com"),

    /** SMS delivery via telephony gateway. */
    SMS("SMS", "+1234567890"),

    /** Push notification delivery via mobile push service (FCM/APNs). */
    PUSH("Push Notification", "device-token"),

    /** In-app notification delivered within the application UI. */
    IN_APP("In-App", "user-inbox");

    private final String displayName;
    private final String exampleRecipient;

    NotificationChannel(String displayName, String exampleRecipient) {
        this.displayName = displayName;
        this.exampleRecipient = exampleRecipient;
    }

    /** Returns a human-readable name for this channel. */
    public String getDisplayName() {
        return displayName;
    }

    /** Returns an example recipient format for this channel. */
    public String getExampleRecipient() {
        return exampleRecipient;
    }

    /**
     * Checks if this channel supports rich content (HTML, images, etc.).
     *
     * @return true for EMAIL and PUSH, false otherwise
     */
    public boolean supportsRichContent() {
        return this == EMAIL || this == PUSH;
    }

    /**
     * Returns the maximum message length for this channel.
     *
     * @return max characters, or {@link Integer#MAX_VALUE} for unlimited
     */
    public int getMaxMessageLength() {
        return switch (this) {
            case EMAIL -> Integer.MAX_VALUE;
            case SMS -> 160;
            case PUSH -> 4096;
            case IN_APP -> 10_000;
        };
    }

    public static void main(String[] args) {
        System.out.println("=== NotificationChannel Demo ===\n");

        for (NotificationChannel channel : NotificationChannel.values()) {
            System.out.printf("%-10s | Display: %-20s | Rich: %b | MaxLen: %s | Example: %s%n",
                    channel.name(), channel.getDisplayName(),
                    channel.supportsRichContent(),
                    channel.getMaxMessageLength() == Integer.MAX_VALUE
                            ? "unlimited"
                            : channel.getMaxMessageLength(),
                    channel.getExampleRecipient());
        }
    }
}
