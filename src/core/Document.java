package core;

import java.io.Serializable;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 一个被索引的文档。
 * 用 String 存路径而非 Path，避免 sun.nio.fs.WindowsPath 序列化失败。
 *
 * length        token 总数，用于 TF 归一化
 * snippetCache  文档前 N 个字符的缓存，用于 UI 提取上下文片段
 */
public class Document implements Serializable {
    private static final long serialVersionUID = 2L;

    public final int id;
    private final String pathStr;
    public int length;
    public String snippetCache;

    public Document(int id, Path path) {
        this.id = id;
        this.pathStr = path.toString();
    }

    public Path path() { return Paths.get(pathStr); }
    public String pathString() { return pathStr; }
}
