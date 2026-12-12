package core;

import java.io.Serializable;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/**
 * 文件指纹。增量索引靠它判断一个文件相对上次启动是否变化。
 * 只看 mtime + size 即可，工业级 Lucene 也是这套方案。
 *
 * 注意：用 String 存路径而非 Path，因为 sun.nio.fs.WindowsPathWithAttributes
 * 不实现 Serializable，会让整个索引无法持久化。
 */
public class FileMeta implements Serializable {
    private static final long serialVersionUID = 2L;

    private final String pathStr;
    public final long lastModified;
    public final long size;

    public FileMeta(Path path, long lastModified, long size) {
        this.pathStr = path.toString();
        this.lastModified = lastModified;
        this.size = size;
    }

    public Path path() { return Paths.get(pathStr); }
    public String pathString() { return pathStr; }

    public boolean sameAs(FileMeta o) {
        return o != null && lastModified == o.lastModified && size == o.size;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof FileMeta)) return false;
        FileMeta f = (FileMeta) o;
        return lastModified == f.lastModified && size == f.size && pathStr.equals(f.pathStr);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pathStr, lastModified, size);
    }
}
