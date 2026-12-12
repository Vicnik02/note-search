import index.Indexer;
import index.InvertedIndex;
import search.SearchResult;
import search.Searcher;
import tokenize.MixedTokenizer;
import tokenize.Tokenizer;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * 端到端冒烟测试：扫 data/sample 建索引，搜几个词验证打分和 snippet 是否正常。
 * 不依赖 GUI，可在 CI / 终端跑。
 */
public class SmokeTest {
    public static void main(String[] args) throws Exception {
        Path root = Paths.get("data/sample");
        Tokenizer tok = new MixedTokenizer();
        InvertedIndex idx = new InvertedIndex();
        Indexer indexer = new Indexer(idx, tok);
        indexer.progress = m -> System.out.println("[idx] " + m);

        long t0 = System.currentTimeMillis();
        int[] r = indexer.sync(root);
        System.out.printf("索引完毕：新增 %d，修改 %d，删除 %d，文档总数 %d，词条 %d，耗时 %d ms%n",
                r[0], r[1], r[2], idx.totalDocs(), idx.distinctTerms(),
                System.currentTimeMillis() - t0);

        Searcher s = new Searcher(idx, tok);
        String[] queries = {"机器学习", "事务 隔离", "inverted index", "TF-IDF", "bigram"};
        for (String q : queries) {
            System.out.println("\n=== 查询：" + q + " ===");
            long q0 = System.nanoTime();
            List<SearchResult> hits = s.search(q, 5);
            long us = (System.nanoTime() - q0) / 1000;
            System.out.println("命中 " + hits.size() + " 条，用时 " + us + " µs");
            for (SearchResult h : hits) {
                System.out.printf("  [%.4f] %s%n", h.score, h.doc.path().getFileName());
                System.out.println("        " + h.snippet);
            }
        }

        // 增量验证：再次 sync，应当 0 新增
        int[] r2 = indexer.sync(root);
        System.out.printf("%n二次同步（应全 0）：新增 %d，修改 %d，删除 %d%n", r2[0], r2[1], r2[2]);
    }
}
