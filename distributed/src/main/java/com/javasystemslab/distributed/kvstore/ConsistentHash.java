package com.javasystemslab.distributed.kvstore;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeMap;

/**
 * Consistent hashing ring implementation for distributed key-value stores.
 * Uses virtual nodes for better distribution across physical nodes.
 * Hash space is mapped to a 64-bit long range [0, 2^64).
 */
public class ConsistentHash {

    private final TreeMap<Long, String> ring = new TreeMap<>();
    private final int virtualNodes;
    private final List<String> physicalNodes = new ArrayList<>();

    /**
     * Creates a consistent hash ring with the specified number of virtual nodes per physical node.
     *
     * @param virtualNodes number of virtual nodes per physical node
     */
    public ConsistentHash(int virtualNodes) {
        if (virtualNodes < 1) {
            throw new IllegalArgumentException("Virtual nodes must be at least 1");
        }
        this.virtualNodes = virtualNodes;
    }

    /**
     * Adds a physical node to the hash ring, along with its virtual nodes.
     *
     * @param node the node identifier
     */
    public synchronized void addNode(String node) {
        if (node == null || node.isBlank()) {
            throw new IllegalArgumentException("Node identifier must not be null or blank");
        }
        if (physicalNodes.contains(node)) {
            return;
        }
        physicalNodes.add(node);
        for (int i = 0; i < virtualNodes; i++) {
            long hash = hash(node + "#VN" + i);
            ring.put(hash, node);
        }
    }

    /**
     * Removes a physical node and all its virtual nodes from the hash ring.
     *
     * @param node the node identifier
     */
    public synchronized void removeNode(String node) {
        if (node == null || !physicalNodes.remove(node)) {
            return;
        }
        for (int i = 0; i < virtualNodes; i++) {
            long hash = hash(node + "#VN" + i);
            ring.remove(hash);
        }
    }

    /**
     * Returns the node responsible for the given key.
     *
     * @param key the key to look up
     * @return the node identifier responsible for the key
     * @throws IllegalStateException if the ring is empty
     */
    public String getNode(String key) {
        if (ring.isEmpty()) {
            throw new IllegalStateException("Hash ring is empty; add at least one node");
        }
        long hash = hash(key);
        Long floorKey = ring.floorKey(hash);
        if (floorKey == null) {
            // Wrap around to the first entry in the ring
            floorKey = ring.firstKey();
        }
        return ring.get(floorKey);
    }

    /**
     * Returns the N nodes responsible for the given key (for replication).
     * The first node is the primary; subsequent nodes are replicas on distinct physical nodes.
     *
     * @param key  the key to look up
     * @param count number of distinct physical nodes to return
     * @return list of node identifiers
     */
    public synchronized List<String> getNodes(String key, int count) {
        if (ring.isEmpty()) {
            throw new IllegalStateException("Hash ring is empty; add at least one node");
        }
        List<String> result = new ArrayList<>();
        long hash = hash(key);
        Long startKey = ring.floorKey(hash);
        if (startKey == null) {
            startKey = ring.firstKey();
        }

        var tailMap = ring.tailMap(startKey, true);
        var headMap = ring.headMap(startKey, false);

        // Iterate through the ring, collecting distinct physical nodes
        for (Long hk : tailMap.keySet()) {
            String node = ring.get(hk);
            if (!result.contains(node)) {
                result.add(node);
                if (result.size() >= count) break;
            }
        }
        if (result.size() < count) {
            for (Long hk : headMap.keySet()) {
                String node = ring.get(hk);
                if (!result.contains(node)) {
                    result.add(node);
                    if (result.size() >= count) break;
                }
            }
        }
        return result;
    }

    /**
     * Returns the number of physical nodes on the ring.
     */
    public int getPhysicalNodeCount() {
        return physicalNodes.size();
    }

    /**
     * Returns an unmodifiable view of all physical nodes.
     */
    public List<String> getPhysicalNodes() {
        return List.copyOf(physicalNodes);
    }

    /**
     * Computes a 64-bit hash using MD5, truncated to 8 bytes.
     *
     * @param key the string to hash
     * @return a long hash value
     */
    private long hash(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(key.getBytes(StandardCharsets.UTF_8));
            long hash = 0;
            for (int i = 0; i < 8; i++) {
                hash = (hash << 8) | (digest[i] & 0xFF);
            }
            return hash;
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("MD5 algorithm not available", e);
        }
    }

    /**
     * Demonstrates consistent hashing behavior.
     */
    public static void main(String[] args) {
        ConsistentHash ring = new ConsistentHash(150);
        ring.addNode("node-1");
        ring.addNode("node-2");
        ring.addNode("node-3");

        System.out.println("=== Consistent Hashing Demo ===");
        System.out.println("Physical nodes: " + ring.getPhysicalNodes());
        System.out.println("Total ring positions (virtual nodes): " + (ring.ring.size()));
        System.out.println();

        String[] keys = {"user:1001", "user:1002", "order:5001", "session:abc", "product:99"};
        for (String key : keys) {
            System.out.printf("  %-16s -> %s%n", key, ring.getNode(key));
        }

        System.out.println("\n--- Removing node-2 ---");
        ring.removeNode("node-2");
        System.out.println("Physical nodes: " + ring.getPhysicalNodes());
        for (String key : keys) {
            System.out.printf("  %-16s -> %s%n", key, ring.getNode(key));
        }

        System.out.println("\n--- Replication (3 replicas) ---");
        for (String key : keys) {
            System.out.printf("  %-16s -> %s%n", key, ring.getNodes(key, 3));
        }
    }
}
