package org.example;

import java.io.File;
import java.util.Random;

public class Main {

    private static final int T = 32;
    private static final int N = 100000;
    private static final long SEED = 42L;

    private static final String ALGO = "optimized"; // "naive" или "optimized"

    public static void main(String[] args) throws Exception {
        int[] data = generateData(N);

        System.out.println("Elements: " + N);
        System.out.println("B-Tree degree t = " + T);
        System.out.println();
        Thread.sleep(10_000);
        runNaive(data);
        Thread.sleep(10_000);
        runOptimized(data);
    }

    private static void runNaive(int[] data) throws Exception {
        File dir = new File("naive_storage");
        deleteDir(dir);

        ExternalBTree naive = new ExternalBTree(T, "naive_storage");

        long t1 = System.currentTimeMillis();
        for (int x : data) naive.insert(x);
        long t2 = System.currentTimeMillis();

        long t3 = System.currentTimeMillis();
        for (int x : data) {
            if (!naive.search(x)) throw new IllegalStateException("Naive BTree lost key " + x);
        }
        long t4 = System.currentTimeMillis();

        System.out.println("Naive BTree:");
        System.out.println("  Insert time: " + (t2 - t1) + " ms");
        System.out.println("  Search time: " + (t4 - t3) + " ms");
    }

    private static void runOptimized(int[] data) throws Exception {
        File optimizedFile = new File("optimized.dat");
        if (optimizedFile.exists()) optimizedFile.delete();

        OptimizedExternalBTree optimized = new OptimizedExternalBTree(T, "optimized.dat");

        long t1 = System.currentTimeMillis();
        for (int x : data) optimized.insert(x);
        long t2 = System.currentTimeMillis();

        long t3 = System.currentTimeMillis();
        for (int x : data) {
            if (!optimized.search(x)) throw new IllegalStateException("Optimized BTree lost key " + x);
        }
        long t4 = System.currentTimeMillis();

        System.out.println("Optimized BTree:");
        System.out.println("  Insert time: " + (t2 - t1) + " ms");
        System.out.println("  Search time: " + (t4 - t3) + " ms");
    }

    private static int[] generateData(int n) {
        Random rnd = new Random(SEED);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = rnd.nextInt(Integer.MAX_VALUE);
        return a;
    }

    private static void deleteDir(File dir) {
        if (!dir.exists()) return;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory()) deleteDir(f);
                else f.delete();
            }
        }
        dir.delete();
    }
}
