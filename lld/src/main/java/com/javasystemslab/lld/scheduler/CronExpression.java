package com.javasystemslab.lld.scheduler;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;

/**
 * Parses and evaluates 5-field cron expressions.
 * Fields: minute (0-59), hour (0-23), day-of-month (1-31), month (1-12), day-of-week (0-6, Sun=0).
 *
 * <p>Supports: specific values, wildcards (*), ranges (1-5), steps (*&#47;2), lists (1,3,5).
 *
 * <p>Usage example:
 * <pre>{@code
 * CronExpression cron = new CronExpression("*&#47;15 9-17 * * 1-5");
 * cron.matches(LocalDateTime.now()); // true if within schedule
 * }</pre>
 */
public class CronExpression {

    private final String expression;
    private final BitSet minutes;
    private final BitSet hours;
    private final BitSet daysOfMonth;
    private final BitSet months;
    private final BitSet daysOfWeek;

    /**
     * Parses a cron expression string.
     *
     * @param expression the 5-field cron expression
     * @throws IllegalArgumentException if the expression is invalid
     */
    public CronExpression(String expression) {
        this.expression = Objects.requireNonNull(expression, "Cron expression cannot be null");
        String[] parts = expression.trim().split("\\s+");
        if (parts.length != 5) {
            throw new IllegalArgumentException(
                    "Cron expression must have 5 fields, got " + parts.length);
        }

        this.minutes = parseField(parts[0], 0, 59);
        this.hours = parseField(parts[1], 0, 23);
        this.daysOfMonth = parseField(parts[2], 1, 31);
        this.months = parseField(parts[3], 1, 12);
        this.daysOfWeek = parseField(parts[4], 0, 6);
    }

    /**
     * Parses a single cron field into a BitSet of valid values.
     *
     * @param field   the cron field string
     * @param minVal  minimum valid value
     * @param maxVal  maximum valid value
     * @return BitSet where set bits indicate valid values
     */
    private BitSet parseField(String field, int minVal, int maxVal) {
        BitSet result = new BitSet(maxVal + 1);

        // Handle day-of-week: convert 7 (Sunday) to 0
        if (maxVal == 6 && !field.equals("*")) {
            field = field.replace("7", "0");
        }

        String[] items = field.split(",");
        for (String item : items) {
            parseItem(item.trim(), minVal, maxVal, result);
        }

        return result;
    }

    /**
     * Parses a single item (value, range, step, or wildcard).
     */
    private void parseItem(String item, int minVal, int maxVal, BitSet result) {
        if (item.equals("*")) {
            for (int i = minVal; i <= maxVal; i++) {
                result.set(i);
            }
        } else if (item.contains("/")) {
            // Step: */2 or 1-30/5
            String[] stepParts = item.split("/");
            int step = Integer.parseInt(stepParts[1]);
            if (step <= 0) {
                throw new IllegalArgumentException("Step must be positive: " + step);
            }

            if (stepParts[0].equals("*")) {
                for (int i = minVal; i <= maxVal; i += step) {
                    result.set(i);
                }
            } else if (stepParts[0].contains("-")) {
                String[] rangeParts = stepParts[0].split("-");
                int start = Integer.parseInt(rangeParts[0]);
                int end = Integer.parseInt(rangeParts[1]);
                for (int i = start; i <= end; i += step) {
                    result.set(i);
                }
            } else {
                int start = Integer.parseInt(stepParts[0]);
                for (int i = start; i <= maxVal; i += step) {
                    result.set(i);
                }
            }
        } else if (item.contains("-")) {
            // Range: 1-5
            String[] rangeParts = item.split("-");
            int start = Integer.parseInt(rangeParts[0]);
            int end = Integer.parseInt(rangeParts[1]);
            for (int i = start; i <= end; i++) {
                result.set(i);
            }
        } else {
            // Specific value
            int value = Integer.parseInt(item);
            if (value < minVal || value > maxVal) {
                throw new IllegalArgumentException(
                        "Value %d out of range [%d, %d]".formatted(value, minVal, maxVal));
            }
            result.set(value);
        }
    }

    /**
     * Checks if the given time matches this cron schedule.
     *
     * @param dateTime the time to check
     * @return true if the time matches all fields
     */
    public boolean matches(LocalDateTime dateTime) {
        return minutes.get(dateTime.getMinute())
                && hours.get(dateTime.getHour())
                && daysOfMonth.get(dateTime.getDayOfMonth())
                && months.get(dateTime.getMonthValue())
                && daysOfWeek.get(dateTime.getDayOfWeek().getValue() % 7);
    }

    /**
     * Returns the next N execution times after the given time.
     *
     * @param after  the starting time
     * @param count  number of next times to find
     * @return list of matching times
     */
    public List<LocalDateTime> getNextExecutions(LocalDateTime after, int count) {
        List<LocalDateTime> results = new ArrayList<>();
        LocalDateTime current = after.plusMinutes(1).withSecond(0).withNano(0);
        int maxIterations = 366 * 24 * 60; // Max one year of minutes
        int iterations = 0;

        while (results.size() < count && iterations < maxIterations) {
            if (matches(current)) {
                results.add(current);
            }
            current = current.plusMinutes(1);
            iterations++;
        }

        return results;
    }

    /**
     * Returns the original cron expression string.
     */
    public String getExpression() {
        return expression;
    }

    @Override
    public String toString() {
        return "CronExpression{%s}".formatted(expression);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CronExpression that = (CronExpression) o;
        return expression.equals(that.expression);
    }

    @Override
    public int hashCode() {
        return Objects.hash(expression);
    }

    /**
     * Demo of the CronExpression parser.
     */
    public static void main(String[] args) {
        System.out.println("=== Cron Expression Parser Demo ===\n");

        // Test various cron expressions
        String[] expressions = {
                "* * * * *",           // Every minute
                "0 * * * *",           // Every hour
                "*/15 * * * *",        // Every 15 minutes
                "0 9 * * 1-5",         // Weekdays at 9 AM
                "0 9,12,18 * * *",     // At 9, 12, and 18 o'clock
                "0 0 1 * *",           // First day of each month
                "30 4 1,15 * *",       // 4:30 AM on 1st and 15th
                "0 8-17/2 * * 1-5",    // Every 2 hours from 8-17, weekdays
        };

        LocalDateTime testTime = LocalDateTime.of(2026, 8, 20, 9, 0); // Thursday
        System.out.println("Test time: " + testTime + " (Thursday)\n");

        for (String expr : expressions) {
            CronExpression cron = new CronExpression(expr);
            boolean matches = cron.matches(testTime);
            System.out.printf("  %-30s -> %s%n", expr, matches ? "MATCHES" : "no match");
        }

        // Show next executions
        System.out.println("\nNext 5 executions for '0 9 * * 1-5' (weekdays at 9 AM):");
        CronExpression weekday9am = new CronExpression("0 9 * * 1-5");
        List<LocalDateTime> nextExecs = weekday9am.getNextExecutions(testTime, 5);
        for (LocalDateTime exec : nextExecs) {
            System.out.println("  " + exec + " (" + exec.getDayOfWeek() + ")");
        }

        // Invalid expression test
        System.out.println("\nInvalid expression test:");
        try {
            new CronExpression("invalid");
        } catch (IllegalArgumentException e) {
            System.out.println("  Error: " + e.getMessage());
        }
    }
}
