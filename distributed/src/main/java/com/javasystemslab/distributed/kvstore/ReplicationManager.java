package com.javasystemslab.distributed.kvstore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages data replication across nodes in a distributed key-value store.
 * Maintains a map of keys to their replicated copies across nodes.
 * Thread-safe for concurrent access.
 */
public class ReplicationManager {

    private final int replicationFactor;
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, String>> replicas;

    /**
     * Creates a replication manager with the specified replication factor.
     *
     * @param replicationFactor number of copies each key should have
     */
    public ReplicationManager(int replicationFactor) {
        if (replicationFactor < 1) {
            throw new IllegalArgumentException("Replication factor must be at least 1");
        }
        this.replicationFactor = replicationFactor;
        this.replicas = new ConcurrentHashMap<>();
    }

    /**
     * Replicates a key-value pair to the specified nodes.
     * Stores the value on each node in the list (up to the replication factor).
     *
     * @param key   the key to replicate
     * @param value the value to store
     * @param nodes the list of nodes to replicate to
     */
    public void replicate(String key, String value, List<String> nodes) {
        ConcurrentHashMap<String, String> nodeMap = replicas.computeIfAbsent(
                key, k -> new ConcurrentHashMap<>());
        int limit = Math.min(nodes.size(), replicationFactor);
        for (int i = 0; i < limit; i++) {
            nodeMap.put(nodes.get(i), value);
        }
    }

    /**
     * Returns the configured replication factor.
     *
     * @return the replication factor
     */
    public int getReplicationFactor() {
        return replicationFactor;
    }

    /**
     * Returns all copies of a key across nodes as a list of (node, value) entries.
     *
     * @param key the key to look up
     * @return list of string representations of "node=value" pairs
     */
    public List<String> getAllCopies(String key) {
        ConcurrentHashMap<String, String> nodeMap = replicas.get(key);
        if (nodeMap == null) {
            return List.of();
        }
        List<String> copies = new ArrayList<>();
        for (Map.Entry<String, String> entry : nodeMap.entrySet()) {
            copies.add(entry.getKey() + "=" + entry.getValue());
        }
        return List.copyOf(copies);
    }

    /**
     * Returns the raw map of node to value for a given key.
     *
     * @param key the key
     * @return an unmodifiable map of node->value, or empty map if not found
     */
    public Map<String, String> getReplicaMap(String key) {
        ConcurrentHashMap<String, String> nodeMap = replicas.get(key);
        if (nodeMap == null) {
            return Map.of();
        }
        return Map.copyOf(nodeMap);
    }

    /**
     * Retrieves the value of a key from a specific node.
     *
     * @param key  the key
     * @param node the node to read from
     * @return the value, or null if not found
     */
    public String getFromNode(String key, String node) {
        ConcurrentHashMap<String, String> nodeMap = replicas.get(key);
        if (nodeMap == null) {
            return null;
        }
        return nodeMap.get(node);
    }

    /**
     * Removes a key from a specific node.
     *
     * @param key  the key
     * @param node the node to remove from
     * @return true if the key was present on the node
     */
    public boolean removeFromNode(String key, String node) {
        ConcurrentHashMap<String, String> nodeMap = replicas.get(key);
        if (nodeMap == null) {
            return false;
        }
        return nodeMap.remove(node) != null;
    }

    /**
     * Removes all replicas of a key.
     *
     * @param key the key to remove
     * @return true if the key had replicas
     */
    public boolean removeAll(String key) {
        return replicas.remove(key) != null;
    }

    /**
     * Returns the total number of tracked keys.
     */
    public int getKeyCount() {
        return replicas.size();
    }

    /**
     * Demonstrates replication manager usage.
     */
    public static void main(String[] args) {
        ReplicationManager rm = new ReplicationManager(3);
        System.out.println("=== ReplicationManager Demo ===");
        System.out.println("Replication factor: " + rm.getReplicationFactor());

        String[] keys = {"config:db-host", "config:db-port", "cache:session-1"};
        List<String> nodes = List.of("node-1", "node-2", "node-3", "node-4");

        for (String key : keys) {
            rm.replicate(key, "value-for-" + key, nodes);
            System.out.printf("  Replicated '%s' to %d nodes%n", key,
                    rm.getAllCopies(key).size());
        }

        System.out.println("\nCopies of 'config:db-host':");
        rm.getAllCopies("config:db-host").forEach(c -> System.out.println("  " + c));

        System.out.println("\nGet from node-2: " + rm.getFromNode("config:db-host", "node-2"));
        System.out.println("Remove from node-1: " + rm.removeFromNode("config:db-host", "node-1"));
        System.out.println("After removal: " + rm.getAllCopies("config:db-host"));
        System.out.println("Total tracked keys: " + rm.getKeyCount());
    }
}
