package org.example;


import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

import java.io.File;
import java.util.Random;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 2, time = 1)
@Measurement(iterations = 3, time = 1)
@State(Scope.Thread)
@Fork(1)
public class ExternalBTreeBenchmark {

    @Param({"1000", "10000", "100000"})
    private int size;

    private int[] data;

    @Setup(Level.Invocation)
    public void setUp() {
        Random rnd = new Random(42);
        data = new int[size];
        for (int i = 0; i < size; i++) {
            data[i] = rnd.nextInt(Integer.MAX_VALUE);
        }
        // Удаляем предыдущие файлы, если есть
        deleteDir(new File("naive_storage"));
        File optFile = new File("optimized.dat");
        if (optFile.exists()) optFile.delete();
    }

    // ------------------- Benchmarks -------------------

    @Benchmark
    public void benchmarkNaiveBTree() throws Exception {
        ExternalBTree naive = new ExternalBTree(32, "naive_storage");

        for (int x : data) {
            naive.insert(x);
        }
        for (int x : data) {
            if (!naive.search(x)) throw new IllegalStateException("Lost key " + x);
        }
    }

    @Benchmark
    public void benchmarkOptimizedBTree() throws Exception {
        OptimizedExternalBTree optimized = new OptimizedExternalBTree(32, "optimized.dat");

        for (int x : data) {
            optimized.insert(x);
        }
        for (int x : data) {
            if (!optimized.search(x)) throw new IllegalStateException("Lost key " + x);
        }
    }

    // ------------------- Helper -------------------

    private void deleteDir(File dir) {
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

    // ------------------- Main -------------------

    public static void main(String[] args) throws Exception {
        Options opt = new OptionsBuilder()
                .include(ExternalBTreeBenchmark.class.getSimpleName())
                .forks(1)
                .warmupIterations(2)
                .measurementIterations(3)
                .build();
        new Runner(opt).run();
    }
}
