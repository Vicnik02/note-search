package core;

import java.io.Serializable;

/**
 * 倒排链中的一项：某个词在某文档里的出现情况。
 * docId    文档编号（在 Indexer 里递增分配）
 * tf       term frequency，词在该文档里的出现次数
 */
public class Posting implements Serializable {
    private static final long serialVersionUID = 1L;

    public final int docId;
    public int tf;

    public Posting(int docId) {
        this.docId = docId;
        this.tf = 1;
    }

    @Override
    public String toString() {
        return "Posting{doc=" + docId + ", tf=" + tf + "}";
    }
}
