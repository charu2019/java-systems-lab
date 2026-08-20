package com.javasystemslab.algorithms.graphs;

import java.util.*;

/**
 * Topological sorting algorithms for directed acyclic graphs (DAGs).
 * Provides both Kahn's algorithm (BFS-based) and DFS-based approaches.
 */
public class TopologicalSort {

    private final Map<Integer, List<Integer>> adjacencyList;

    public TopologicalSort() {
        this.adjacencyList = new HashMap<>();
    }

    public void addEdge(int source, int destination) {
        adjacencyList.computeIfAbsent(source, k -> new ArrayList<>()).add(destination);
        adjacencyList.putIfAbsent(destination, new ArrayList<>());
    }

    /**
     * Topological sort using Kahn's algorithm (BFS-based).
     * Processes vertices with zero in-degree first, iteratively removing edges.
     *
     * @return topologically sorted list, or empty list if cycle exists
     */
    public List<Integer> kahnsAlgorithm() {
        Map<Integer, Integer> inDegree = new HashMap<>();
        for (int v : adjacencyList.keySet()) {
            inDegree.putIfAbsent(v, 0);
            for (int neighbor : adjacencyList.get(v)) {
                inDegree.merge(neighbor, 1, Integer::sum);
            }
        }

        Queue<Integer> queue = new LinkedList<>();
        for (var entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.offer(entry.getKey());
            }
        }

        List<Integer> result = new ArrayList<>();
        while (!queue.isEmpty()) {
            int vertex = queue.poll();
            result.add(vertex);

            for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
                int newDegree = inDegree.merge(neighbor, -1, Integer::sum);
                if (newDegree == 0) {
                    queue.offer(neighbor);
                }
            }
        }

        if (result.size() != adjacencyList.size()) {
            return List.of();
        }
        return result;
    }

    /**
     * Topological sort using DFS-based approach.
     * Uses a stack to reverse the finishing order of DFS.
     *
     * @return topologically sorted list, or empty list if cycle exists
     */
    public List<Integer> dfsBasedSort() {
        Deque<Integer> stack = new ArrayDeque<>();
        Set<Integer> visited = new HashSet<>();
        Set<Integer> inStack = new HashSet<>();
        boolean[] hasCycle = {false};

        for (int vertex : adjacencyList.keySet()) {
            if (!visited.contains(vertex)) {
                dfsTopological(vertex, visited, inStack, stack, hasCycle);
                if (hasCycle[0]) {
                    return List.of();
                }
            }
        }

        List<Integer> result = new ArrayList<>();
        while (!stack.isEmpty()) {
            result.add(stack.pop());
        }
        return result;
    }

    private void dfsTopological(int vertex, Set<Integer> visited, Set<Integer> inStack,
                                 Deque<Integer> stack, boolean[] hasCycle) {
        if (hasCycle[0]) return;
        if (inStack.contains(vertex)) {
            hasCycle[0] = true;
            return;
        }
        if (visited.contains(vertex)) return;

        visited.add(vertex);
        inStack.add(vertex);

        for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
            dfsTopological(neighbor, visited, inStack, stack, hasCycle);
        }

        inStack.remove(vertex);
        stack.push(vertex);
    }

    /**
     * Checks if the graph is a DAG (no cycles).
     */
    public boolean isDAG() {
        return !kahnsAlgorithm().isEmpty();
    }

    public static void main(String[] args) {
        System.out.println("=== Topological Sort Demo ===\n");

        TopologicalSort ts = new TopologicalSort();
        ts.addEdge(5, 0);
        ts.addEdge(5, 2);
        ts.addEdge(4, 0);
        ts.addEdge(4, 1);
        ts.addEdge(2, 3);
        ts.addEdge(3, 1);

        System.out.println("Graph edges: 5->0, 5->2, 4->0, 4->1, 2->3, 3->1");
        System.out.println("Is DAG: " + ts.isDAG());
        System.out.println("Kahn's algorithm: " + ts.kahnsAlgorithm());
        System.out.println("DFS-based sort:   " + ts.dfsBasedSort());

        // Graph with cycle
        TopologicalSort cyclic = new TopologicalSort();
        cyclic.addEdge(0, 1);
        cyclic.addEdge(1, 2);
        cyclic.addEdge(2, 0);

        System.out.println("\nCyclic graph: 0->1, 1->2, 2->0");
        System.out.println("Is DAG: " + cyclic.isDAG());
        System.out.println("Kahn's algorithm: " + cyclic.kahnsAlgorithm());
        System.out.println("DFS-based sort:   " + cyclic.dfsBasedSort());
    }
}
