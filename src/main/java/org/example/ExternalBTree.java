package org.example;

import java.io.*;
import java.util.*;

public class ExternalBTree {

    static final int NODE_SIZE = 4096;
    int t;
    RandomAccessFile file;
    long rootId = 1;
    long nextId = 1;

    LinkedHashMap<Long, Node> cache = new LinkedHashMap<>(128, 0.75f, true);

    public ExternalBTree(int t, String path) throws IOException {
        this.t = t;
        file = new RandomAccessFile(path, "rw");

        if (file.length() == 0) {
            Node root = new Node(nextId++, true);
            saveNode(root);
            rootId = root.id;
        }
    }

    public void insert(int key) throws Exception {
        Node root = loadNode(rootId);
        if (root.keys.size() == 2*t - 1) {
            Node newRoot = new Node(nextId++, false);
            newRoot.children.add(rootId);
            splitChild(newRoot, 0, root);
            rootId = newRoot.id;
            saveNode(newRoot);
            insertNonFull(newRoot, key);
        } else {
            insertNonFull(root, key);
        }
    }

    public boolean find(int key) throws Exception {
        return search(loadNode(rootId), key);
    }

    private boolean search(Node node, int key) throws Exception {
        int i = 0;
        while (i < node.keys.size() && key > node.keys.get(i)) i++;
        if (i < node.keys.size() && key == node.keys.get(i)) return true;
        if (node.leaf) return false;
        return search(loadNode(node.children.get(i)), key);
    }

    private void insertNonFull(Node node, int key) throws Exception {
        int i = node.keys.size() - 1;

        if (node.leaf) {
            node.keys.add(0);
            while (i >= 0 && key < node.keys.get(i)) {
                node.keys.set(i+1, node.keys.get(i));
                i--;
            }
            node.keys.set(i+1, key);
            saveNode(node);
        } else {
            while (i >= 0 && key < node.keys.get(i)) i--;
            i++;
            Node child = loadNode(node.children.get(i));
            if (child.keys.size() == 2*t - 1) {
                splitChild(node, i, child);
                if (key > node.keys.get(i)) i++;
            }
            insertNonFull(loadNode(node.children.get(i)), key);
        }
    }

    private void splitChild(Node parent, int i, Node fullChild) throws IOException {
        Node newChild = new Node(nextId++, fullChild.leaf);

        for (int j = 0; j < t-1; j++)
            newChild.keys.add(fullChild.keys.remove(t));

        if (!fullChild.leaf) {
            for (int j = 0; j < t; j++)
                newChild.children.add(fullChild.children.remove(t));
        }

        parent.children.add(i+1, newChild.id);
        parent.keys.add(i, fullChild.keys.remove(t-1));

        saveNode(fullChild);
        saveNode(newChild);
        saveNode(parent);
    }

    private Node loadNode(long id) throws Exception {
        Node cached = cache.get(id);
        if (cached != null) return cached;

        file.seek((id-1) * NODE_SIZE);
        int len = file.readInt();
        byte[] data = new byte[len];
        file.readFully(data);

        ByteArrayInputStream bais = new ByteArrayInputStream(data);
        ObjectInputStream ois = new ObjectInputStream(bais);
        Node node = (Node) ois.readObject();
        ois.close();

        cache.put(id, node);
        return node;
    }

    private void saveNode(Node node) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(baos);
        oos.writeObject(node);
        oos.close();

        byte[] data = baos.toByteArray();
        file.seek((node.id-1) * NODE_SIZE);
        file.writeInt(data.length);
        file.write(data);
    }

    static class Node implements java.io.Serializable {
        long id;
        boolean leaf;
        List<Integer> keys = new ArrayList<>();
        List<Long> children = new ArrayList<>();

        Node(long id, boolean leaf) {
            this.id = id;
            this.leaf = leaf;
        }
    }
}
