# note-search · 本地笔记全文检索

Java 写的本地搜索：扫描 Markdown 笔记建立倒排索引，支持中英文混合分词，检索时打分并生成带上下文的摘要（snippet），界面用 Swing。

## 结构

```
src/core/        Document、FileMeta、Posting
src/index/       Indexer（增量 sync）、InvertedIndex
src/tokenize/    Tokenizer 接口与 MixedTokenizer（中英混合分词）
src/search/      Searcher、SearchResult
src/ui/          Main、SearchFrame、ResultCellRenderer
src/SmokeTest    端到端冒烟测试：扫 data/sample 建索引，验证打分与摘要
src/SaveTest     复现"索引保存失败"的最小用例
data/sample/     示例笔记
index.bin        序列化后的索引（构建产物，不入库）
```

增量同步靠 `FileMeta` 记录的文件元信息判断新增、修改、删除，不会每次全量重建。

## 运行

```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java | ForEach-Object FullName)
java -cp out ui.Main        # 图形界面
java -cp out SmokeTest      # 终端跑端到端测试，不需要 GUI
```

## 说明

- `index.bin` 是构建产物，已被忽略；删掉后重新扫描即可重建。
- 示例数据只有三篇笔记，用来验证链路；换成自己的笔记目录就能直接用。
