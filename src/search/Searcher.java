package search;

import core.Document;
import core.Posting;
import index.InvertedIndex;
import tokenize.Tokenizer;

import java.util.*;

/**
 * 检索器。
 *
 * 评分用经典 TF-IDF：
 *   score(d, q) = Σ over t∈q  [ tf(t,d) / |d| ]  *  log( N / df(t) )
 *
 *   tf(t,d) / |d|   把词频按文档长度归一化，避免长文档天然占优
 *   log(N / df(t))  IDF，含该词的文档越少，权重越高（稀有词更值钱）
 *
 * 多关键字：默认 OR 累加分数。命中的关键字越多，得分越高，自然排前。
 */
public class Searcher {
    private final InvertedIndex index;
    private final Tokenizer tokenizer;

    public Searcher(InvertedIndex index, Tokenizer tokenizer) {
        this.index = index;
        this.tokenizer = tokenizer;
    }

    public List<SearchResult> search(String query, int topK) {
        List<String> qTerms = tokenizer.tokenize(query);
        if (qTerms.isEmpty() || index.totalDocs() == 0) return Collections.emptyList();

        Map<Integer, Double> scores = new HashMap<>();
        Map<Integer, Set<String>> hitTerms = new HashMap<>();

        int N = index.totalDocs();
        Set<String> uniqQ = new LinkedHashSet<>(qTerms);

        for (String t : uniqQ) {
            List<Posting> postings = index.postingsOf(t);
            if (postings.isEmpty()) continue;
            double idf = Math.log((double) N / postings.size());
            if (idf <= 0) idf = 0.01;
            for (Posting p : postings) {
                Document d = index.docOf(p.docId);
                if (d == null || d.length == 0) continue;
                double tf = (double) p.tf / d.length;
                scores.merge(p.docId, tf * idf, Double::sum);
                hitTerms.computeIfAbsent(p.docId, k -> new HashSet<>()).add(t);
            }
        }

        // Top-K：用最小堆挑出最大的 K 个
        PriorityQueue<SearchResult> heap = new PriorityQueue<>(Comparator.comparingDouble(r -> r.score));
        for (Map.Entry<Integer, Double> e : scores.entrySet()) {
            Document d = index.docOf(e.getKey());
            if (d == null) continue;
            String snippet = buildSnippet(d, hitTerms.getOrDefault(e.getKey(), Collections.emptySet()));
            SearchResult r = new SearchResult(d, e.getValue(), snippet);
            if (heap.size() < topK) heap.offer(r);
            else if (heap.peek().score < r.score) { heap.poll(); heap.offer(r); }
        }

        List<SearchResult> out = new ArrayList<>(heap);
        Collections.sort(out);   // 高分在前
        return out;
    }

    /**
     * 在文档缓存里找到第一个命中的位置，截前后 30 字符做片段，
     * 用 [[ ]] 包住命中词，UI 渲染时换成颜色或 mark。
     */
    private String buildSnippet(Document d, Set<String> terms) {
        String text = d.snippetCache;
        if (text == null || text.isEmpty() || terms.isEmpty()) return "";
        int hitPos = -1;
        String hitTerm = null;
        for (String t : terms) {
            if (t.isEmpty()) continue;
            int idx = indexOfIgnoreCase(text, t);
            if (idx >= 0 && (hitPos < 0 || idx < hitPos)) {
                hitPos = idx;
                hitTerm = t;
            }
        }
        if (hitPos < 0) {
            // 缓存里没找到（可能命中位置在缓存外），就给一段开头
            return text.substring(0, Math.min(120, text.length())).replace('\n', ' ');
        }
        int start = Math.max(0, hitPos - 30);
        int end = Math.min(text.length(), hitPos + hitTerm.length() + 60);
        String raw = text.substring(start, end).replace('\n', ' ').replace('\r', ' ');

        // 标记所有命中词
        for (String t : terms) {
            raw = highlightAll(raw, t);
        }
        return (start > 0 ? "…" : "") + raw + (end < text.length() ? "…" : "");
    }

    private static int indexOfIgnoreCase(String hay, String needle) {
        return hay.toLowerCase().indexOf(needle.toLowerCase());
    }

    /** 大小写不敏感地把所有 needle 包成 [[needle]] */
    private static String highlightAll(String text, String needle) {
        if (needle.isEmpty()) return text;
        StringBuilder sb = new StringBuilder();
        String low = text.toLowerCase();
        String key = needle.toLowerCase();
        int i = 0;
        while (i < text.length()) {
            int hit = low.indexOf(key, i);
            if (hit < 0) { sb.append(text, i, text.length()); break; }
            sb.append(text, i, hit);
            sb.append("[[").append(text, hit, hit + key.length()).append("]]");
            i = hit + key.length();
        }
        return sb.toString();
    }
}
