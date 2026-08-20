package com.javasystemslab.systemdesign.payment;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Transaction manager ensuring idempotent payment processing.
 * Simulates distributed transaction behavior with begin/commit/rollback semantics.
 * Includes retry logic for transient failures.
 */
public class TransactionManager {

    /** Represents the state of a transaction. */
    public enum TransactionState {
        /** Transaction has been initiated. */
        INITIATED,
        /** Transaction is being processed. */
        PROCESSING,
        /** Transaction has been committed (completed). */
        COMMITTED,
        /** Transaction has been rolled back (failed). */
        ROLLED_BACK,
        /** Transaction is being retried. */
        RETRYING
    }

    /** Represents a tracked transaction. */
    public record Transaction(
            String transactionId,
            String paymentId,
            TransactionState state,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            int retryCount,
            String lastError
    ) {
        @Override
        public String toString() {
            return "Transaction{id='%s', payment='%s', state=%s, retries=%d}"
                    .formatted(transactionId.substring(0, Math.min(8, transactionId.length())),
                            paymentId.substring(0, Math.min(8, paymentId.length())),
                            state, retryCount);
        }
    }

    private final ConcurrentHashMap<String, Transaction> transactions;
    private final ConcurrentHashMap<String, String> paymentToTransaction;
    private final int maxRetries;

    /**
     * Creates a TransactionManager.
     *
     * @param maxRetries maximum number of retries for failed transactions
     */
    public TransactionManager(int maxRetries) {
        this.transactions = new ConcurrentHashMap<>();
        this.paymentToTransaction = new ConcurrentHashMap<>();
        this.maxRetries = maxRetries;
    }

    /** Creates a TransactionManager with 3 max retries. */
    public TransactionManager() {
        this(3);
    }

    /**
     * Begins a new transaction for a payment.
     * If a transaction already exists for this payment, returns the existing one (idempotent).
     *
     * @param payment the payment to create a transaction for
     * @return the transaction ID
     */
    public String beginTransaction(Payment payment) {
        Objects.requireNonNull(payment, "Payment must not be null");

        String paymentId = payment.paymentId().toString();

        // Idempotent: return existing transaction if present
        String existingTxId = paymentToTransaction.get(paymentId);
        if (existingTxId != null) {
            System.out.printf("[TransactionManager] Existing transaction found for payment %s: %s%n",
                    paymentId.substring(0, 8), existingTxId.substring(0, 8));
            return existingTxId;
        }

        String txId = UUID.randomUUID().toString();
        var tx = new Transaction(
                txId,
                paymentId,
                TransactionState.INITIATED,
                LocalDateTime.now(),
                LocalDateTime.now(),
                0,
                null
        );

        transactions.put(txId, tx);
        paymentToTransaction.put(paymentId, txId);

        System.out.printf("[TransactionManager] Transaction begun: %s for payment %s%n",
                txId.substring(0, 8), paymentId.substring(0, 8));
        return txId;
    }

    /**
     * Commits a transaction, marking it as completed.
     *
     * @param txId the transaction ID
     * @throws NoSuchElementException if transaction not found
     * @throws IllegalStateException  if transaction is not in a committable state
     */
    public void commitTransaction(String txId) {
        Transaction tx = transactions.get(txId);
        if (tx == null) {
            throw new NoSuchElementException("Transaction not found: " + txId);
        }

        if (tx.state() != TransactionState.INITIATED && tx.state() != TransactionState.PROCESSING) {
            throw new IllegalStateException(
                    "Cannot commit transaction in state: " + tx.state());
        }

        var committed = new Transaction(
                tx.transactionId(), tx.paymentId(), TransactionState.COMMITTED,
                tx.createdAt(), LocalDateTime.now(), tx.retryCount(), null
        );
        transactions.put(txId, committed);

        System.out.printf("[TransactionManager] Transaction committed: %s%n",
                txId.substring(0, 8));
    }

    /**
     * Rolls back a transaction, marking it as failed.
     *
     * @param txId  the transaction ID
     * @param error the reason for rollback
     * @throws NoSuchElementException if transaction not found
     */
    public void rollbackTransaction(String txId, String error) {
        Transaction tx = transactions.get(txId);
        if (tx == null) {
            throw new NoSuchElementException("Transaction not found: " + txId);
        }

        var rolledBack = new Transaction(
                tx.transactionId(), tx.paymentId(), TransactionState.ROLLED_BACK,
                tx.createdAt(), LocalDateTime.now(), tx.retryCount(), error
        );
        transactions.put(txId, rolledBack);

        System.out.printf("[TransactionManager] Transaction rolled back: %s (reason: %s)%n",
                txId.substring(0, 8), error);
    }

    /**
     * Rolls back a transaction without specifying a reason.
     */
    public void rollbackTransaction(String txId) {
        rollbackTransaction(txId, "No reason specified");
    }

    /**
     * Attempts to retry a failed transaction.
     *
     * @param txId the transaction ID
     * @return true if retry was initiated, false if max retries exceeded
     */
    public boolean retryTransaction(String txId) {
        Transaction tx = transactions.get(txId);
        if (tx == null) {
            throw new NoSuchElementException("Transaction not found: " + txId);
        }

        if (tx.state() != TransactionState.ROLLED_BACK) {
            System.out.printf("[TransactionManager] Cannot retry transaction in state: %s%n", tx.state());
            return false;
        }

        if (tx.retryCount() >= maxRetries) {
            System.out.printf("[TransactionManager] Max retries (%d) exceeded for transaction %s%n",
                    maxRetries, txId.substring(0, 8));
            return false;
        }

        var retrying = new Transaction(
                tx.transactionId(), tx.paymentId(), TransactionState.RETRYING,
                tx.createdAt(), LocalDateTime.now(), tx.retryCount() + 1, tx.lastError()
        );
        transactions.put(txId, retrying);

        System.out.printf("[TransactionManager] Retrying transaction %s (attempt %d/%d)%n",
                txId.substring(0, 8), retrying.retryCount(), maxRetries);
        return true;
    }

