import index.Indexer;
import index.InvertedIndex;
import tokenize.MixedTokenizer;

import java.nio.file.Path;
import java.nio.file.Paths;

/** 复现"索引失败" */
public class SaveTest {
    public static void main(String[] args) throws Exception {
        InvertedIndex idx = new InvertedIndex();
        Indexer indexer = new Indexer(idx, new MixedTokenizer());
        indexer.sync(Paths.get("data/sample"));
        try {
            indexer.saveTo(Paths.get("test_index.bin"));
            System.out.println("OK");
        } catch (Throwable t) {
            System.out.println("FAILED: " + t.getClass().getName() + " - " + t.getMessage());
        }
    }
}
