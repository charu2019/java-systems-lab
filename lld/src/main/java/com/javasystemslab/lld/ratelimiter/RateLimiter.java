package com.javasystemslab.lld.ratelimiter;

/**
 * Interface for rate limiting strategies.
 * Implementations control how frequently clients can make requests.
 */
@FunctionalInterface
public interface RateLimiter {

    /**
     * Determines if a request from the given client should be allowed.
     *
     * @param clientId the unique identifier of the client
     * @return true if the request is allowed, false if rate limited
     */
    boolean allowRequest(String clientId);
}
