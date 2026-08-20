package com.javasystemslab.systemdesign.payment;

import java.math.BigDecimal;

/**
 * Interface defining the contract for a payment gateway.
 * Implementations handle the actual communication with payment providers.
 */
public interface PaymentGateway {

    /**
     * Represents the result of a payment operation.
     *
     * @param success       whether the operation succeeded
     * @param transactionId the gateway-assigned transaction ID
     * @param message       a human-readable result message
     * @param errorCode     error code if the operation failed (null on success)
     */
    record PaymentResult(
            boolean success,
            String transactionId,
            String message,
            String errorCode
    ) {
        public static PaymentResult success(String transactionId, String message) {
            return new PaymentResult(true, transactionId, message, null);
        }

        public static PaymentResult failure(String message, String errorCode) {
            return new PaymentResult(false, null, message, errorCode);
        }

        @Override
        public String toString() {
            return "PaymentResult{success=%s, txId='%s', message='%s', error='%s'}"
                    .formatted(success, transactionId, message, errorCode);
        }
    }

    /**
     * Represents the status of a payment transaction.
     */
    enum PaymentStatus {
        /** Transaction is being processed. */
        PROCESSING,
        /** Transaction completed successfully. */
        COMPLETED,
        /** Transaction was declined or failed. */
        FAILED,
        /** Transaction was refunded. */
        REFUNDED,
        /** Transaction is pending (e.g., awaiting confirmation). */
        PENDING,
        /** Transaction was cancelled. */
        CANCELLED
    }

    /**
     * Processes a payment through the gateway.
     *
     * @param payment the payment details
     * @return the payment result
     * @throws PaymentProcessingException if a processing error occurs
     */
    PaymentResult processPayment(Payment payment) throws PaymentProcessingException;

    /**
     * Refunds a previously completed transaction.
     *
     * @param transactionId the transaction ID to refund
     * @return the refund result
     * @throws PaymentProcessingException if a processing error occurs
     */
    PaymentResult refund(String transactionId) throws PaymentProcessingException;

    /**
     * Checks the status of a transaction.
     *
     * @param transactionId the transaction ID to check
     * @return the current payment status
     */
    PaymentStatus checkStatus(String transactionId);

    /**
     * Validates whether the gateway can process a payment for the given currency.
     *
     * @param currency the ISO 4217 currency code
     * @return true if the currency is supported
     */
    boolean supportsCurrency(String currency);

    /** Exception thrown when payment processing encounters an error. */
    class PaymentProcessingException extends Exception {
        public PaymentProcessingException(String message) { super(message); }
        public PaymentProcessingException(String message, Throwable cause) { super(message, cause); }
    }
}
