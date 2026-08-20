package com.javasystemslab.systemdesign.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Payment service orchestrating the full payment flow: validation, processing,
 * confirmation, cancellation, and refund.
 * <p>
 * Uses {@link PaymentGateway} for actual processing and {@link TransactionManager}
 * for idempotent transaction tracking. Includes retry logic and simulated
 * fund checking.
 */
public class PaymentService {

    private final PaymentGateway gateway;
    private final TransactionManager transactionManager;
    private final ConcurrentHashMap<String, Payment> payments;
    private final ConcurrentHashMap<String, List<String>> userPaymentHistory;

    /** Simulated user balances for fund checking. */
    private final ConcurrentHashMap<String, BigDecimal> simulatedBalances;

    /**
     * Creates a PaymentService with the given gateway.
     *
     * @param gateway the payment gateway to use
     */
    public PaymentService(PaymentGateway gateway) {
        this.gateway = Objects.requireNonNull(gateway, "Gateway must not be null");
        this.transactionManager = new TransactionManager(3);
        this.payments = new ConcurrentHashMap<>();
        this.userPaymentHistory = new ConcurrentHashMap<>();
        this.simulatedBalances = new ConcurrentHashMap<>();
    }

    /**
     * Sets a simulated balance for a user (for fund checking).
     *
     * @param userId  the user ID
     * @param balance the simulated balance
     */
    public void setSimulatedBalance(String userId, BigDecimal balance) {
        simulatedBalances.put(userId, balance);
    }

    /**
     * Initiates a payment: validates, checks funds, creates transaction, and processes.
     *
     * @param payment the payment to initiate
     * @return the payment result
     * @throws PaymentValidationException    if validation fails
     * @throws InsufficientFundsException    if the payer has insufficient funds
     * @throws PaymentGateway.PaymentProcessingException if gateway processing fails
     */
    public PaymentGateway.PaymentResult initiatePayment(Payment payment)
            throws PaymentValidationException, InsufficientFundsException,
            PaymentGateway.PaymentProcessingException {

        Objects.requireNonNull(payment, "Payment must not be null");

        // Validate
        validatePayment(payment);

        // Check funds (simulated)
        checkFunds(payment);

        // Begin transaction
        String txId = transactionManager.beginTransaction(payment);
        payment.setStatus(PaymentGateway.PaymentStatus.PROCESSING);

        try {
            // Process through gateway
            PaymentGateway.PaymentResult result = gateway.processPayment(payment);

            if (result.success()) {
                payment.setStatus(PaymentGateway.PaymentStatus.COMPLETED);
                transactionManager.commitTransaction(txId);

                recordPayment(payment);

                System.out.printf("[PaymentService] Payment %s completed (tx: %s)%n",
                        payment.paymentId().toString().substring(0, 8),
                        txId.substring(0, 8));

                // Deduct from simulated balance
                deductFromBalance(payment);

                return result;
            } else {
                payment.setStatus(PaymentGateway.PaymentStatus.FAILED);
                transactionManager.rollbackTransaction(txId, result.message());
                recordPayment(payment);

                System.out.printf("[PaymentService] Payment %s failed: %s%n",
                        payment.paymentId().toString().substring(0, 8), result.message());
                return result;
            }
        } catch (PaymentGateway.PaymentProcessingException e) {
            payment.setStatus(PaymentGateway.PaymentStatus.FAILED);
            transactionManager.rollbackTransaction(txId, e.getMessage());
            recordPayment(payment);
            throw e;
        }
    }

    /**
     * Confirms a pending payment.
     *
     * @param paymentId the payment ID to confirm
     * @return the updated payment
     * @throws NoSuchElementException if payment not found
     * @throws IllegalStateException  if payment is not in a confirmable state
     */
    public Payment confirmPayment(String paymentId) {
        Payment payment = getPaymentOrThrow(paymentId);

        if (!payment.isCancellable()) {
            throw new IllegalStateException(
                    "Payment cannot be confirmed in state: " + payment.status());
        }

        payment.setStatus(PaymentGateway.PaymentStatus.COMPLETED);

        // Try to commit the associated transaction
        transactionManager.getTransactionForPayment(paymentId)
                .ifPresent(txId -> {
                    try {
                        transactionManager.commitTransaction(txId);
                    } catch (Exception e) {
                        System.out.printf("[PaymentService] Warning: could not commit tx %s: %s%n",
                                txId, e.getMessage());
                    }
                });

        System.out.printf("[PaymentService] Payment %s confirmed%n",
                paymentId.substring(0, Math.min(8, paymentId.length())));
        return payment;
    }

