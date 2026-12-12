package search;

import core.Document;

/**
 * 一条搜索结果。
 *  doc      命中的文档
 *  score    TF-IDF 综合分
 *  snippet  含关键词的上下文片段（已带 <mark>...</mark> 标记给 UI 用）
 */
public class SearchResult implements Comparable<SearchResult> {
    public final Document doc;
    public final double score;
    public final String snippet;

    public SearchResult(Document doc, double score, String snippet) {
        this.doc = doc;
        this.score = score;
        this.snippet = snippet;
    }

    /** 倒序：分数高的排前面 */
    @Override
    public int compareTo(SearchResult o) {
        return Double.compare(o.score, this.score);
    }
}
