package index;

import core.Document;
import core.FileMeta;
import tokenize.Tokenizer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 索引构建与维护。
 *
 * 三层加速：
 *   1. 早过滤：按后缀 / 大小 / 黑名单目录 在路径阶段就剔除大多数文件
 *   2. 多线程并行解析：I/O 密集型任务，线程池吃满
 *   3. 持久化 + 增量：mtime + size 做指纹，二次启动只处理差异
 *
 * 这套方案对应工业界 Lucene 的 segment 增量思想。
 */
public class Indexer {

    private static final Set<String> ALLOWED_EXT = new HashSet<>(Arrays.asList(
            ".txt", ".md", ".java", ".py", ".js", ".ts", ".json", ".xml", ".html", ".css", ".log"
    ));
    private static final long MAX_FILE_BYTES = 5 * 1024 * 1024; // 5MB
    private static final String[] DIR_BLACKLIST = {
            "node_modules", ".git", ".svn", "target", "build", "dist", "out", "bin", ".idea"
    };
    private static final int SNIPPET_CACHE_LEN = 4000; // 每个文档最多缓存 4000 字符用于 UI 片段

    private final InvertedIndex index;
    private final Tokenizer tokenizer;

    /** 进度回调，可选。null 表示不回调。 */
    public Consumer<String> progress;

    public Indexer(InvertedIndex index, Tokenizer tokenizer) {
        this.index = index;
        this.tokenizer = tokenizer;
    }

    public InvertedIndex getIndex() { return index; }

    /* ===================== 持久化 ===================== */

    public static InvertedIndex loadOrEmpty(Path indexFile) {
        if (!Files.exists(indexFile)) return new InvertedIndex();
        try (ObjectInputStream in = new ObjectInputStream(
                new BufferedInputStream(Files.newInputStream(indexFile)))) {
            return (InvertedIndex) in.readObject();
        } catch (Exception e) {
            System.err.println("[Indexer] 索引文件损坏，回退到空索引：" + e.getMessage());
            return new InvertedIndex();
        }
    }

    public void saveTo(Path indexFile) throws IOException {
        Path parent = indexFile.toAbsolutePath().getParent();
        if (parent != null && !Files.exists(parent)) Files.createDirectories(parent);
        try (ObjectOutputStream out = new ObjectOutputStream(
                new BufferedOutputStream(Files.newOutputStream(indexFile)))) {
            out.writeObject(index);
        }
    }

    /* ===================== 增量同步 ===================== */

    /**
     * 同步给定根目录到索引。会扫描全部当前文件，按指纹算出 added / modified / deleted，
     * 只针对差异部分更新索引。返回每类数量，UI 可以显示进度。
     */
    public int[] sync(Path root) throws Exception {
        // 1. 当前文件指纹（只 stat 不读）。key 用绝对路径字符串以保证可序列化。
        Map<String, FileMeta> current = scanCurrent(root);
        Map<String, FileMeta> old = index.snapshotMetas();

        Set<String> toAdd = new HashSet<>();
        Set<String> toDelete = new HashSet<>();
        Set<String> toModify = new HashSet<>();

        for (String p : current.keySet()) {
            FileMeta o = old.get(p);
            if (o == null)                       toAdd.add(p);
            else if (!current.get(p).sameAs(o))  toModify.add(p);
        }
        for (String p : old.keySet()) {
            if (!current.containsKey(p)) toDelete.add(p);
        }

        report("差异检测：新增 " + toAdd.size() + "，修改 " + toModify.size() + "，删除 " + toDelete.size());

        // 2. 删除：先从索引里抹掉
        for (String p : toDelete)  index.removeDocument(Paths.get(p));
        for (String p : toModify)  index.removeDocument(Paths.get(p));

        // 3. 新增 + 修改：并发解析
        Set<String> toIndex = new HashSet<>();
        toIndex.addAll(toAdd);
        toIndex.addAll(toModify);
        parallelIndex(toIndex, current);

        return new int[]{toAdd.size(), toModify.size(), toDelete.size()};
    }

    /* ===================== 扫描 + 解析 ===================== */

    private Map<String, FileMeta> scanCurrent(Path root) throws IOException {
        Map<String, FileMeta> result = new HashMap<>();
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isRegularFile)
                  .filter(this::shouldIndex)
                  .forEach(p -> {
                      try {
                          long mtime = Files.getLastModifiedTime(p).toMillis();
                          long size = Files.size(p);
                          if (size > MAX_FILE_BYTES) return;
                          result.put(p.toString(), new FileMeta(p, mtime, size));
                      } catch (IOException ignored) {}
                  });
        }
        return result;
    }

    private boolean shouldIndex(Path p) {
        String s = p.toString().replace('\\', '/').toLowerCase();
        for (String black : DIR_BLACKLIST) {
            if (s.contains("/" + black + "/")) return false;
        }
        int dot = s.lastIndexOf('.');
        if (dot < 0) return false;
        return ALLOWED_EXT.contains(s.substring(dot));
    }

    private void parallelIndex(Set<String> files, Map<String, FileMeta> currentMetas) throws Exception {
        if (files.isEmpty()) return;
        int threads = Math.max(2, Runtime.getRuntime().availableProcessors());
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();
        int total = files.size();
        int[] done = {0};

        for (String pStr : files) {
            Path p = Paths.get(pStr);
            futures.add(pool.submit(() -> {
                try {
                    indexOne(p, currentMetas.get(pStr));
                } catch (Exception e) {
                    // 单个文件出错不能整体崩
                }
                synchronized (done) {
                    done[0]++;
                    if (done[0] % 50 == 0 || done[0] == total) {
                        report("已索引 " + done[0] + " / " + total);
                    }
                }
            }));
        }
        for (Future<?> f : futures) f.get();
        pool.shutdown();
    }

    private void indexOne(Path p, FileMeta meta) throws IOException {
        // 读全文（受 5MB 限制）
        byte[] bytes = Files.readAllBytes(p);
        String text = new String(bytes, StandardCharsets.UTF_8);

        // 分词 + 统计 tf
        List<String> tokens = tokenizer.tokenize(text);
        Map<String, Integer> tfMap = new HashMap<>();
        for (String t : tokens) tfMap.merge(t, 1, Integer::sum);

        // 写入索引
        Document doc = index.newDocument(p);
        doc.length = tokens.size();
        doc.snippetCache = text.length() > SNIPPET_CACHE_LEN
                ? text.substring(0, SNIPPET_CACHE_LEN)
                : text;
        for (Map.Entry<String, Integer> e : tfMap.entrySet()) {
            index.addTerm(e.getKey(), doc.id, e.getValue());
        }
        index.putMeta(meta);
    }

    private void report(String msg) {
        if (progress != null) progress.accept(msg);
    }
}
