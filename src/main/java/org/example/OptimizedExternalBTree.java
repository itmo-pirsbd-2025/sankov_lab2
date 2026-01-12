package org.example;

import java.io.*;
import java.util.*;

public class OptimizedExternalBTree implements AutoCloseable {
    private static final int PAGE_SIZE = 4096;       // страница для узла
    private static final long MAX_CACHE_BYTES = 32L * 1024 * 1024; // 32 MB кеш

    private final int t;
    private final RandomAccessFile file;
    private long rootId;
    private long nextNodeId;

    private long cacheBytesUsed = 0;

    // LRU-кеш узлов по id
    private final LinkedHashMap<Long, Node> cache = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Node> e) {
            if (cacheBytesUsed > MAX_CACHE_BYTES) {
                try {
                    writeNode(e.getValue());
                } catch (IOException ex) {
                    throw new RuntimeException(ex);
                }
                cacheBytesUsed -= PAGE_SIZE;
                return true;
            }
            return false;
        }
    };

    // Отдельный верхний кеш (корень + 1 уровень) никогда не вытесняется
    private final Map<Long, Node> topCache = new HashMap<>();

    public OptimizedExternalBTree(int t, String path) throws IOException {
        this.t = t;
        this.file = new RandomAccessFile(path, "rw");

        if (file.length() == 0) {
            Node root = new Node(true);
            root.id = 0;
            writeNode(root);
            rootId = 0;
            nextNodeId = 1;
            topCache.put(root.id, root);
        } else {
            rootId = 0;
            nextNodeId = file.length() / PAGE_SIZE;
        }
    }

    // ================= API =================

    public void insert(int key) throws IOException {
        Node root = loadNode(rootId);
        if (root.n == 2 * t - 1) {
            Node s = newNode(false);
            s.children[0] = root.id;
            splitChild(s, 0, root);
            rootId = s.id;
            topCache.put(rootId, s); // держим корень в топ-кеше
            insertNonFull(s, key);
        } else {
            insertNonFull(root, key);
        }
    }

    public boolean search(int key) throws IOException {
        return search(loadNode(rootId), key);
    }

    // ================= B-Tree logic =================

    private boolean search(Node x, int k) throws IOException {
        int i = 0;
        while (i < x.n && k > x.keys[i]) i++;
        if (i < x.n && k == x.keys[i]) return true;
        if (x.leaf) return false;
        return search(loadNode(x.children[i]), k);
    }

    private void insertNonFull(Node x, int k) throws IOException {
        int i = x.n - 1;

        if (x.leaf) {
            while (i >= 0 && k < x.keys[i]) {
                x.keys[i + 1] = x.keys[i];
                i--;
            }
            x.keys[i + 1] = k;
            x.n++;
        } else {
            while (i >= 0 && k < x.keys[i]) i--;
            i++;
            Node c = loadNode(x.children[i]);
            if (c.n == 2 * t - 1) {
                splitChild(x, i, c);
                if (k > x.keys[i]) i++;
                c = loadNode(x.children[i]);
            }
            insertNonFull(c, k);
        }
    }

    private void splitChild(Node p, int i, Node y) throws IOException {
        Node z = newNode(y.leaf);
        z.n = t - 1;

        for (int j = 0; j < t - 1; j++)
            z.keys[j] = y.keys[j + t];

        if (!y.leaf)
            for (int j = 0; j < t; j++)
                z.children[j] = y.children[j + t];

        y.n = t - 1;

        // сдвигаем детей p
        for (int j = p.n; j >= i + 1; j--)
            p.children[j + 1] = p.children[j];
        p.children[i + 1] = z.id;

        // сдвигаем ключи p
        for (int j = p.n - 1; j >= i; j--)
            p.keys[j + 1] = p.keys[j];
        p.keys[i] = y.keys[t - 1];
        p.n++;
    }

    // ================= Storage =================

    private Node newNode(boolean leaf) {
        Node n = new Node(leaf);
        n.id = nextNodeId++;
        cache.put(n.id, n);
        cacheBytesUsed += PAGE_SIZE;
        return n;
    }

    private Node loadNode(long id) throws IOException {
        // сначала проверяем топ-кеш
        Node n = topCache.get(id);
        if (n != null) return n;

        n = cache.get(id);
        if (n != null) return n;

        n = new Node(false);
        n.id = id;

        file.seek(id * PAGE_SIZE);
        n.leaf = file.readBoolean();
        n.n = file.readInt();

        for (int i = 0; i < n.n; i++)
            n.keys[i] = file.readInt();

        if (!n.leaf)
            for (int i = 0; i <= n.n; i++)
                n.children[i] = file.readLong();

        cache.put(id, n);
        cacheBytesUsed += PAGE_SIZE;
        return n;
    }

    private void writeNode(Node n) throws IOException {
        file.seek(n.id * PAGE_SIZE);
        file.writeBoolean(n.leaf);
        file.writeInt(n.n);

        for (int i = 0; i < n.n; i++)
            file.writeInt(n.keys[i]);

        if (!n.leaf)
            for (int i = 0; i <= n.n; i++)
                file.writeLong(n.children[i]);

        // дополняем страницу до PAGE_SIZE
        long pos = file.getFilePointer();
        long end = n.id * PAGE_SIZE + PAGE_SIZE;
        if (pos < end) {
            file.write(new byte[(int)(end - pos)]);
        }
    }

    @Override
    public void close() throws IOException {
        // записываем все узлы из кеша
        for (Node n : cache.values())
            writeNode(n);
        file.close();
    }

    // ================= Node =================

    private class Node {
        long id;
        boolean leaf;
        int n = 0;
        int[] keys = new int[2 * t - 1];
        long[] children = new long[2 * t];

        Node(boolean leaf) {
            this.leaf = leaf;
            Arrays.fill(children, -1);
        }
    }
}
