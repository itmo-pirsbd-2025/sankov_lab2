package org.example;

import java.io.*;
import java.util.*;

public class OptimizedExternalBTree implements AutoCloseable {

    private static final int PAGE_SIZE = 4096;
    private static final long MAX_CACHE_BYTES = 32L * 1024 * 1024;

    private final int t;
    private final RandomAccessFile raf;
    private long rootPtr;
    private long nextFreeId;

    private long cacheSize = 0;

    private final LinkedHashMap<Long, Node> nodeCache = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Node> eldest) {
            if (cacheSize > MAX_CACHE_BYTES) {
                try {
                    flushNode(eldest.getValue());
                    cacheSize -= PAGE_SIZE;
                } catch (IOException e) {
                    throw new RuntimeException("Не удалось вытеснить узел из кеша", e);
                }
                return true;
            }
            return false;
        }
    };

    private final Map<Long, Node> hotCache = new HashMap<>();

    public OptimizedExternalBTree(int degree, String filename) throws IOException {
        t = degree;
        raf = new RandomAccessFile(filename, "rw");

        if (raf.length() == 0) {
            Node root = createFreshNode(true);
            root.id = 0;
            flushNode(root);
            rootPtr = 0;
            nextFreeId = 1;
            hotCache.put(0L, root);
        } else {
            rootPtr = 0;
            nextFreeId = raf.length() / PAGE_SIZE;
        }
    }

    public void insert(int key) throws IOException {
        Node root = getNode(rootPtr);
        if (isFull(root)) {
            Node newRoot = createFreshNode(false);
            newRoot.children[0] = rootPtr;
            splitChild(newRoot, 0, root);
            rootPtr = newRoot.id;
            hotCache.put(rootPtr, newRoot);
            insertInNode(newRoot, key);
        } else {
            insertInNode(root, key);
        }
    }

    public boolean find(int key) throws IOException {
        return find(getNode(rootPtr), key);
    }

    private boolean find(Node node, int key) throws IOException {
        int pos = 0;
        while (pos < node.size && key > node.keys[pos]) {
            pos++;
        }

        if (pos < node.size && key == node.keys[pos]) {
            return true;
        }

        if (node.isLeaf) {
            return false;
        }

        return find(getNode(node.children[pos]), key);
    }

    private void insertInNode(Node node, int key) throws IOException {
        int insertPos = node.size - 1;

        if (node.isLeaf) {
            while (insertPos >= 0 && key < node.keys[insertPos]) {
                node.keys[insertPos + 1] = node.keys[insertPos];
                insertPos--;
            }
            node.keys[insertPos + 1] = key;
            node.size++;
        } else {
            while (insertPos >= 0 && key < node.keys[insertPos]) {
                insertPos--;
            }
            insertPos++;

            Node child = getNode(node.children[insertPos]);
            if (isFull(child)) {
                splitChild(node, insertPos, child);
                // может сдвинуться позиция после сплита
                if (key > node.keys[insertPos]) {
                    insertPos++;
                }
                child = getNode(node.children[insertPos]);
            }
            insertInNode(child, key);
        }
    }

    private void splitChild(Node parent, int childIdx, Node fullChild) throws IOException {
        Node rightSibling = createFreshNode(fullChild.isLeaf);
        rightSibling.size = t - 1;

        for (int j = 0; j < t - 1; j++) {
            rightSibling.keys[j] = fullChild.keys[t + j];
        }

        if (!fullChild.isLeaf) {
            for (int j = 0; j < t; j++) {
                rightSibling.children[j] = fullChild.children[t + j];
            }
        }

        fullChild.size = t - 1;
        for (int j = parent.size; j > childIdx; j--) {
            parent.children[j + 1] = parent.children[j];
        }
        parent.children[childIdx + 1] = rightSibling.id;

        for (int j = parent.size - 1; j >= childIdx; j--) {
            parent.keys[j + 1] = parent.keys[j];
        }
        parent.keys[childIdx] = fullChild.keys[t - 1];
        parent.size++;
    }

    private boolean isFull(Node node) {
        return node.size == 2 * t - 1;
    }

    private Node createFreshNode(boolean leaf) {
        Node fresh = new Node(leaf);
        fresh.id = nextFreeId++;
        nodeCache.put(fresh.id, fresh);
        cacheSize += PAGE_SIZE;
        return fresh;
    }

    private Node getNode(long nodeId) throws IOException {
        Node cached = hotCache.get(nodeId);
        if (cached != null) {
            return cached;
        }

        cached = nodeCache.get(nodeId);
        if (cached != null) {
            return cached;
        }

        Node loaded = new Node(false);
        loaded.id = nodeId;

        raf.seek(nodeId * PAGE_SIZE);
        loaded.isLeaf = raf.readBoolean();
        loaded.size = raf.readInt();

        for (int i = 0; i < loaded.size; i++) {
            loaded.keys[i] = raf.readInt();
        }

        if (!loaded.isLeaf) {
            for (int i = 0; i <= loaded.size; i++) {
                loaded.children[i] = raf.readLong();
            }
        }

        nodeCache.put(nodeId, loaded);
        cacheSize += PAGE_SIZE;
        return loaded;
    }

    private void flushNode(Node node) throws IOException {
        raf.seek(node.id * PAGE_SIZE);
        raf.writeBoolean(node.isLeaf);
        raf.writeInt(node.size);

        for (int i = 0; i < node.size; i++) {
            raf.writeInt(node.keys[i]);
        }

        if (!node.isLeaf) {
            for (int i = 0; i <= node.size; i++) {
                raf.writeLong(node.children[i]);
            }
        }

        // заполнитель до конца страницы
        long currentPos = raf.getFilePointer();
        long pageEnd = node.id * PAGE_SIZE + PAGE_SIZE;
        if (currentPos < pageEnd) {
            raf.write(new byte[(int) (pageEnd - currentPos)]);
        }
    }

    @Override
    public void close() throws IOException {
        for (Node node : nodeCache.values()) {
            flushNode(node);
        }
        raf.close();
    }

    private class Node {
        long id;
        boolean isLeaf;
        int size = 0;
        final int[] keys = new int[2 * t - 1];
        final long[] children = new long[2 * t];

        Node(boolean leafFlag) {
            isLeaf = leafFlag;
            Arrays.fill(children, -1L);
        }
    }
}
