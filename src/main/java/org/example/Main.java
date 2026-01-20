package org.example;

import java.io.File;
import java.util.Random;

public class Main {

    static final int ORDER = 32;
    static final int COUNT = 10000;

    public static void main(String[] args) throws Exception {
        int[] nums = randData(COUNT);

        System.out.println("элементов: " + COUNT);
        System.out.println("порядок BTree: " + ORDER);
        System.out.println();
        Thread.sleep(10000);

        testNaive(nums);
        Thread.sleep(10000);
        testOpt(nums);
    }

    static void testNaive(int[] data) throws Exception {
        // удаляем ФАЙЛ, а не папку!
        new File("naive.btree").delete();

        ExternalBTree tree1 = new ExternalBTree(ORDER, "naive.btree");

        long start = System.currentTimeMillis();
        for (int x : data) tree1.insert(x);
        long insertTime = System.currentTimeMillis() - start;

        start = System.currentTimeMillis();
        for (int x : data) {
            if (!tree1.find(x))
                throw new RuntimeException("naive потерял " + x);
        }
        long searchTime = System.currentTimeMillis() - start;

        System.out.printf("Naive BTree:%n");
        System.out.printf("  вставка: %d ms%n", insertTime);
        System.out.printf("  поиск:  %d ms%n", searchTime);
        tree1.file.close();
    }

    static void testOpt(int[] data) throws Exception {
        new File("opt.btree").delete();

        OptimizedExternalBTree tree2 = new OptimizedExternalBTree(ORDER, "opt.btree");

        long start = System.currentTimeMillis();
        for (int x : data) tree2.insert(x);
        long insertTime = System.currentTimeMillis() - start;

        start = System.currentTimeMillis();
        for (int x : data) {
            if (!tree2.find(x))
                throw new RuntimeException("opt потерял " + x);
        }
        long searchTime = System.currentTimeMillis() - start;

        System.out.printf("Opt BTree:%n");
        System.out.printf("  вставка: %d ms%n", insertTime);
        System.out.printf("  поиск:  %d ms%n", searchTime);
        tree2.close();
    }

    static int[] randData(int n) {
        Random r = new Random(42);
        int[] arr = new int[n];
        for (int i = 0; i < n; i++)
            arr[i] = r.nextInt(1_000_000);
        return arr;
    }
}
