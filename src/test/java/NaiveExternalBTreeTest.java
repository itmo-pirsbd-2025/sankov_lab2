
import org.example.ExternalBTree;
import org.junit.jupiter.api.*;
import java.io.File;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class NaiveExternalBTreeTest {

    private ExternalBTree tree;
    private static final String DIR = "test_naive_storage";

    @BeforeEach
    void setUp() throws Exception {
        deleteDir(new File(DIR));
        tree = new ExternalBTree(32, DIR);
    }

    @AfterEach
    void tearDown() {
        deleteDir(new File(DIR));
    }

    @Test
    void testInsertAndSearch() throws Exception {
        int[] keys = {10, 20, 5, 15};
        for (int k : keys) tree.insert(k);

        for (int k : keys) assertTrue(tree.search(k));
        assertFalse(tree.search(99));
    }

    @Test
    void testDuplicateInsert() throws Exception {
        tree.insert(42);
        tree.insert(42); // вставка дубликата
        assertTrue(tree.search(42));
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
        assertFalse(tree.search(1001));
    }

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
}
