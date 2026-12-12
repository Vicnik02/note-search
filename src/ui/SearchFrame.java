package ui;

import index.Indexer;
import index.InvertedIndex;
import search.SearchResult;
import search.Searcher;
import tokenize.MixedTokenizer;
import tokenize.Tokenizer;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * 主窗口。三块：
 *   顶部：选目录 + 状态条（索引耗时 / 文档数）
 *   中部：搜索框 + 搜索按钮
 *   下部：结果列表（含高亮 snippet），双击打开文件
 *
 * <!-- METHODS_PLACEHOLDER -->
 */
public class SearchFrame extends JFrame {

    private static final Path INDEX_FILE = Paths.get("index.bin");

    private final Tokenizer tokenizer = new MixedTokenizer();
    private InvertedIndex index = Indexer.loadOrEmpty(INDEX_FILE);
    private final Indexer indexer = new Indexer(index, tokenizer);
    private final Searcher searcher = new Searcher(index, tokenizer);

    private JLabel statusLabel;
    private JTextField queryField;
    private JList<SearchResult> resultList;
    private DefaultListModel<SearchResult> listModel;

    public SearchFrame() {
        super("MyNoteSearch · 本地笔记搜索");
        setSize(960, 640);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        buildUI();
        statusLabel.setText("就绪。索引内文档：" + index.totalDocs() + "，词条：" + index.distinctTerms());
    }

    /* ===================== UI 布局 ===================== */

    private void buildUI() {
        Color bg = new Color(0xF7F7F2);
        getContentPane().setBackground(bg);
        setLayout(new BorderLayout(10, 10));
        ((JComponent) getContentPane()).setBorder(new EmptyBorder(10, 12, 12, 12));

        // 顶部：选目录 + 状态
        JPanel top = new JPanel(new BorderLayout(8, 4));
        top.setBackground(bg);
        JButton chooseBtn = new JButton("选择目录并建索引");
        chooseBtn.addActionListener(this::onChooseDir);
        statusLabel = new JLabel(" ");
        statusLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        statusLabel.setForeground(new Color(0x555555));
        top.add(chooseBtn, BorderLayout.WEST);
        top.add(statusLabel, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        // 中部：搜索框
        JPanel mid = new JPanel(new BorderLayout(8, 0));
        mid.setBackground(bg);
        queryField = new JTextField();
        queryField.setFont(new Font("Microsoft YaHei", Font.PLAIN, 18));
        queryField.addActionListener(this::onSearch);
        JButton searchBtn = new JButton("搜索");
        searchBtn.addActionListener(this::onSearch);
        mid.add(queryField, BorderLayout.CENTER);
        mid.add(searchBtn, BorderLayout.EAST);

        // 下部：结果列表
        listModel = new DefaultListModel<>();
        resultList = new JList<>(listModel);
        resultList.setCellRenderer(new ResultCellRenderer());
        resultList.setFixedCellHeight(72);
        resultList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) openSelected();
            }
        });
        JScrollPane sp = new JScrollPane(resultList);

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setBackground(bg);
        center.add(mid, BorderLayout.NORTH);
        center.add(sp, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }

    /* ===================== 事件处理 ===================== */

    private void onChooseDir(ActionEvent e) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("选择要索引的目录");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File dir = chooser.getSelectedFile();
        Path root = dir.toPath();

        // 在后台线程跑索引，避免 UI 卡死
        statusLabel.setText("正在扫描 " + root + " ...");
        setSearchEnabled(false);
        long t0 = System.currentTimeMillis();

        SwingWorker<int[], String> worker = new SwingWorker<>() {
            @Override
            protected int[] doInBackground() throws Exception {
                indexer.progress = msg -> publish(msg);
                return indexer.sync(root);
            }

            @Override
            protected void process(java.util.List<String> chunks) {
                if (!chunks.isEmpty()) statusLabel.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                try {
                    int[] r = get();
                    long ms = System.currentTimeMillis() - t0;
                    indexer.saveTo(INDEX_FILE);
                    statusLabel.setText(String.format(
                            "完成。新增 %d / 修改 %d / 删除 %d。文档总数 %d，词条 %d，耗时 %d ms",
                            r[0], r[1], r[2], index.totalDocs(), index.distinctTerms(), ms));
                } catch (Exception ex) {
                    statusLabel.setText("索引失败：" + ex.getMessage());
                }
                setSearchEnabled(true);
            }
        };
        worker.execute();
    }

    private void onSearch(ActionEvent e) {
        String q = queryField.getText().trim();
        listModel.clear();
        if (q.isEmpty()) return;
        if (index.totalDocs() == 0) {
            statusLabel.setText("索引为空，请先选择目录建索引。");
            return;
        }
        long t0 = System.nanoTime();
        List<SearchResult> results = searcher.search(q, 50);
        long us = (System.nanoTime() - t0) / 1000;
        for (SearchResult r : results) listModel.addElement(r);
        statusLabel.setText("命中 " + results.size() + " 条，用时 " + us + " µs");
    }

    private void openSelected() {
        SearchResult r = resultList.getSelectedValue();
        if (r == null) return;
        try {
            Desktop.getDesktop().open(r.doc.path().toFile());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "打不开文件：" + ex.getMessage());
        }
    }

    private void setSearchEnabled(boolean on) {
        queryField.setEnabled(on);
    }
}