    /**
     * Cancels a pending or processing payment.
     *
     * @param paymentId the payment ID to cancel
     * @return the updated payment
     * @throws NoSuchElementException if payment not found
     * @throws IllegalStateException  if payment cannot be cancelled
     */
    public Payment cancelPayment(String paymentId) {
        Payment payment = getPaymentOrThrow(paymentId);

        if (!payment.isCancellable()) {
            throw new IllegalStateException(
                    "Payment cannot be cancelled in state: " + payment.status());
        }

        payment.setStatus(PaymentGateway.PaymentStatus.CANCELLED);

        transactionManager.getTransactionForPayment(paymentId)
                .ifPresent(txId -> {
                    try {
                        transactionManager.rollbackTransaction(txId, "Cancelled by user");
                    } catch (Exception e) {
                        System.out.printf("[PaymentService] Warning: could not rollback tx %s: %s%n",
                                txId, e.getMessage());
                    }
                });

        System.out.printf("[PaymentService] Payment %s cancelled%n",
                paymentId.substring(0, Math.min(8, paymentId.length())));
        return payment;
    }

    /**
     * Refunds a completed payment.
     *
     * @param paymentId the payment ID to refund
     * @return the refund result
     * @throws NoSuchElementException      if payment not found
     * @throws IllegalStateException       if payment is not refundable
     * @throws PaymentGateway.PaymentProcessingException if gateway refund fails
     */
    public PaymentGateway.PaymentResult refundPayment(String paymentId)
            throws PaymentGateway.PaymentProcessingException {

        Payment payment = getPaymentOrThrow(paymentId);

        if (!payment.isRefundable()) {
            throw new IllegalStateException(
                    "Payment cannot be refunded in state: " + payment.status());
        }

        // Get the original transaction ID
        String originalTxId = transactionManager.getTransactionForPayment(paymentId)
                .orElseThrow(() -> new IllegalStateException("No transaction found for payment"));

        PaymentGateway.PaymentResult result = gateway.refund(originalTxId);

        if (result.success()) {
            payment.setStatus(PaymentGateway.PaymentStatus.REFUNDED);
            System.out.printf("[PaymentService] Payment %s refunded successfully%n",
                    paymentId.substring(0, Math.min(8, paymentId.length())));

            // Credit back to simulated balance
            refundToBalance(payment);
        } else {
            System.out.printf("[PaymentService] Refund failed for %s: %s%n",
                    paymentId.substring(0, Math.min(8, paymentId.length())), result.message());
        }

        recordPayment(payment);
        return result;
    }

    /**
     * Returns the payment history for a user.
     *
     * @param userId the user ID
     * @return unmodifiable list of payment IDs
     */
    public List<String> getPaymentHistory(String userId) {
        return Collections.unmodifiableList(
                userPaymentHistory.getOrDefault(userId, Collections.emptyList()));
    }

    /**
     * Returns all payments made by a user.
     *
     * @param userId the user ID
     * @return list of payments where the user is payer or payee
     */
    public List<Payment> getUserPayments(String userId) {
        return payments.values().stream()
                .filter(p -> p.payerId().equals(userId) || p.payeeId().equals(userId))
                .sorted(Comparator.comparing(Payment::createdAt).reversed())
                .toList();
    }

    /**
     * Returns a specific payment by ID.
     *
     * @param paymentId the payment ID string
     * @return the Payment, or empty if not found
     */
    public Optional<Payment> getPayment(String paymentId) {
        return Optional.ofNullable(payments.get(paymentId));
    }

    /**
     * Returns the transaction manager (for inspection).
     */
    public TransactionManager getTransactionManager() {
        return transactionManager;
    }

    /**
     * Returns service statistics.
     */
    public Map<String, Object> getStats() {
        var stats = new LinkedHashMap<String, Object>();
        stats.put("totalPayments", payments.size());
        stats.put("totalUsers", userPaymentHistory.size());
        stats.putAll(transactionManager.getStats());
        return stats;
    }

    private void validatePayment(Payment payment) throws PaymentValidationException {
        if (payment.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentValidationException("Payment amount must be positive");
        }
        if (payment.currency() == null || payment.currency().isBlank()) {
            throw new PaymentValidationException("Currency must not be empty");
        }
        if (!gateway.supportsCurrency(payment.currency())) {
            throw new PaymentValidationException(
                    "Unsupported currency: " + payment.currency());
        }
        if (payment.payerId().equals(payment.payeeId())) {
            throw new PaymentValidationException("Payer and payee cannot be the same");
        }
    }

