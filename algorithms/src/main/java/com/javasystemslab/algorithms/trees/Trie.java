package com.javasystemslab.algorithms.trees;

import java.util.*;

/**
 * Trie (Prefix Tree) data structure for efficient string operations.
 * Supports insert, search, prefix matching, deletion, and autocomplete.
 * Each node represents a single character; paths from root to marked nodes form words.
 */
public class Trie {

    class TrieNode {
        Map<Character, TrieNode> children;
        boolean isEndOfWord;

        TrieNode() {
            this.children = new HashMap<>();
            this.isEndOfWord = false;
        }
    }

    private final TrieNode root;

    public Trie() {
        this.root = new TrieNode();
    }

    /**
     * Inserts a word into the trie.
     */
    public void insert(String word) {
        TrieNode current = root;
        for (char c : word.toCharArray()) {
            current.children.putIfAbsent(c, new TrieNode());
            current = current.children.get(c);
        }
        current.isEndOfWord = true;
    }

    /**
     * Returns true if the exact word exists in the trie.
     */
    public boolean search(String word) {
        TrieNode node = findNode(word);
        return node != null && node.isEndOfWord;
    }

    /**
     * Returns true if any word in the trie starts with the given prefix.
     */
    public boolean startsWith(String prefix) {
        return findNode(prefix) != null;
    }

    private TrieNode findNode(String prefix) {
        TrieNode current = root;
        for (char c : prefix.toCharArray()) {
            if (!current.children.containsKey(c)) {
                return null;
            }
            current = current.children.get(c);
        }
        return current;
    }

    /**
     * Deletes a word from the trie.
     *
     * @return true if the word was found and deleted
     */
    public boolean delete(String word) {
        return deleteRec(root, word, 0);
    }

    private boolean deleteRec(TrieNode node, String word, int index) {
        if (node == null) return false;

        if (index == word.length()) {
            if (!node.isEndOfWord) return false;
            node.isEndOfWord = false;
            return node.children.isEmpty();
        }

        char c = word.charAt(index);
        TrieNode child = node.children.get(c);
        if (child == null) return false;

        boolean shouldDeleteChild = deleteRec(child, word, index + 1);

        if (shouldDeleteChild) {
            node.children.remove(c);
            return !node.isEndOfWord && node.children.isEmpty();
        }
        return false;
    }

    /**
     * Returns all words stored in the trie.
     */
    public List<String> getAllWords() {
        List<String> words = new ArrayList<>();
        collectWords(root, new StringBuilder(), words);
        return words;
    }

    /**
     * Returns all words that start with the given prefix (autocomplete).
     */
    public List<String> autocomplete(String prefix) {
        List<String> suggestions = new ArrayList<>();
        TrieNode node = findNode(prefix);
        if (node != null) {
            collectWords(node, new StringBuilder(prefix), suggestions);
        }
        return suggestions;
    }

    private void collectWords(TrieNode node, StringBuilder current, List<String> words) {
        if (node.isEndOfWord) {
            words.add(current.toString());
        }
        for (var entry : node.children.entrySet()) {
            current.append(entry.getKey());
            collectWords(entry.getValue(), current, words);
            current.deleteCharAt(current.length() - 1);
        }
    }

    /**
     * Returns the number of words in the trie.
     */
    public int size() {
        return countWords(root);
    }

    private int countWords(TrieNode node) {
        int count = node.isEndOfWord ? 1 : 0;
        for (TrieNode child : node.children.values()) {
            count += countWords(child);
        }
        return count;
    }

    /**
     * Returns the longest common prefix of all words in the trie.
     */
    public String longestCommonPrefix() {
        StringBuilder prefix = new StringBuilder();
        TrieNode current = root;
        while (current.children.size() == 1 && !current.isEndOfWord) {
            var entry = current.children.entrySet().iterator().next();
            prefix.append(entry.getKey());
            current = entry.getValue();
        }
        return prefix.toString();
    }

    public static void main(String[] args) {
        System.out.println("=== Trie Demo ===\n");

        Trie trie = new Trie();
        String[] words = {"apple", "app", "application", "bat", "ball", "band", "bandana"};

        for (String word : words) {
            trie.insert(word);
        }

        System.out.println("Inserted: " + Arrays.toString(words));
        System.out.println("Total words: " + trie.size());
        System.out.println("All words: " + trie.getAllWords());
        System.out.println("Longest common prefix: \"" + trie.longestCommonPrefix() + "\"");

        System.out.println("\nSearch 'app': " + trie.search("app"));
        System.out.println("Search 'ap': " + trie.search("ap"));
        System.out.println("Starts with 'app': " + trie.startsWith("app"));
        System.out.println("Starts with 'xyz': " + trie.startsWith("xyz"));

        System.out.println("\nAutocomplete 'app': " + trie.autocomplete("app"));
        System.out.println("Autocomplete 'ban': " + trie.autocomplete("ban"));
        System.out.println("Autocomplete 'b': " + trie.autocomplete("b"));

        System.out.println("\nDelete 'app':");
        trie.delete("app");
        System.out.println("Search 'app' after delete: " + trie.search("app"));
        System.out.println("Search 'apple' after delete: " + trie.search("apple"));
        System.out.println("All words after delete: " + trie.getAllWords());
    }
}
