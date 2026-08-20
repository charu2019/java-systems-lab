package com.javasystemslab.algorithms.graphs;

import java.util.*;

/**
 * Dijkstra's single-source shortest path algorithm.
 * Finds shortest distances and paths from a source vertex to all other vertices
 * in a weighted graph with non-negative edge weights.
 * Uses a priority queue (min-heap) for efficient vertex selection.
 */
public class DijkstraShortestPath {

    private final Map<Integer, List<WeightedGraph.WeightedEdge>> adjacencyList;
    private final int numVertices;

    public DijkstraShortestPath(WeightedGraph graph) {
        this.numVertices = graph.getNumVertices();
        this.adjacencyList = new HashMap<>();
        for (int i = 0; i < numVertices; i++) {
            adjacencyList.put(i, new ArrayList<>());
        }
        for (WeightedGraph.Edge edge : graph.getEdges()) {
            adjacencyList.computeIfAbsent(edge.source(), k -> new ArrayList<>())
                .add(new WeightedGraph.WeightedEdge(edge.destination(), edge.weight()));
        }
    }

    public record DijkstraResult(double[] distances, int[] predecessors) {}

    /**
     * Computes shortest distances from source to all reachable vertices.
     *
     * @param source the source vertex
     * @return result containing distances and predecessors arrays
     */
    public DijkstraResult shortestPaths(int source) {
        double[] distances = new double[numVertices];
        int[] predecessors = new int[numVertices];
        Arrays.fill(distances, Double.MAX_VALUE);
        Arrays.fill(predecessors, -1);
        distances[source] = 0;

        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        pq.offer(new double[]{0, source});

        while (!pq.isEmpty()) {
            double[] current = pq.poll();
            double dist = current[0];
            int u = (int) current[1];

            if (dist > distances[u]) continue;

            for (WeightedGraph.WeightedEdge edge : adjacencyList.getOrDefault(u, List.of())) {
                int v = edge.to();
                double newDist = dist + edge.weight();
                if (newDist < distances[v]) {
                    distances[v] = newDist;
                    predecessors[v] = u;
                    pq.offer(new double[]{newDist, v});
                }
            }
        }

        return new DijkstraResult(distances, predecessors);
    }

    /**
     * Reconstructs the shortest path from source to a target vertex.
     *
     * @param predecessors predecessor array from shortestPaths
     * @param source source vertex
     * @param target target vertex
     * @return list representing the path, empty if no path exists
     */
    public List<Integer> getPath(int[] predecessors, int source, int target) {
        if (predecessors[target] == -1 && target != source) {
            return List.of();
        }
        List<Integer> path = new ArrayList<>();
        int current = target;
        while (current != -1) {
            path.add(current);
            current = predecessors[current];
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Returns the shortest distance from source to target.
     */
    public double getShortestDistance(double[] distances, int target) {
        return distances[target];
    }

    public static void main(String[] args) {
        System.out.println("=== Dijkstra's Shortest Path Demo ===\n");

        WeightedGraph graph = new WeightedGraph(6, true);
        graph.addEdge(0, 1, 4.0);
        graph.addEdge(0, 2, 2.0);
        graph.addEdge(1, 2, 1.0);
        graph.addEdge(1, 3, 5.0);
        graph.addEdge(2, 3, 8.0);
        graph.addEdge(2, 4, 10.0);
        graph.addEdge(3, 4, 2.0);
        graph.addEdge(3, 5, 6.0);
        graph.addEdge(4, 5, 3.0);

        System.out.println(graph);

        DijkstraShortestPath dijkstra = new DijkstraShortestPath(graph);
        DijkstraShortestPath.DijkstraResult result = dijkstra.shortestPaths(0);

        System.out.println("Shortest distances from vertex 0:");
        double[] dist = result.distances();
        int[] pred = result.predecessors();
        for (int i = 0; i < dist.length; i++) {
            System.out.println("  0 -> " + i + " = " + (dist[i] == Double.MAX_VALUE ? "INF" : dist[i]));
        }

        System.out.println("\nShortest paths from vertex 0:");
        for (int i = 0; i < dist.length; i++) {
            List<Integer> path = dijkstra.getPath(pred, 0, i);
            System.out.println("  0 -> " + i + ": " + path);
        }
    }
}