    /**
     * Resets a retrying transaction back to INITIATED state for processing.
     *
     * @param txId the transaction ID
     */
    public void resetToInitiated(String txId) {
        Transaction tx = transactions.get(txId);
        if (tx == null) {
            throw new NoSuchElementException("Transaction not found: " + txId);
        }

        var initiated = new Transaction(
                tx.transactionId(), tx.paymentId(), TransactionState.INITIATED,
                tx.createdAt(), LocalDateTime.now(), tx.retryCount(), null
        );
        transactions.put(txId, initiated);
    }

    /**
     * Returns the status of a transaction.
     *
     * @param txId the transaction ID
     * @return the transaction, or empty if not found
     */
    public Optional<Transaction> getTransactionStatus(String txId) {
        return Optional.ofNullable(transactions.get(txId));
    }

    /**
     * Returns the transaction ID for a given payment ID.
     *
     * @param paymentId the payment ID
     * @return the transaction ID, or empty if not found
     */
    public Optional<String> getTransactionForPayment(String paymentId) {
        return Optional.ofNullable(paymentToTransaction.get(paymentId));
    }

    /**
     * Returns all transactions.
     *
     * @return unmodifiable collection of all transactions
     */
    public Collection<Transaction> getAllTransactions() {
        return Collections.unmodifiableCollection(transactions.values());
    }

    /**
     * Returns the number of active (non-committed, non-rolled-back) transactions.
     */
    public int getActiveTransactionCount() {
        return (int) transactions.values().stream()
                .filter(tx -> tx.state() == TransactionState.INITIATED
                        || tx.state() == TransactionState.PROCESSING
                        || tx.state() == TransactionState.RETRYING)
                .count();
    }

    /**
     * Returns transaction statistics.
     */
    public Map<String, Object> getStats() {
        var stats = new LinkedHashMap<String, Object>();
        stats.put("totalTransactions", transactions.size());
        stats.put("activeTransactions", getActiveTransactionCount());
        stats.put("committed", transactions.values().stream()
                .filter(tx -> tx.state() == TransactionState.COMMITTED).count());
        stats.put("rolledBack", transactions.values().stream()
                .filter(tx -> tx.state() == TransactionState.ROLLED_BACK).count());
        stats.put("maxRetries", maxRetries);
        return stats;
    }

    public static void main(String[] args) {
        System.out.println("=== TransactionManager Demo ===\n");

        var txManager = new TransactionManager(3);

        // Create payments
        var payment1 = new Payment(
                new java.math.BigDecimal("49.99"), "USD",
                "user-alice", "user-bob",
                Payment.PaymentMethod.CREDIT_CARD
        );

        var payment2 = new Payment(
                new java.math.BigDecimal("199.00"), "EUR",
                "user-carol", "user-dave",
                Payment.PaymentMethod.UPI
        );

        // --- Begin Transactions ---
        System.out.println("--- Begin Transactions ---");
        String tx1 = txManager.beginTransaction(payment1);
        String tx2 = txManager.beginTransaction(payment2);

        // Idempotent: same payment returns same transaction
        System.out.println("\n--- Idempotent Check ---");
        String tx1Again = txManager.beginTransaction(payment1);
        System.out.printf("  Same payment, same tx? %b%n", tx1.equals(tx1Again));

        // --- Commit ---
        System.out.println("\n--- Commit Transaction ---");
        txManager.commitTransaction(tx1);

        // --- Rollback with Retry ---
        System.out.println("\n--- Rollback and Retry ---");
        txManager.rollbackTransaction(tx2, "Insufficient funds");

        boolean canRetry = txManager.retryTransaction(tx2);
        System.out.printf("  Can retry: %b%n", canRetry);

        txManager.resetToInitiated(tx2);
        txManager.commitTransaction(tx2);

        // --- Max Retries ---
        System.out.println("\n--- Max Retries Exceeded ---");
        var payment3 = new Payment(
                new java.math.BigDecimal("10.00"), "GBP",
                "user-eve", "user-frank",
                Payment.PaymentMethod.WALLET
        );
        String tx3 = txManager.beginTransaction(payment3);

        // Simulate repeated failures
        for (int i = 0; i < 4; i++) {
            txManager.rollbackTransaction(tx3, "Simulated failure #" + (i + 1));
            boolean retrying = txManager.retryTransaction(tx3);
            if (retrying) {
                txManager.resetToInitiated(tx3);
            } else {
                System.out.printf("  Cannot retry after %d attempts%n", i + 1);
                break;
            }
        }

        // --- Transaction Status ---
        System.out.println("\n--- Transaction Status ---");
        txManager.getTransactionStatus(tx1)
                .ifPresent(tx -> System.out.printf("  TX1: %s%n", tx));
        txManager.getTransactionStatus(tx2)
                .ifPresent(tx -> System.out.printf("  TX2: %s%n", tx));
        txManager.getTransactionStatus(tx3)
                .ifPresent(tx -> System.out.printf("  TX3: %s%n", tx));

        // --- Stats ---
        System.out.println("\n--- Transaction Stats ---");
        txManager.getStats().forEach((k, v) ->
                System.out.printf("  %-22s: %s%n", k, v));
    }
}
