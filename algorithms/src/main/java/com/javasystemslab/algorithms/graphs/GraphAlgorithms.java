package com.javasystemslab.algorithms.graphs;

import java.util.*;

/**
 * Collection of fundamental graph algorithms operating on adjacency list graphs.
 * Supports BFS, DFS, cycle detection, and connected components analysis.
 */
public class GraphAlgorithms {

    private final Map<Integer, List<Integer>> adjacencyList;
    private final boolean directed;

    public GraphAlgorithms(boolean directed) {
        this.adjacencyList = new HashMap<>();
        this.directed = directed;
    }

    public GraphAlgorithms() {
        this(false);
    }

    public void addEdge(int source, int destination) {
        adjacencyList.computeIfAbsent(source, k -> new ArrayList<>()).add(destination);
        if (!directed) {
            adjacencyList.computeIfAbsent(destination, k -> new ArrayList<>()).add(source);
        }
    }

    public void addVertex(int vertex) {
        adjacencyList.putIfAbsent(vertex, new ArrayList<>());
    }

    public Map<Integer, List<Integer>> getAdjacencyList() {
        return Collections.unmodifiableMap(adjacencyList);
    }

    /**
     * Breadth-First Search traversal from a given source vertex.
     *
     * @param source starting vertex
     * @return list of vertices in BFS order
     */
    public List<Integer> bfs(int source) {
        List<Integer> result = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();
        Queue<Integer> queue = new LinkedList<>();

        visited.add(source);
        queue.offer(source);

        while (!queue.isEmpty()) {
            int vertex = queue.poll();
            result.add(vertex);

            for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
                if (visited.add(neighbor)) {
                    queue.offer(neighbor);
                }
            }
        }
        return result;
    }

    /**
     * Depth-First Search traversal (iterative) from a given source vertex.
     *
     * @param source starting vertex
     * @return list of vertices in DFS order
     */
    public List<Integer> dfs(int source) {
        List<Integer> result = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();
        Deque<Integer> stack = new ArrayDeque<>();

        stack.push(source);

        while (!stack.isEmpty()) {
            int vertex = stack.pop();
            if (visited.add(vertex)) {
                result.add(vertex);
                List<Integer> neighbors = adjacencyList.getOrDefault(vertex, List.of());
                for (int i = neighbors.size() - 1; i >= 0; i--) {
                    if (!visited.contains(neighbors.get(i))) {
                        stack.push(neighbors.get(i));
                    }
                }
            }
        }
        return result;
    }

    /**
     * Recursive DFS traversal.
     */
    public List<Integer> dfsRecursive(int source) {
        List<Integer> result = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();
        dfsHelper(source, visited, result);
        return result;
    }

    private void dfsHelper(int vertex, Set<Integer> visited, List<Integer> result) {
        if (!visited.add(vertex)) return;
        result.add(vertex);
        for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
            dfsHelper(neighbor, visited, result);
        }
    }

    /**
     * Detects whether the graph contains a cycle.
     *
     * @return true if a cycle exists
     */
    public boolean hasCycle() {
        Set<Integer> visited = new HashSet<>();
        Set<Integer> recursionStack = new HashSet<>();

        for (int vertex : adjacencyList.keySet()) {
            if (!visited.contains(vertex)) {
                if (hasCycleDFS(vertex, visited, recursionStack)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasCycleDFS(int vertex, Set<Integer> visited, Set<Integer> recursionStack) {
        if (recursionStack.contains(vertex)) return true;
        if (visited.contains(vertex)) return false;

        visited.add(vertex);
        recursionStack.add(vertex);

        for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
            if (hasCycleDFS(neighbor, visited, recursionStack)) {
                return true;
            }
        }
        recursionStack.remove(vertex);
        return false;
    }

    /**
     * Detects cycles in an undirected graph using DFS.
     */
    public boolean hasCycleUndirected() {
        Set<Integer> visited = new HashSet<>();

        for (int vertex : adjacencyList.keySet()) {
            if (!visited.contains(vertex)) {
                if (hasCycleUndirectedDFS(vertex, -1, visited)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasCycleUndirectedDFS(int vertex, int parent, Set<Integer> visited) {
        visited.add(vertex);
        for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
            if (!visited.contains(neighbor)) {
                if (hasCycleUndirectedDFS(neighbor, vertex, visited)) {
                    return true;
                }
            } else if (neighbor != parent) {
                return true;
            }
        }
        return false;
    }

    /**
     * Finds all connected components in the graph.
     *
     * @return list of sets, each representing a connected component
     */
    public List<Set<Integer>> connectedComponents() {
        List<Set<Integer>> components = new ArrayList<>();
        Set<Integer> visited = new HashSet<>();

        for (int vertex : adjacencyList.keySet()) {
            if (!visited.contains(vertex)) {
                Set<Integer> component = new LinkedHashSet<>();
                bfsComponent(vertex, visited, component);
                components.add(component);
            }
        }
        return components;
    }

    private void bfsComponent(int source, Set<Integer> visited, Set<Integer> component) {
        Queue<Integer> queue = new LinkedList<>();
        visited.add(source);
        queue.offer(source);

        while (!queue.isEmpty()) {
            int vertex = queue.poll();
            component.add(vertex);
            for (int neighbor : adjacencyList.getOrDefault(vertex, List.of())) {
                if (visited.add(neighbor)) {
                    queue.offer(neighbor);
                }
            }
        }
    }

    /**
     * Counts connected components.
     */
    public int connectedComponentCount() {
        return connectedComponents().size();
    }

    /**
     * Checks if the graph is connected (single component).
     */
    public boolean isConnected() {
        return connectedComponentCount() == 1;
    }

    /**
     * Returns a topological ordering for a directed acyclic graph using Kahn's algorithm.
     *
     * @return topologically sorted list, empty if cycle exists
     */
    public List<Integer> topologicalSort() {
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
                inDegree.merge(neighbor, -1, Integer::sum);
                if (inDegree.get(neighbor) == 0) {
                    queue.offer(neighbor);
                }
            }
        }

        return result.size() == adjacencyList.size() ? result : List.of();
    }

    public static void main(String[] args) {
        System.out.println("=== Graph Algorithms Demo ===\n");

        // Build a directed graph
        GraphAlgorithms graph = new GraphAlgorithms(true);
        graph.addEdge(0, 1);
        graph.addEdge(0, 2);
        graph.addEdge(1, 3);
        graph.addEdge(2, 4);
        graph.addEdge(3, 4);
        graph.addEdge(4, 5);

        System.out.println("Directed graph: 0->1, 0->2, 1->3, 2->4, 3->4, 4->5");
        System.out.println("BFS from 0: " + graph.bfs(0));
        System.out.println("DFS from 0: " + graph.dfs(0));
        System.out.println("DFS (recursive) from 0: " + graph.dfsRecursive(0));
        System.out.println("Has cycle: " + graph.hasCycle());
        System.out.println("Topological sort: " + graph.topologicalSort());

        // Build undirected graph with multiple components
        GraphAlgorithms undirected = new GraphAlgorithms(false);
        undirected.addEdge(0, 1);
        undirected.addEdge(1, 2);
        undirected.addEdge(2, 0);
        undirected.addEdge(3, 4);
        undirected.addEdge(5, 6);

        System.out.println("\nUndirected graph: {0-1, 1-2, 2-0}, {3-4}, {5-6}");
        System.out.println("Has cycle (undirected): " + undirected.hasCycleUndirected());
        System.out.println("Connected components: " + undirected.connectedComponents());
        System.out.println("Component count: " + undirected.connectedComponentCount());
        System.out.println("Is connected: " + undirected.isConnected());
    }
}
