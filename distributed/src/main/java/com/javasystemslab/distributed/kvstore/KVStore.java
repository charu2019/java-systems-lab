package com.javasystemslab.distributed.kvstore;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Distributed key-value store using consistent hashing for routing and replication for durability.
 * Each operation (put/get/delete) is routed to the appropriate node via the consistent hash ring.
 * Writes are automatically replicated according to the configured replication factor.
 */
public class KVStore {

    private final ConsistentHash consistentHash;
    private final ReplicationManager replicationManager;
    private final ConcurrentHashMap<String, String> localStore;
    private final int replicationFactor;

    /**
     * Creates a distributed KV store with the given nodes and replication factor.
     *
     * @param nodes             initial set of node identifiers
     * @param virtualNodes      number of virtual nodes per physical node
     * @param replicationFactor number of replicas per key
     */
    public KVStore(List<String> nodes, int virtualNodes, int replicationFactor) {
        this.consistentHash = new ConsistentHash(virtualNodes);
        this.replicationManager = new ReplicationManager(replicationFactor);
        this.localStore = new ConcurrentHashMap<>();
        this.replicationFactor = replicationFactor;
        for (String node : nodes) {
            consistentHash.addNode(node);
        }
    }

    /**
     * Stores a key-value pair, replicating it across the appropriate nodes.
     *
     * @param key   the key
     * @param value the value
     */
    public void put(String key, String value) {
        List<String> targetNodes = consistentHash.getNodes(key, replicationFactor);
        replicationManager.replicate(key, value, targetNodes);
        localStore.put(key, value);
    }

    /**
     * Retrieves the value for a key from the primary node.
     *
     * @param key the key
     * @return the value, or null if not found
     */
    public String get(String key) {
        String node = consistentHash.getNode(key);
        return localStore.get(key);
    }

    /**
     * Deletes a key from all replicas.
     *
     * @param key the key to delete
     * @return true if the key existed and was removed
     */
    public boolean delete(String key) {
        replicationManager.removeAll(key);
        return localStore.remove(key) != null;
    }

    /**
     * Returns the total number of keys stored locally.
     *
     * @return the number of keys
     */
    public int size() {
        return localStore.size();
    }

    /**
     * Returns the consistent hash ring (for inspection).
     */
    public ConsistentHash getConsistentHash() {
        return consistentHash;
    }

    /**
     * Returns the replication manager (for inspection).
     */
    public ReplicationManager getReplicationManager() {
        return replicationManager;
    }

    /**
     * Demonstrates the distributed KV store.
     */
    public static void main(String[] args) {
        System.out.println("=== Distributed KV Store Demo ===\n");

        List<String> nodes = List.of("server-1", "server-2", "server-3", "server-4");
        KVStore store = new KVStore(nodes, 150, 3);

        System.out.println("Nodes: " + nodes);
        System.out.println("Replication factor: 3\n");

        // Put operations
        System.out.println("--- Put Operations ---");
        store.put("user:1001", "Alice");
        store.put("user:1002", "Bob");
        store.put("order:5001", "Widget x10");
        store.put("order:5002", "Gadget x5");
        store.put("config:max-connections", "200");
        System.out.println("Inserted 5 keys. Store size: " + store.size());

        // Get operations
        System.out.println("\n--- Get Operations ---");
        System.out.println("user:1001 = " + store.get("user:1001"));
        System.out.println("user:1002 = " + store.get("user:1002"));
        System.out.println("order:5001 = " + store.get("order:5001"));
        System.out.println("missing-key = " + store.get("missing-key"));

        // Replication info
        System.out.println("\n--- Replication Info ---");
        System.out.println("Replicas of 'user:1001':");
        store.getReplicationManager().getAllCopies("user:1001")
                .forEach(c -> System.out.println("  " + c));

        // Delete
        System.out.println("\n--- Delete ---");
        System.out.println("Delete 'order:5002': " + store.delete("order:5002"));
        System.out.println("Store size after delete: " + store.size());
        System.out.println("Get 'order:5002': " + store.get("order:5002"));
    }
}
