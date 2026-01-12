import org.example.OptimizedExternalBTree;
import org.junit.jupiter.api.*;
import java.io.File;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class OptimizedExternalBTreeTest {

    private OptimizedExternalBTree tree;
    private static final String FILE = "test_optimized.dat";

    @BeforeEach
    void setUp() throws Exception {
        File f = new File(FILE);
        if (f.exists()) f.delete();
        tree = new OptimizedExternalBTree(32, FILE);
    }

    @AfterEach
    void tearDown() {
        File f = new File(FILE);
        if (f.exists()) f.delete();
    }

    @Test
    void testInsertAndSearch() throws Exception {
        int[] keys = {7, 14, 21, 3};
        for (int k : keys) tree.insert(k);

        for (int k : keys) assertTrue(tree.search(k));
        assertFalse(tree.search(99));
    }

    @Test
    void testDuplicateInsert() throws Exception {
        tree.insert(50);
        tree.insert(50); // дубликат
        assertTrue(tree.search(50));
    }

    @Test
    void testRandomData() throws Exception {
        Random rnd = new Random(42);
        int n = 100;
        int[] keys = new int[n];
        for (int i = 0; i < n; i++) {
            keys[i] = rnd.nextInt(1000);
            tree.insert(keys[i]);
        }

        for (int k : keys) assertTrue(tree.search(k));
        assertFalse(tree.search(2000));
    }

    @Test
    void testLargeDataset() throws Exception {
        Random rnd = new Random(42);
        int n = 500;
        int[] keys = new int[n];
        for (int i = 0; i < n; i++) {
            keys[i] = rnd.nextInt(10_000);
            tree.insert(keys[i]);
        }
        for (int k : keys) assertTrue(tree.search(k));
    }
}
