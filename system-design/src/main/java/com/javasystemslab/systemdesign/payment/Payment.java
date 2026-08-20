package com.javasystemslab.systemdesign.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a payment transaction with all relevant details.
 */
public final class Payment {

    /** Supported payment methods. */
    public enum PaymentMethod {
        CREDIT_CARD("Credit Card"),
        DEBIT_CARD("Debit Card"),
        UPI("Unified Payments Interface"),
        WALLET("Digital Wallet");

        private final String displayName;

        PaymentMethod(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() { return displayName; }
    }

    private final UUID paymentId;
    private final BigDecimal amount;
    private final String currency;
    private final String payerId;
    private final String payeeId;
    private final PaymentMethod paymentMethod;
    private volatile PaymentGateway.PaymentStatus status;
    private final LocalDateTime createdAt;
    private volatile LocalDateTime updatedAt;
    private String description;

    /**
     * Creates a new Payment.
     *
     * @param amount        the payment amount (must be positive)
     * @param currency      ISO 4217 currency code
     * @param payerId       the payer's user ID
     * @param payeeId       the payee's user ID
     * @param paymentMethod the payment method
     */
    public Payment(BigDecimal amount, String currency, String payerId,
                   String payeeId, PaymentMethod paymentMethod) {
        this.paymentId = UUID.randomUUID();
        this.amount = Objects.requireNonNull(amount, "Amount must not be null");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive: " + amount);
        }
        this.currency = Objects.requireNonNull(currency, "Currency must not be null");
        this.payerId = Objects.requireNonNull(payerId, "Payer ID must not be null");
        this.payeeId = Objects.requireNonNull(payeeId, "Payee ID must not be null");
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "Payment method must not be null");
        this.status = PaymentGateway.PaymentStatus.PENDING;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    /** Returns the payment ID. */
    public UUID paymentId() { return paymentId; }

    /** Returns the payment amount. */
    public BigDecimal amount() { return amount; }

    /** Returns the currency code. */
    public String currency() { return currency; }

    /** Returns the payer's user ID. */
    public String payerId() { return payerId; }

    /** Returns the payee's user ID. */
    public String payeeId() { return payeeId; }

    /** Returns the payment method. */
    public PaymentMethod paymentMethod() { return paymentMethod; }

    /** Returns the current payment status. */
    public PaymentGateway.PaymentStatus status() { return status; }

    /** Returns the creation timestamp. */
    public LocalDateTime createdAt() { return createdAt; }

    /** Returns the last update timestamp. */
    public LocalDateTime updatedAt() { return updatedAt; }

    /** Returns the description. */
    public String description() { return description; }

    /**
     * Sets the payment description.
     *
     * @param description the description text
     * @return this payment for chaining
     */
    public Payment withDescription(String description) {
        this.description = description;
        return this;
    }

    /**
     * Updates the payment status.
     *
     * @param newStatus the new status
     */
    public void setStatus(PaymentGateway.PaymentStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Checks if this payment can be refunded.
     *
     * @return true if the payment is in COMPLETED status
     */
    public boolean isRefundable() {
        return status == PaymentGateway.PaymentStatus.COMPLETED;
    }

    /**
     * Checks if this payment can be cancelled.
     *
     * @return true if the payment is in PENDING or PROCESSING status
     */
    public boolean isCancellable() {
        return status == PaymentGateway.PaymentStatus.PENDING
                || status == PaymentGateway.PaymentStatus.PROCESSING;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Payment other)) return false;
        return paymentId.equals(other.paymentId);
    }

    @Override
    public int hashCode() {
        return paymentId.hashCode();
    }

    @Override
    public String toString() {
        return "Payment{id=%s, amount=%s %s, method=%s, status=%s, payer=%s, payee=%s}"
                .formatted(
                        paymentId.toString().substring(0, 8),
                        amount, currency,
                        paymentMethod, status,
                        payerId, payeeId);
    }

    public static void main(String[] args) {
        System.out.println("=== Payment Demo ===\n");

        var payment1 = new Payment(
                new BigDecimal("99.99"), "USD",
                "user-alice", "user-bob",
                PaymentMethod.CREDIT_CARD
        ).withDescription("Premium subscription");

        System.out.println("Payment 1: " + payment1);
        System.out.printf("  Refundable: %b%n", payment1.isRefundable());
        System.out.printf("  Cancellable: %b%n", payment1.isCancellable());

        var payment2 = new Payment(
                new BigDecimal("250.00"), "INR",
                "user-carol", "user-dave",
                PaymentMethod.UPI
        );

        System.out.println("\nPayment 2: " + payment2);

        // Status transitions
        System.out.println("\n--- Status Transitions ---");
        payment1.setStatus(PaymentGateway.PaymentStatus.PROCESSING);
        System.out.printf("  After processing: %s (cancellable: %b)%n",
                payment1.status(), payment1.isCancellable());

        payment1.setStatus(PaymentGateway.PaymentStatus.COMPLETED);
        System.out.printf("  After completion: %s (refundable: %b)%n",
                payment1.status(), payment1.isRefundable());

        // Error case
        System.out.println("\n--- Error Cases ---");
        try {
            new Payment(new BigDecimal("-10"), "USD", "a", "b", PaymentMethod.WALLET);
        } catch (IllegalArgumentException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }

        try {
            new Payment(BigDecimal.ZERO, "USD", "a", "b", PaymentMethod.WALLET);
        } catch (IllegalArgumentException e) {
            System.out.printf("  Expected error: %s%n", e.getMessage());
        }
    }
}
