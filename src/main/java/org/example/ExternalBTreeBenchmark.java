package org.example;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import java.io.File;
import java.util.Random;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 2)
@Measurement(iterations = 3)
@State(Scope.Thread)
@Fork(1)
public class ExternalBTreeBenchmark {

    @Param({"1000", "10000", "100000"})
    int n;

    int[] data;

    @Setup(Level.Invocation)
    public void setup() {
        Random r = new Random(42);
        data = new int[n];
        for (int i = 0; i < n; i++)
            data[i] = r.nextInt(1000000000);

        rm(new File("naive"));
        new File("opt.btree").delete();
    }

    @Benchmark
    public void naive() throws Exception {
        ExternalBTree bt = new ExternalBTree(32, "naive");

        for (int x : data) bt.insert(x);
        for (int x : data) {
            if (!bt.find(x))
                throw new RuntimeException("naive сломался");
        }
    }

    @Benchmark
    public void opt() throws Exception {
        OptimizedExternalBTree bt = new OptimizedExternalBTree(32, "opt.btree");

        for (int x : data) bt.insert(x);
        for (int x : data) {
            if (!bt.find(x))
                throw new RuntimeException("opt потерял ключ");
        }
        bt.close();
    }

    static void rm(File d) {
        if (!d.exists()) return;
        for (File f : d.listFiles()) {
            if (f.isDirectory()) rm(f);
            f.delete();
        }
        d.delete();
    }

    public static void main(String[] args) throws Exception {
        new Runner(new OptionsBuilder()
                .include(ExternalBTreeBenchmark.class.getSimpleName())
                .forks(1)
                .warmupIterations(2)
                .measurementIterations(3)
                .build()).run();
    }
}
