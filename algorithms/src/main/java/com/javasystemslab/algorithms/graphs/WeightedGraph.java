package com.javasystemslab.algorithms.graphs;

import java.util.*;

/**
 * Weighted graph representation using edge lists and adjacency lists with weights.
 * Supports both directed and undirected weighted graphs.
 */
public class WeightedGraph {

    public record Edge(int source, int destination, double weight) {
        @Override
        public String toString() {
            return source + " -> " + destination + " (weight=" + weight + ")";
        }
    }

    private final List<Edge> edges;
    private final Map<Integer, List<WeightedEdge>> adjacencyList;
    private final int numVertices;
    private final boolean directed;

    public record WeightedEdge(int to, double weight) {}

    public WeightedGraph(int numVertices, boolean directed) {
        this.numVertices = numVertices;
        this.directed = directed;
        this.edges = new ArrayList<>();
        this.adjacencyList = new HashMap<>();
        for (int i = 0; i < numVertices; i++) {
            adjacencyList.put(i, new ArrayList<>());
        }
    }

    public WeightedGraph(int numVertices) {
        this(numVertices, false);
    }

    /**
     * Adds a weighted edge to the graph.
     */
    public void addEdge(int source, int destination, double weight) {
        edges.add(new Edge(source, destination, weight));
        adjacencyList.computeIfAbsent(source, k -> new ArrayList<>()).add(new WeightedEdge(destination, weight));
        if (!directed) {
            adjacencyList.computeIfAbsent(destination, k -> new ArrayList<>()).add(new WeightedEdge(source, weight));
        }
    }

    /**
     * Returns all edges in the graph.
     */
    public List<Edge> getEdges() {
        return Collections.unmodifiableList(edges);
    }

    /**
     * Returns weighted neighbors of a vertex.
     */
    public List<WeightedEdge> getNeighbors(int vertex) {
        return adjacencyList.getOrDefault(vertex, List.of());
    }

    /**
     * Returns the number of vertices.
     */
    public int getNumVertices() {
        return numVertices;
    }

    /**
     * Returns the number of edges.
     */
    public int getNumEdges() {
        return edges.size();
    }

    /**
     * Returns the weight between two vertices, or Double.MAX_VALUE if no edge exists.
     */
    public double getWeight(int source, int destination) {
        for (WeightedEdge edge : adjacencyList.getOrDefault(source, List.of())) {
            if (edge.to() == destination) {
                return edge.weight();
            }
        }
        return Double.MAX_VALUE;
    }

    /**
     * Returns the adjacency matrix representation.
     */
    public double[][] toAdjacencyMatrix() {
        double[][] matrix = new double[numVertices][numVertices];
        for (int i = 0; i < numVertices; i++) {
            Arrays.fill(matrix[i], Double.MAX_VALUE);
            matrix[i][i] = 0;
        }
        for (Edge edge : edges) {
            matrix[edge.source()][edge.destination()] = edge.weight();
            if (!directed) {
                matrix[edge.destination()][edge.source()] = edge.weight();
            }
        }
        return matrix;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("WeightedGraph (").append(directed ? "directed" : "undirected")
          .append(", ").append(numVertices).append(" vertices, ")
          .append(edges.size()).append(" edges)\n");
        for (int v : adjacencyList.keySet()) {
            sb.append("  ").append(v).append(" -> ");
            List<WeightedEdge> neighbors = adjacencyList.get(v);
            if (neighbors.isEmpty()) {
                sb.append("[]");
            } else {
                sb.append("[");
                for (int i = 0; i < neighbors.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(neighbors.get(i).to()).append("(").append(neighbors.get(i).weight()).append(")");
                }
                sb.append("]");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        System.out.println("=== Weighted Graph Demo ===\n");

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
        System.out.println("Edges:");
        for (WeightedGraph.Edge e : graph.getEdges()) {
            System.out.println("  " + e);
        }
        System.out.println("\nNeighbors of vertex 2:");
        for (WeightedGraph.WeightedEdge e : graph.getNeighbors(2)) {
            System.out.println("  -> " + e.to() + " (weight=" + e.weight() + ")");
        }
        System.out.println("\nWeight(0,1) = " + graph.getWeight(0, 1));
        System.out.println("Weight(0,3) = " + graph.getWeight(0, 3) + " (no direct edge)");
    }
}