    private void checkFunds(Payment payment) throws InsufficientFundsException {
        BigDecimal balance = simulatedBalances.get(payment.payerId());
        if (balance != null && balance.compareTo(payment.amount()) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient funds for user %s: has %s %s, needs %s %s"
                            .formatted(payment.payerId(), balance, payment.currency(),
                                    payment.amount(), payment.currency()));
        }
    }

    private void deductFromBalance(Payment payment) {
        simulatedBalances.computeIfPresent(payment.payerId(), (k, v) -> v.subtract(payment.amount()));
        simulatedBalances.computeIfPresent(payment.payeeId(), (k, v) -> v.add(payment.amount()));
    }

    private void refundToBalance(Payment payment) {
        simulatedBalances.computeIfPresent(payment.payerId(), (k, v) -> v.add(payment.amount()));
        simulatedBalances.computeIfPresent(payment.payeeId(), (k, v) -> v.subtract(payment.amount()));
    }

    private void recordPayment(Payment payment) {
        payments.put(payment.paymentId().toString(), payment);
        userPaymentHistory
                .computeIfAbsent(payment.payerId(), k -> new ArrayList<>())
                .add(payment.paymentId().toString());
        userPaymentHistory
                .computeIfAbsent(payment.payeeId(), k -> new ArrayList<>())
                .add(payment.paymentId().toString());
    }

    private Payment getPaymentOrThrow(String paymentId) {
        Payment payment = payments.get(paymentId);
        if (payment == null) {
            throw new NoSuchElementException("Payment not found: " + paymentId);
        }
        return payment;
    }

    /** Thrown when payment validation fails. */
    public static class PaymentValidationException extends Exception {
        public PaymentValidationException(String message) { super(message); }
    }

    /** Thrown when the payer has insufficient funds. */
    public static class InsufficientFundsException extends Exception {
        public InsufficientFundsException(String message) { super(message); }
    }

    // ─── Simulated Gateway Implementation ───────────────────────────────

    /**
     * A simulated payment gateway for testing and demonstration.
     */
    static class SimulatedGateway implements PaymentGateway {

        private final java.util.Set<String> supportedCurrencies =
                Set.of("USD", "EUR", "GBP", "INR", "JPY", "CAD", "AUD");

        @Override
        public PaymentResult processPayment(Payment payment) throws PaymentProcessingException {
            // Simulate processing delay
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new PaymentProcessingException("Processing interrupted", e);
            }

            // Simulate random failures (10% failure rate)
            if (ThreadLocalRandom.current().nextInt(10) == 0) {
                return PaymentResult.failure("Simulated gateway error", "GW_ERROR");
            }

            String txId = "TX-" + UUID.randomUUID().toString().substring(0, 12);
            return PaymentResult.success(txId, "Payment processed successfully");
        }

        @Override
        public PaymentResult refund(String transactionId) throws PaymentProcessingException {
            try {
                Thread.sleep(30);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new PaymentProcessingException("Refund interrupted", e);
            }

            String refundTxId = "REF-" + UUID.randomUUID().toString().substring(0, 12);
            return PaymentResult.success(refundTxId, "Refund processed successfully");
        }

        @Override
        public PaymentStatus checkStatus(String transactionId) {
            return PaymentStatus.COMPLETED;
        }

        @Override
        public boolean supportsCurrency(String currency) {
            return supportedCurrencies.contains(currency);
        }
    }

    // ─── Demo ───────────────────────────────────────────────────────────

    public static void main(String[] args) {
        System.out.println("=== PaymentService Demo ===\n");

        var gateway = new SimulatedGateway();
        var service = new PaymentService(gateway);

        // Set up simulated balances
        service.setSimulatedBalance("alice", new BigDecimal("1000.00"));
        service.setSimulatedBalance("bob", new BigDecimal("500.00"));
        service.setSimulatedBalance("carol", new BigDecimal("250.00"));
        service.setSimulatedBalance("dave", new BigDecimal("50.00"));

        // --- Successful Payment ---
        System.out.println("--- Successful Payment ---");
        var payment1 = new Payment(
                new BigDecimal("99.99"), "USD",
                "alice", "bob",
                Payment.PaymentMethod.CREDIT_CARD
        ).withDescription("Premium subscription");

        try {
            var result = service.initiatePayment(payment1);
            System.out.printf("  Result: %s%n%n", result);
        } catch (Exception e) {
            System.out.printf("  Error: %s%n%n", e.getMessage());
        }

        // --- Payment with Insufficient Funds ---
        System.out.println("--- Payment with Insufficient Funds ---");
        var payment2 = new Payment(
                new BigDecimal("500.00"), "USD",
                "dave", "alice",
                Payment.PaymentMethod.DEBIT_CARD
        ).withDescription("Expensive purchase");

        try {
            var result = service.initiatePayment(payment2);
            System.out.printf("  Result: %s%n%n", result);
        } catch (PaymentService.InsufficientFundsException |
                 PaymentService.PaymentValidationException |
                 PaymentGateway.PaymentProcessingException e) {
            System.out.printf("  Expected error: %s%n%n", e.getMessage());
        } 

        // --- Payment with Invalid Currency ---
        System.out.println("--- Payment with Invalid Currency ---");
        var payment3 = new Payment(
                new BigDecimal("25.00"), "XYZ",
                "alice", "carol",
                Payment.PaymentMethod.WALLET
        );

        try {
            var result = service.initiatePayment(payment3);
            System.out.printf("  Result: %s%n%n", result);
        } catch (PaymentService.PaymentValidationException e) {
            System.out.printf("  Expected error: %s%n%n", e.getMessage());
        } catch (PaymentService.InsufficientFundsException |
                 PaymentGateway.PaymentProcessingException e) {
            System.out.printf("  Expected error: %s%n%n", e.getMessage());
        }

        // --- Payment to Self ---
        System.out.println("--- Payment to Self ---");
        var payment4 = new Payment(
                new BigDecimal("10.00"), "USD",
                "alice", "alice",
                Payment.PaymentMethod.UPI
        );

        try {
            service.initiatePayment(payment4);
        } catch (PaymentService.PaymentValidationException e) {
            System.out.printf("  Expected error: %s%n%n", e.getMessage());
        } catch (PaymentService.InsufficientFundsException |
                 PaymentGateway.PaymentProcessingException e) {
            System.out.printf("  Expected error: %s%n%n", e.getMessage());
        }

        // --- Cancel Payment ---
        System.out.println("--- Cancel Payment ---");
        var payment5 = new Payment(
                new BigDecimal("75.00"), "EUR",
                "carol", "bob",
                Payment.PaymentMethod.CREDIT_CARD
        );

        try {
            service.initiatePayment(payment5);
            service.cancelPayment(payment5.paymentId().toString());
            System.out.printf("  Payment status after cancel: %s%n%n", payment5.status());
        } catch (Exception e) {
            System.out.printf("  Error: %s%n%n", e.getMessage());
        }

        // --- Refund Payment ---
        System.out.println("--- Refund Payment ---");
        var payment6 = new Payment(
                new BigDecimal("45.00"), "GBP",
                "alice", "carol",
                Payment.PaymentMethod.UPI
        ).withDescription("Refundable service");

        try {
            var result = service.initiatePayment(payment6);
            if (result.success()) {
                var refundResult = service.refundPayment(payment6.paymentId().toString());
                System.out.printf("  Refund result: %s%n", refundResult);
                System.out.printf("  Payment status after refund: %s%n", payment6.status());
            }
        } catch (Exception e) {
            System.out.printf("  Error: %s%n", e.getMessage());
        }
        System.out.println();

        // --- Multiple Payments ---
        System.out.println("--- Multiple Payments ---");
        for (int i = 0; i < 5; i++) {
            try {
                var p = new Payment(
                        new BigDecimal(String.valueOf(10 + i * 5)), "USD",
                        "alice", "bob",
                        Payment.PaymentMethod.CREDIT_CARD
                );
                service.initiatePayment(p);
            } catch (Exception e) {
                System.out.printf("  Payment %d error: %s%n", i + 1, e.getMessage());
            }
        }
        System.out.println();

        // --- Payment History ---
        System.out.println("--- Payment History ---");
        List<String> aliceHistory = service.getPaymentHistory("alice");
        System.out.printf("  Alice: %d transactions%n", aliceHistory.size());

        List<Payment> alicePayments = service.getUserPayments("alice");
        alicePayments.forEach(p ->
                System.out.printf("    %s -> %s: %s %s (%s)%n",
                        p.payerId(), p.payeeId(), p.amount(), p.currency(), p.status()));

        // --- Stats ---
        System.out.println("\n--- Service Stats ---");
        service.getStats().forEach((k, v) ->
                System.out.printf("  %-22s: %s%n", k, v));

        // --- Idempotency ---
        System.out.println("\n--- Idempotency Check ---");
        var idempotentPayment = new Payment(
                new BigDecimal("20.00"), "INR",
                "bob", "carol",
                Payment.PaymentMethod.WALLET
        );
        try {
            var result1 = service.initiatePayment(idempotentPayment);
            System.out.printf("  First attempt: %s%n", result1.success() ? "SUCCESS" : "FAILED");

            // Same payment object - should be idempotent via TransactionManager
            String existingTx = service.getTransactionManager()
                    .getTransactionForPayment(idempotentPayment.paymentId().toString())
                    .orElse("none");
            System.out.printf("  Transaction for payment: %s%n", existingTx);
        } catch (Exception e) {
            System.out.printf("  Error: %s%n", e.getMessage());
        }
    }
}
