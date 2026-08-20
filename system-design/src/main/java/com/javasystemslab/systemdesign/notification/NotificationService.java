package com.javasystemslab.systemdesign.notification;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Service that manages notification templates, sends notifications, and tracks delivery.
 * Uses ConcurrentHashMap for thread-safe template and notification storage.
 * Simulates sending with configurable delays.
 */
public class NotificationService {

    private final ConcurrentHashMap<String, NotificationTemplate> templates;
    private final ConcurrentHashMap<String, ConcurrentLinkedQueue<Notification>> notificationsByUser;
    private final AtomicInteger sentCount;
    private final AtomicInteger deliveredCount;
    private final AtomicInteger failedCount;
    private final ExecutorService sendExecutor;

    /** Simulated send delay in milliseconds. */
    private final long sendDelayMs;

    /**
     * Creates a NotificationService with the specified send delay.
     *
     * @param sendDelayMs simulated delay for sending notifications (ms)
     */
    public NotificationService(long sendDelayMs) {
        this.templates = new ConcurrentHashMap<>();
        this.notificationsByUser = new ConcurrentHashMap<>();
        this.sentCount = new AtomicInteger(0);
        this.deliveredCount = new AtomicInteger(0);
        this.failedCount = new AtomicInteger(0);
        this.sendExecutor = Executors.newFixedThreadPool(4, r -> {
            var t = new Thread(r, "notif-sender");
            t.setDaemon(true);
            return t;
        });
        this.sendDelayMs = sendDelayMs;
    }

    /** Creates a NotificationService with 100ms simulated send delay. */
    public NotificationService() {
        this(100);
    }

    /**
     * Registers a notification template.
     *
     * @param template the template to register
     * @throws IllegalArgumentException if a template with the same ID already exists
     */
    public void registerTemplate(NotificationTemplate template) {
        Objects.requireNonNull(template, "Template must not be null");
        NotificationTemplate existing = templates.putIfAbsent(template.templateId(), template);
        if (existing != null) {
            throw new IllegalArgumentException(
                    "Template already registered: " + template.templateId());
        }
        System.out.printf("[NotificationService] Registered template: %s (channel: %s)%n",
                template.templateId(), template.channel());
    }

    /**
     * Sends a notification to a single user using the specified template.
     *
     * @param userId    the target user ID
     * @param templateId the template ID to use
     * @param variables template variables
     * @param channel   the delivery channel override (null to use template's channel)
     * @return the created Notification
     * @throws NoSuchElementException if template not found
     */
    public Notification sendNotification(String userId, String templateId,
                                         Map<String, String> variables,
                                         NotificationChannel channel) {
        NotificationTemplate template = getTemplateOrThrow(templateId);

        List<String> missing = template.validatePlaceholders(variables);
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing template variables: " + missing);
        }

        NotificationChannel targetChannel = channel != null ? channel : template.channel();
        var rendered = template.render(variables);

        String content = rendered.subject() != null
                ? rendered.subject() + "\n" + rendered.body()
                : rendered.body();

        var notification = new Notification(userId, targetChannel, template, content);
        storeNotification(notification);

        sendExecutor.submit(() -> simulateSend(notification));

