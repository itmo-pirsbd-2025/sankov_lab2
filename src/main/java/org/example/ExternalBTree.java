package org.example;

import java.io.*;
import java.util.*;

public class ExternalBTree {
    private static final int SLOT_SIZE = 4096;
    private static final int CACHE_SIZE = 32 * 1024 * 1024;

    private final int t;
    private final RandomAccessFile file;
    private long nextNodeId = 1;
    private long rootId;

    // LRU cache
    private final LinkedHashMap<Long, Node> cache =
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, Node> e) {
                    if (size() > CACHE_SIZE) {
                        try {
                            saveNode(e.getValue());
                        } catch (IOException ex) {
                            throw new RuntimeException(ex);
                        }
                        return true;
                    }
                    return false;
                }
            };

    public ExternalBTree(int t, String path) throws IOException {
        this.t = t;
        this.file = new RandomAccessFile(path, "rw");

        if (file.length() == 0) {
            Node root = new Node(newId(), true);
            saveNode(root);
            rootId = root.id;
        } else {
            rootId = 1;
            nextNodeId = file.length() / SLOT_SIZE + 1;
        }
    }

    // ================= API =================

    public void insert(int key) throws IOException, ClassNotFoundException {
        Node root = loadNode(rootId);
        if (root.keys.size() == 2 * t - 1) {
            Node s = new Node(newId(), false);
            s.children.add(root.id);
            splitChild(s, 0, root);
            rootId = s.id;
            saveNode(s);
            insertNonFull(s, key);
        } else {
            insertNonFull(root, key);
        }
    }

    public boolean search(int key) throws IOException, ClassNotFoundException {
        return search(loadNode(rootId), key);
    }

    // ================= B-Tree logic =================

    private boolean search(Node x, int k) throws IOException, ClassNotFoundException {
        int i = 0;
        while (i < x.keys.size() && k > x.keys.get(i)) i++;

        if (i < x.keys.size() && k == x.keys.get(i)) return true;
        if (x.leaf) return false;

        return search(loadNode(x.children.get(i)), k);
    }

    private void insertNonFull(Node x, int k) throws IOException, ClassNotFoundException {
        int i = x.keys.size() - 1;

        if (x.leaf) {
            x.keys.add(0);
            while (i >= 0 && k < x.keys.get(i)) {
                x.keys.set(i + 1, x.keys.get(i));
                i--;
            }
            x.keys.set(i + 1, k);
            saveNode(x);
        } else {
            while (i >= 0 && k < x.keys.get(i)) i--;
            i++;

            Node child = loadNode(x.children.get(i));
            if (child.keys.size() == 2 * t - 1) {
                splitChild(x, i, child);
                if (k > x.keys.get(i)) i++;
            }

            saveNode(x);
            insertNonFull(loadNode(x.children.get(i)), k);
        }
    }

    private void splitChild(Node parent, int i, Node y) throws IOException {
        Node z = new Node(newId(), y.leaf);

        for (int j = 0; j < t - 1; j++)
            z.keys.add(y.keys.remove(t));

        if (!y.leaf) {
            for (int j = 0; j < t; j++)
                z.children.add(y.children.remove(t));
        }

        parent.children.add(i + 1, z.id);
        parent.keys.add(i, y.keys.remove(t - 1));

        saveNode(y);
        saveNode(z);
        saveNode(parent);
    }

    // ================= Storage =================

    private long newId() {
        return nextNodeId++;
    }

    private long offset(long id) {
        return (id - 1) * SLOT_SIZE;
    }

    private void saveNode(Node node) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(node);
        }

        byte[] data = baos.toByteArray();
        if (data.length > SLOT_SIZE)
            throw new IOException("Node too large for slot: " + data.length);

        file.seek(offset(node.id));
        file.writeInt(data.length);
        file.write(data);

        if (data.length < SLOT_SIZE - 4) {
            file.write(new byte[SLOT_SIZE - 4 - data.length]);
        }
    }

    private Node loadNode(long id) throws IOException, ClassNotFoundException {
        Node n = cache.get(id);
        if (n != null) return n;

        file.seek(offset(id));
        int size = file.readInt();
        byte[] data = new byte[size];
        file.readFully(data);

        try (ObjectInputStream ois =
                     new ObjectInputStream(new ByteArrayInputStream(data))) {
            n = (Node) ois.readObject();
        }

        cache.put(id, n);
        return n;
    }

    // ================= Node =================

    private static class Node implements Serializable {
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
