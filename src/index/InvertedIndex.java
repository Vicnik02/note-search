package index;

import core.Document;
import core.FileMeta;
import core.Posting;

import java.io.Serializable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 倒排索引核心数据结构。
 *  term         -> 倒排链 List&lt;Posting&gt;
 *  docId        -> Document
 *  pathString   -> FileMeta（增量更新用；用 String 做 key 以保证可序列化）
 *
 * 全部 Serializable，可以一把序列化到磁盘。
 */
public class InvertedIndex implements Serializable {
    private static final long serialVersionUID = 2L;

    private final Map<String, List<Posting>> index = new HashMap<>();
    private final Map<Integer, Document> docs = new HashMap<>();
    private final Map<String, FileMeta> metas = new HashMap<>();
    private int nextDocId = 0;

    public synchronized Document newDocument(Path path) {
        Document d = new Document(nextDocId++, path);
        docs.put(d.id, d);
        return d;
    }

    /** 把 (term, docId, tf) 插入索引。同一 term 同一 doc 只保留一条 Posting，tf 累加。 */
    public synchronized void addTerm(String term, int docId, int tfDelta) {
        List<Posting> list = index.computeIfAbsent(term, k -> new ArrayList<>());
        for (int i = list.size() - 1; i >= 0; i--) {
            Posting p = list.get(i);
            if (p.docId == docId) { p.tf += tfDelta; return; }
            if (p.docId < docId)  {
                Posting np = new Posting(docId);
                np.tf = tfDelta;
                list.add(i + 1, np);
                return;
            }
        }
        Posting p = new Posting(docId);
        p.tf = tfDelta;
        list.add(0, p);
    }

    /** 移除某文档的所有痕迹。增量更新时先 remove 再 add。 */
    public synchronized void removeDocument(Path path) {
        String key = path.toString();
        FileMeta meta = metas.remove(key);
        if (meta == null) return;
        Document target = null;
        for (Document d : docs.values()) {
            if (d.pathString().equals(key)) { target = d; break; }
        }
        if (target == null) return;
        int rid = target.id;
        docs.remove(rid);
        for (List<Posting> list : index.values()) {
            list.removeIf(p -> p.docId == rid);
        }
    }

    public synchronized void putMeta(FileMeta m) { metas.put(m.pathString(), m); }
    public synchronized FileMeta getMeta(Path p) { return metas.get(p.toString()); }
    /** 返回 path-string -> meta 的快照，供 Indexer 做差异计算 */
    public synchronized Map<String, FileMeta> snapshotMetas() {
        return new HashMap<>(metas);
    }

    public List<Posting> postingsOf(String term) {
        return index.getOrDefault(term, Collections.emptyList());
    }

    public Document docOf(int id) { return docs.get(id); }
    public int totalDocs()        { return docs.size(); }
    public int distinctTerms()    { return index.size(); }
}
