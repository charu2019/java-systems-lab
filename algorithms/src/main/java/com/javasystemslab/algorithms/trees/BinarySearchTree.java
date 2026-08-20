package com.javasystemslab.algorithms.trees;

import java.util.*;

/**
 * Binary Search Tree (BST) implementation with standard operations.
 * Supports insert, search, delete, traversals, and tree statistics.
 * All operations assume distinct integer keys.
 */
public class BinarySearchTree {

    class Node {
        int key;
        Node left, right;

        Node(int key) {
            this.key = key;
            this.left = null;
            this.right = null;
        }
    }

    private Node root;

    public BinarySearchTree() {
        this.root = null;
    }

    /**
     * Inserts a key into the BST.
     */
    public void insert(int key) {
        root = insertRec(root, key);
    }

    private Node insertRec(Node node, int key) {
        if (node == null) {
            return new Node(key);
        }
        if (key < node.key) {
            node.left = insertRec(node.left, key);
        } else if (key > node.key) {
            node.right = insertRec(node.right, key);
        }
        return node;
    }

    /**
     * Searches for a key in the BST.
     *
     * @return true if the key exists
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
     * Deletes a key from the BST.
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
            // Node with only one child or no child
            if (node.left == null) return node.right;
            if (node.right == null) return node.left;

            // Node with two children: get inorder successor
            node.key = findMin(node.right);
            node.right = deleteRec(node.right, node.key);
        }
        return node;
    }

    /**
     * Returns the minimum key in the BST.
     */
    public int findMin(Node node) {
        int min = node.key;
        while (node.left != null) {
            min = node.left.key;
            node = node.left;
        }
        return min;
    }

    /**
     * Returns the maximum key in the BST.
     */
    public int findMax(Node node) {
        int max = node.key;
        while (node.right != null) {
            max = node.right.key;
            node = node.right;
        }
        return max;
    }

    /**
     * Returns the minimum key in the entire tree.
     */
    public int getMin() {
        if (root == null) throw new NoSuchElementException("Tree is empty");
        return findMin(root);
    }

    /**
     * Returns the maximum key in the entire tree.
     */
    public int getMax() {
        if (root == null) throw new NoSuchElementException("Tree is empty");
        return findMax(root);
    }

    /**
     * Returns the height of the tree (-1 for empty tree).
     */
    public int height() {
        return heightRec(root);
    }

    private int heightRec(Node node) {
        if (node == null) return -1;
        return 1 + Math.max(heightRec(node.left), heightRec(node.right));
    }

    /**
     * Returns the number of nodes in the tree.
     */
    public int size() {
        return sizeRec(root);
    }

    private int sizeRec(Node node) {
        if (node == null) return 0;
        return 1 + sizeRec(node.left) + sizeRec(node.right);
    }

    /**
     * Inorder traversal (left, root, right) - produces sorted order.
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
     * Preorder traversal (root, left, right).
     */
    public List<Integer> preorder() {
        List<Integer> result = new ArrayList<>();
        preorderRec(root, result);
        return result;
    }

    private void preorderRec(Node node, List<Integer> result) {
        if (node == null) return;
        result.add(node.key);
        preorderRec(node.left, result);
        preorderRec(node.right, result);
    }

    /**
     * Postorder traversal (left, right, root).
     */
    public List<Integer> postorder() {
        List<Integer> result = new ArrayList<>();
        postorderRec(root, result);
        return result;
    }

    private void postorderRec(Node node, List<Integer> result) {
        if (node == null) return;
        postorderRec(node.left, result);
        postorderRec(node.right, result);
        result.add(node.key);
    }

    /**
     * Level-order traversal (BFS).
     */
    public List<Integer> levelOrder() {
        List<Integer> result = new ArrayList<>();
        if (root == null) return result;

        Queue<Node> queue = new LinkedList<>();
        queue.offer(root);

        while (!queue.isEmpty()) {
            Node node = queue.poll();
            result.add(node.key);
            if (node.left != null) queue.offer(node.left);
            if (node.right != null) queue.offer(node.right);
        }
        return result;
    }

    /**
     * Checks if the tree is a valid BST.
     */
    public boolean isValidBST() {
        return isValidBSTRec(root, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    private boolean isValidBSTRec(Node node, int min, int max) {
        if (node == null) return true;
        if (node.key <= min || node.key >= max) return false;
        return isValidBSTRec(node.left, min, node.key) && isValidBSTRec(node.right, node.key, max);
    }

    public boolean isEmpty() {
        return root == null;
    }

    public static void main(String[] args) {
        System.out.println("=== Binary Search Tree Demo ===\n");

        BinarySearchTree bst = new BinarySearchTree();
        int[] keys = {50, 30, 70, 20, 40, 60, 80, 10, 25};

        for (int key : keys) {
            bst.insert(key);
        }

        System.out.println("Inserted: " + Arrays.toString(keys));
        System.out.println("Inorder:   " + bst.inorder());
        System.out.println("Preorder:  " + bst.preorder());
        System.out.println("Postorder: " + bst.postorder());
        System.out.println("Level-order: " + bst.levelOrder());
        System.out.println("Height:    " + bst.height());
        System.out.println("Size:      " + bst.size());
        System.out.println("Min:       " + bst.getMin());
        System.out.println("Max:       " + bst.getMax());
        System.out.println("Valid BST: " + bst.isValidBST());

        System.out.println("\nSearch for 40: " + bst.search(40));
        System.out.println("Search for 55: " + bst.search(55));

        System.out.println("\nDelete 20 (leaf):");
        bst.delete(20);
        System.out.println("Inorder: " + bst.inorder());

        System.out.println("Delete 30 (one child):");
        bst.delete(30);
        System.out.println("Inorder: " + bst.inorder());

        System.out.println("Delete 50 (two children):");
        bst.delete(50);
        System.out.println("Inorder: " + bst.inorder());
    }
}
