package com.javasystemslab.algorithms.trees;

import java.util.*;

/**
 * Self-balancing AVL Tree implementation.
 * Maintains balance factor of each node within [-1, 1] through rotations.
 * All operations guarantee O(log n) time complexity.
 */
public class AVLTree {

    class Node {
        int key;
        int height;
        Node left, right;

        Node(int key) {
            this.key = key;
            this.height = 1;
            this.left = null;
            this.right = null;
        }
    }

    private Node root;

    public AVLTree() {
        this.root = null;
    }

    private int height(Node node) {
        return node == null ? 0 : node.height;
    }

    private int getBalance(Node node) {
        return node == null ? 0 : height(node.left) - height(node.right);
    }

    private void updateHeight(Node node) {
        if (node != null) {
            node.height = 1 + Math.max(height(node.left), height(node.right));
        }
    }

    /**
     * Right rotation (LL case).
     *
     *        y           x
     *       / \         / \
     *      x   C  =>   A   y
     *     / \             / \
     *    A   B           B   C
     */
    private Node rightRotate(Node y) {
        Node x = y.left;
        Node B = x.right;

        x.right = y;
        y.left = B;

        updateHeight(y);
        updateHeight(x);
        return x;
    }

    /**
     * Left rotation (RR case).
     *
     *      x             y
     *     / \           / \
     *    A   y    =>   x   C
     *       / \       / \
     *      B   C     A   B
     */
    private Node leftRotate(Node x) {
        Node y = x.right;
        Node B = y.left;

        y.left = x;
        x.right = B;

        updateHeight(x);
        updateHeight(y);
        return y;
    }

    /**
     * Left-Right rotation (LR case).
     */
    private Node leftRightRotate(Node node) {
        node.left = leftRotate(node.left);
        return rightRotate(node);
    }

    /**
     * Right-Left rotation (RL case).
     */
    private Node rightLeftRotate(Node node) {
        node.right = rightRotate(node.right);
        return leftRotate(node);
    }

    /**
     * Balances a node if its balance factor is outside [-1, 1].
     */
    private Node balance(Node node) {
        updateHeight(node);
        int balanceFactor = getBalance(node);

        // Left heavy
        if (balanceFactor > 1) {
            if (getBalance(node.left) < 0) {
                node = leftRightRotate(node);
            } else {
                node = rightRotate(node);
            }
        }
        // Right heavy
        if (balanceFactor < -1) {
            if (getBalance(node.right) > 0) {
                node = rightLeftRotate(node);
            } else {
                node = leftRotate(node);
            }
        }
        return node;
    }

    /**
     * Inserts a key into the AVL tree.
     */
    public void insert(int key) {
        root = insertRec(root, key);
    }

    private Node insertRec(Node node, int key) {
        if (node == null) return new Node(key);

        if (key < node.key) {
            node.left = insertRec(node.left, key);
        } else if (key > node.key) {
            node.right = insertRec(node.right, key);
        } else {
            return node; // Duplicates not allowed
        }

        return balance(node);
    }

    /**
     * Deletes a key from the AVL tree.
     */
    public void delete(int key) {
        root = deleteRec(root, key);
    }

    private Node deleteRec(Node node, int key) {
        if (node == null) return null;

        if (key < node.key) {
            node.left = deleteRec(node.left, key);
        } else if (key > node.key) {
            node.right = deleteRec(node.right, key);
        } else {
            if (node.left == null || node.right == null) {
                node = (node.left != null) ? node.left : node.right;
                if (node == null) return null;
            } else {
                Node successor = findMinNode(node.right);
                node.key = successor.key;
                node.right = deleteRec(node.right, successor.key);
            }
        }
        return balance(node);
    }

    private Node findMinNode(Node node) {
        while (node.left != null) {
            node = node.left;
        }
        return node;
    }

    /**
     * Searches for a key in the AVL tree.
     */
    public boolean search(int key) {
        return searchRec(root, key);
    }

    private boolean searchRec(Node node, int key) {
        if (node == null) return false;
        if (key == node.key) return true;
        return key < node.key ? searchRec(node.left, key) : searchRec(node.right, key);
    }

    /**
     * Inorder traversal - produces sorted order.
     */
    public List<Integer> inorder() {
        List<Integer> result = new ArrayList<>();
        inorderRec(root, result);
        return result;
    }

    private void inorderRec(Node node, List<Integer> result) {
        if (node == null) return;
        inorderRec(node.left, result);
        result.add(node.key);
        inorderRec(node.right, result);
    }

    /**
     * Returns the height of the tree.
     */
    public int height() {
        return height(root);
    }

    /**
     * Returns the number of nodes.
     */
    public int size() {
        return sizeRec(root);
    }

    private int sizeRec(Node node) {
        if (node == null) return 0;
        return 1 + sizeRec(node.left) + sizeRec(node.right);
    }

    /**
     * Returns the balance factor of a given key's node.
     */
    public int getBalanceFactor(int key) {
        Node node = findNode(root, key);
        return node == null ? 0 : getBalance(node);
    }

    private Node findNode(Node node, int key) {
        if (node == null || node.key == key) return node;
        return key < node.key ? findNode(node.left, key) : findNode(node.right, key);
    }

    public boolean isEmpty() {
        return root == null;
    }

    public static void main(String[] args) {
        System.out.println("=== AVL Tree Demo ===\n");

        AVLTree avl = new AVLTree();
        int[] keys = {10, 20, 30, 40, 50, 25};

        System.out.println("Inserting: " + Arrays.toString(keys));
        for (int key : keys) {
            avl.insert(key);
            System.out.println("Inserted " + key + " - Height: " + avl.height() +
                " - Inorder: " + avl.inorder());
        }

        System.out.println("\nFinal inorder: " + avl.inorder());
        System.out.println("Height: " + avl.height());
        System.out.println("Size: " + avl.size());

        System.out.println("\nBalance factors:");
        for (int key : keys) {
            System.out.println("  " + key + ": " + avl.getBalanceFactor(key));
        }

        System.out.println("\nSearch for 25: " + avl.search(25));
        System.out.println("Search for 35: " + avl.search(35));

        System.out.println("\nDelete 30:");
        avl.delete(30);
        System.out.println("Inorder: " + avl.inorder());
        System.out.println("Height: " + avl.height());

        System.out.println("Delete 40:");
        avl.delete(40);
        System.out.println("Inorder: " + avl.inorder());
        System.out.println("Height: " + avl.height());
    }
}
