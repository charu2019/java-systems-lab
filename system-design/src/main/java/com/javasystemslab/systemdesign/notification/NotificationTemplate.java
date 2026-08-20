package com.javasystemslab.systemdesign.notification;

import java.util.*;
import java.util.regex.Pattern;

/**
 * A template for generating notification content with placeholder substitution.
 * Placeholders use the format {@code {{variableName}}} and are replaced during rendering.
 */
public final class NotificationTemplate {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{(\\w+)}}");

    private final String templateId;
    private final NotificationChannel channel;
    private final String subject;
    private final String body;
    private final Set<String> placeholders;

    /**
     * Creates a new NotificationTemplate.
     *
     * @param templateId unique identifier for this template
     * @param channel    the delivery channel
     * @param subject    the subject line (may contain placeholders)
     * @param body       the body content (may contain placeholders)
     */
    public NotificationTemplate(String templateId, NotificationChannel channel,
                                String subject, String body) {
        this.templateId = Objects.requireNonNull(templateId, "templateId");
        this.channel = Objects.requireNonNull(channel, "channel");
        this.subject = subject;
        this.body = Objects.requireNonNull(body, "body");
        this.placeholders = extractPlaceholders(subject + " " + body);
    }

    /** Returns the template ID. */
    public String templateId() { return templateId; }

    /** Returns the notification channel. */
    public NotificationChannel channel() { return channel; }

    /** Returns the subject template. */
    public String subject() { return subject; }

    /** Returns the body template. */
    public String body() { return body; }

    /** Returns the set of placeholder names found in this template. */
    public Set<String> getPlaceholders() { return Collections.unmodifiableSet(placeholders); }

    /**
     * Renders the template by replacing placeholders with the provided variable values.
     * Missing variables are replaced with an empty string.
     *
     * @param variables map of variable name to value
     * @return a RenderedContent containing the rendered subject and body
     * @throws IllegalArgumentException if variables is null
     */
    public RenderedContent render(Map<String, String> variables) {
        Objects.requireNonNull(variables, "Variables map must not be null");

        String renderedSubject = renderTemplate(subject, variables);
        String renderedBody = renderTemplate(body, variables);

        return new RenderedContent(renderedSubject, renderedBody, channel);
    }

    /**
     * Validates that all required placeholders have corresponding values.
     *
     * @param variables the variables to validate
     * @return a list of missing placeholder names (empty if all present)
     */
    public List<String> validatePlaceholders(Map<String, String> variables) {
        var missing = new ArrayList<String>();
        for (String placeholder : placeholders) {
            if (!variables.containsKey(placeholder) || variables.get(placeholder) == null) {
                missing.add(placeholder);
            }
        }
        return missing;
    }

    /**
     * Checks if the template is valid for the target channel.
     * For SMS, warns if content exceeds max length.
     *
     * @return true if the template is channel-compliant
     */
    public boolean isValidForChannel() {
        int maxLen = channel.getMaxMessageLength();
        return body.length() <= maxLen;
    }

    private static String renderTemplate(String template, Map<String, String> variables) {
        if (template == null) return null;

        var matcher = PLACEHOLDER_PATTERN.matcher(template);
        var sb = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String value = variables.getOrDefault(varName, "");
            matcher.appendReplacement(sb, Pattern.quote(value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static Set<String> extractPlaceholders(String text) {
        var placeholders = new LinkedHashSet<String>();
        var matcher = PLACEHOLDER_PATTERN.matcher(text);
        while (matcher.find()) {
            placeholders.add(matcher.group(1));
        }
        return placeholders;
    }

    @Override
    public String toString() {
        return "NotificationTemplate{id='%s', channel=%s, placeholders=%s}"
                .formatted(templateId, channel, placeholders);
    }

    /** Holds the result of rendering a template. */
    public record RenderedContent(String subject, String body, NotificationChannel channel) {

        @Override
        public String toString() {
            return "RenderedContent{subject='%s', body='%s', channel=%s}"
                    .formatted(
                            subject != null ? subject.substring(0, Math.min(50, subject.length())) : null,
                            body != null ? body.substring(0, Math.min(80, body.length())) : null,
                            channel);
        }
    }

    public static void main(String[] args) {
        System.out.println("=== NotificationTemplate Demo ===\n");

        var emailTemplate = new NotificationTemplate(
                "welcome-email",
                NotificationChannel.EMAIL,
                "Welcome to {{platform}}, {{username}}!",
                "Hi {{username}},\n\nThank you for joining {{platform}}. " +
                        "Your account has been created successfully.\n\n" +
                        "Best regards,\nThe {{platform}} Team"
        );

        var smsTemplate = new NotificationTemplate(
                "otp-sms",
                NotificationChannel.SMS,
                null,
                "Your OTP code is {{otp}}. It expires in {{expiry}} minutes."
        );

        var pushTemplate = new NotificationTemplate(
                "promo-push",
                NotificationChannel.PUSH,
                "{{title}}",
                "{{message}} Tap to claim your {{offer}}!"
        );

        System.out.println("Templates created:");
        System.out.println("  " + emailTemplate);
        System.out.println("  " + smsTemplate);
        System.out.println("  " + pushTemplate);

        System.out.println("\nPlaceholders:");
        System.out.printf("  Email: %s%n", emailTemplate.getPlaceholders());
        System.out.printf("  SMS:   %s%n", smsTemplate.getPlaceholders());
        System.out.printf("  Push:  %s%n", pushTemplate.getPlaceholders());

        // Render email template
        System.out.println("\n--- Rendering Email Template ---");
        var emailVars = Map.of(
                "platform", "JavaSystemsLab",
                "username", "john_doe"
        );
        var renderedEmail = emailTemplate.render(emailVars);
        System.out.println("Subject: " + renderedEmail.subject());
        System.out.println("Body:\n" + renderedEmail.body());

        // Render SMS template
        System.out.println("\n--- Rendering SMS Template ---");
        var smsVars = Map.of("otp", "482916", "expiry", "5");
        var renderedSms = smsTemplate.render(smsVars);
        System.out.println("Body: " + renderedSms.body());

        // Render push template
        System.out.println("\n--- Rendering Push Template ---");
        var pushVars = Map.of(
                "title", "Flash Sale!",
                "message", "50% off all items.",
                "offer", "free shipping"
        );
        var renderedPush = pushTemplate.render(pushVars);
        System.out.println("Subject: " + renderedPush.subject());
        System.out.println("Body: " + renderedPush.body());

        // Validation
        System.out.println("\n--- Placeholder Validation ---");
        var incompleteVars = Map.of("username", "jane");
        List<String> missing = emailTemplate.validatePlaceholders(incompleteVars);
        System.out.printf("  Missing for email: %s%n", missing);

        // Channel validity
        System.out.println("\n--- Channel Validity ---");
        System.out.printf("  Email template valid: %b%n", emailTemplate.isValidForChannel());
        System.out.printf("  SMS template valid:   %b%n", smsTemplate.isValidForChannel());
    }
}
