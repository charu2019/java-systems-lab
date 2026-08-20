package com.javasystemslab.algorithms.advanced;

import java.util.*;

/**
 * Disjoint Set Union (Union-Find) with path compression and union by rank.
 * Supports near O(1) amortized find and union operations.
 * Also implements Kruskal's MST algorithm.
 */
public class UnionFind {

    private final int[] parent;
    private final int[] rank;
    private int components;

    public UnionFind(int n) {
        parent = new int[n];
        rank = new int[n];
        components = n;
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }
    }

    /**
     * Finds the representative with path compression.
     */
    public int find(int x) {
        if (parent[x] != x) {
            parent[x] = find(parent[x]);
        }
        return parent[x];
    }

    /**
     * Unites sets by rank. Returns true if union was performed.
     */
    public boolean union(int x, int y) {
        int rootX = find(x);
        int rootY = find(y);
        if (rootX == rootY) return false;

        if (rank[rootX] < rank[rootY]) {
            parent[rootX] = rootY;
        } else if (rank[rootX] > rank[rootY]) {
            parent[rootY] = rootX;
        } else {
            parent[rootY] = rootX;
            rank[rootX]++;
        }
        components--;
        return true;
    }

    public boolean connected(int x, int y) {
        return find(x) == find(y);
    }

    public int getComponentCount() {
        return components;
    }

    public int getSetSize(int x) {
        int root = find(x);
        int size = 0;
        for (int i = 0; i < parent.length; i++) {
            if (find(i) == root) size++;
        }
        return size;
    }

    public Map<Integer, List<Integer>> getComponents() {
        Map<Integer, List<Integer>> map = new HashMap<>();
        for (int i = 0; i < parent.length; i++) {
            int root = find(i);
            map.computeIfAbsent(root, k -> new ArrayList<>()).add(i);
        }
        return map;
    }

    public record MSTEdge(int source, int destination, double weight) {}

    /**
     * Kruskal's algorithm to find the Minimum Spanning Tree.
     *
     * @param numVertices number of vertices
     * @param edges       list of edges with weights
     * @return list of MST edges, empty if graph is disconnected
     */
    public static List<MSTEdge> kruskalMST(int numVertices, List<MSTEdge> edges) {
        List<MSTEdge> sorted = new ArrayList<>(edges);
        sorted.sort(Comparator.comparingDouble(MSTEdge::weight));

        UnionFind uf = new UnionFind(numVertices);
        List<MSTEdge> mst = new ArrayList<>();
        double totalWeight = 0;

        for (MSTEdge edge : sorted) {
            if (uf.union(edge.source(), edge.destination())) {
                mst.add(edge);
                totalWeight += edge.weight();
                if (mst.size() == numVertices - 1) break;
            }
        }

        if (mst.size() != numVertices - 1) {
            return List.of();
        }

        System.out.printf("Total MST weight: %.1f%n", totalWeight);
        return mst;
    }

    public static void main(String[] args) {
        System.out.println("=== Union-Find Demo ===\n");

        UnionFind uf = new UnionFind(8);
        System.out.println("Initial components: " + uf.getComponentCount());

        uf.union(0, 1);
        uf.union(2, 3);
        uf.union(4, 5);
        uf.union(6, 7);
        System.out.println("After unions: {0,1}, {2,3}, {4,5}, {6,7}");
        System.out.println("Components: " + uf.getComponentCount());

        uf.union(1, 3);
        uf.union(5, 7);
        System.out.println("\nAfter union(1,3) and union(5,7):");
        System.out.println("Components: " + uf.getComponentCount());
        System.out.println("Connected(0, 3): " + uf.connected(0, 3));
        System.out.println("Connected(0, 4): " + uf.connected(0, 4));

        uf.union(3, 5);
        System.out.println("\nAfter union(3,5):");
        System.out.println("Components: " + uf.getComponentCount());
        System.out.println("Connected(0, 6): " + uf.connected(0, 6));
        System.out.println("Set size(0): " + uf.getSetSize(0));
        System.out.println("All components: " + uf.getComponents());

        // Kruskal's MST
        System.out.println("\n--- Kruskal's MST ---");
        List<MSTEdge> edges = List.of(
            new MSTEdge(0, 1, 4.0),
            new MSTEdge(0, 2, 2.0),
            new MSTEdge(1, 2, 1.0),
            new MSTEdge(1, 3, 5.0),
            new MSTEdge(2, 3, 8.0),
            new MSTEdge(2, 4, 10.0),
            new MSTEdge(3, 4, 2.0),
            new MSTEdge(3, 5, 6.0),
            new MSTEdge(4, 5, 3.0)
        );

        System.out.println("Edges: " + edges.size());
        List<MSTEdge> mst = UnionFind.kruskalMST(6, edges);
        System.out.println("MST edges: " + mst);
    }
}