        return notification;
    }

    /**
     * Sends a notification using the template's default channel.
     */
    public Notification sendNotification(String userId, String templateId,
                                         Map<String, String> variables) {
        return sendNotification(userId, templateId, variables, null);
    }

    /**
     * Sends bulk notifications to multiple users.
     *
     * @param userIds    list of target user IDs
     * @param templateId the template ID
     * @param variables  template variables
     * @param channel    the delivery channel
     * @return list of created Notifications
     */
    public List<Notification> sendBulkNotification(List<String> userIds, String templateId,
                                                   Map<String, String> variables,
                                                   NotificationChannel channel) {
        Objects.requireNonNull(userIds, "User IDs must not be null");
        if (userIds.isEmpty()) {
            return Collections.emptyList();
        }

        var notifications = new ArrayList<Notification>();
        for (String userId : userIds) {
            try {
                var notification = sendNotification(userId, templateId, variables, channel);
                notifications.add(notification);
            } catch (Exception e) {
                System.err.printf("[NotificationService] Failed to send to user %s: %s%n",
                        userId, e.getMessage());
            }
        }

        System.out.printf("[NotificationService] Sent %d/%d bulk notifications%n",
                notifications.size(), userIds.size());
        return notifications;
    }

    /**
     * Returns notification history for a user.
     *
     * @param userId the user ID
     * @return unmodifiable list of notifications (most recent first)
     */
    public List<Notification> getNotificationHistory(String userId) {
        var queue = notificationsByUser.get(userId);
        if (queue == null) {
            return Collections.emptyList();
        }
        return queue.stream()
                .sorted(Comparator.comparing(Notification::createdAt).reversed())
                .toList();
    }

    /**
     * Returns delivery statistics.
     *
     * @return map of stat name to value
     */
    public Map<String, Object> getDeliveryStats() {
        var stats = new LinkedHashMap<String, Object>();
        stats.put("totalSent", sentCount.get());
        stats.put("totalDelivered", deliveredCount.get());
        stats.put("totalFailed", failedCount.get());
        stats.put("pendingDelivery", sentCount.get() - deliveredCount.get() - failedCount.get());
        stats.put("successRate", sentCount.get() > 0
                ? String.format("%.1f%%", 100.0 * deliveredCount.get() / sentCount.get())
                : "N/A");
        stats.put("registeredTemplates", templates.size());
        stats.put("totalUsers", notificationsByUser.size());
        return stats;
    }

    /**
     * Returns a specific template by ID.
     *
     * @param templateId the template ID
     * @return the template, or empty if not found
     */
    public Optional<NotificationTemplate> getTemplate(String templateId) {
        return Optional.ofNullable(templates.get(templateId));
    }

    /**
     * Returns all registered template IDs.
     */
    public Set<String> getRegisteredTemplateIds() {
        return Collections.unmodifiableSet(templates.keySet());
    }

    /**
     * Shuts down the notification sender executor.
     */
    public void shutdown() {
        sendExecutor.shutdown();
        try {
            if (!sendExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                sendExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            sendExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void simulateSend(Notification notification) {
        try {
            Thread.sleep(sendDelayMs);
            notification.markSent();
            sentCount.incrementAndGet();

            // Simulate 90% delivery success rate
            if (Math.random() < 0.9) {
                Thread.sleep(sendDelayMs / 2);
                notification.markDelivered();
                deliveredCount.incrementAndGet();
            } else {
                notification.markFailed("Simulated delivery failure");
                failedCount.incrementAndGet();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            notification.markFailed("Send interrupted");
            failedCount.incrementAndGet();
        }
    }

    private void storeNotification(Notification notification) {
        notificationsByUser
                .computeIfAbsent(notification.userId(), k -> new ConcurrentLinkedQueue<>())
                .add(notification);
    }

    private NotificationTemplate getTemplateOrThrow(String templateId) {
        NotificationTemplate template = templates.get(templateId);
        if (template == null) {
            throw new NoSuchElementException("Template not found: " + templateId);
        }
        return template;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== NotificationService Demo ===\n");

        var service = new NotificationService(50);

        // --- Register Templates ---
        System.out.println("--- Registering Templates ---");

        var welcomeEmail = new NotificationTemplate(
                "welcome-email",
                NotificationChannel.EMAIL,
                "Welcome to {{platform}}, {{username}}!",
                "Hi {{username}},\n\nThank you for joining {{platform}}. " +
                        "Your account is now active.\n\nBest,\nThe Team"
        );

        var orderSms = new NotificationTemplate(
                "order-sms",
                NotificationChannel.SMS,
                null,
                "Your order #{{orderId}} has been {{status}}. " +
                        "Total: {{amount}}."
        );

        var promoPush = new NotificationTemplate(
                "promo-push",
                NotificationChannel.PUSH,
                "{{title}}",
                "{{message}} Use code {{code}} for {{discount}}% off!"
        );

        service.registerTemplate(welcomeEmail);
        service.registerTemplate(orderSms);
        service.registerTemplate(promoPush);
        System.out.printf("  Registered %d templates%n%n", service.getRegisteredTemplateIds().size());

        // --- Send Individual Notifications ---
        System.out.println("--- Sending Individual Notifications ---");

        var notif1 = service.sendNotification(
                "user-alice",
                "welcome-email",
                Map.of("platform", "JavaSystemsLab", "username", "alice")
        );
        System.out.printf("  Sent to alice: %s%n", notif1);

        var notif2 = service.sendNotification(
                "user-bob",
                "order-sms",
                Map.of("orderId", "ORD-1001", "status", "shipped", "amount", "$59.99"),
                NotificationChannel.SMS
        );
        System.out.printf("  Sent to bob: %s%n%n", notif2);

        // --- Send Bulk Notifications ---
        System.out.println("--- Sending Bulk Notifications ---");

        var bulkNotifs = service.sendBulkNotification(
                List.of("user-carol", "user-dave", "user-eve", "user-frank"),
                "promo-push",
                Map.of("title", "Summer Sale!",
                        "message", "Up to 50% off!",
                        "code", "SUMMER50",
                        "discount", "50"),
                NotificationChannel.PUSH
        );
        System.out.printf("  Sent %d bulk notifications%n%n", bulkNotifs.size());

        // --- Wait for sends to complete ---
        System.out.println("Waiting for notifications to be processed...");
        Thread.sleep(2000);

        // --- Check History ---
        System.out.println("\n--- Notification History ---");
        List<Notification> aliceHistory = service.getNotificationHistory("user-alice");
        System.out.printf("  Alice: %d notifications%n", aliceHistory.size());
        aliceHistory.forEach(n -> System.out.printf("    - %s (status: %s)%n", n.channel(), n.status()));

        List<Notification> carolHistory = service.getNotificationHistory("user-carol");
        System.out.printf("  Carol: %d notifications%n", carolHistory.size());
        carolHistory.forEach(n -> System.out.printf("    - %s (status: %s)%n", n.channel(), n.status()));

        // --- Delivery Stats ---
        System.out.println("\n--- Delivery Stats ---");
        service.getDeliveryStats().forEach((k, v) ->
                System.out.printf("  %-20s: %s%n", k, v));

        // --- Error Cases ---
        System.out.println("\n--- Error Cases ---");
        try {
            service.sendNotification("user-x", "nonexistent-template", Map.of());
        } catch (NoSuchElementException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        try {
            service.registerTemplate(welcomeEmail);
        } catch (IllegalArgumentException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        try {
            service.sendNotification("user-x", "welcome-email", Map.of("platform", "Test"));
        } catch (IllegalArgumentException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        service.shutdown();
        System.out.println("\nDemo complete.");
    }
}
