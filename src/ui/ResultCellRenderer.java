package ui;

import search.SearchResult;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * 结果列表的单元格：路径在上、snippet 在下，命中词用 HTML &lt;b&gt;&lt;font color&gt; 标红。
 * Snippet 文本里 [[xxx]] 是 Searcher 标的占位，这里替换成 HTML 标签。
 */
public class ResultCellRenderer extends JPanel implements ListCellRenderer<SearchResult> {

    private final JLabel pathLabel = new JLabel();
    private final JLabel scoreLabel = new JLabel();
    private final JLabel snippetLabel = new JLabel();

    public ResultCellRenderer() {
        setLayout(new BorderLayout(0, 2));
        setBorder(new EmptyBorder(6, 8, 6, 8));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        pathLabel.setFont(new Font("Microsoft YaHei", Font.BOLD, 14));
        scoreLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 11));
        scoreLabel.setForeground(new Color(0x888888));
        header.add(pathLabel, BorderLayout.WEST);
        header.add(scoreLabel, BorderLayout.EAST);

        snippetLabel.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));

        add(header, BorderLayout.NORTH);
        add(snippetLabel, BorderLayout.CENTER);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends SearchResult> list, SearchResult r,
                                                  int index, boolean isSelected, boolean cellHasFocus) {
        pathLabel.setText(r.doc.path().getFileName().toString());
        scoreLabel.setText(String.format("分数 %.4f  ·  %s", r.score, r.doc.pathString()));
        snippetLabel.setText(toHtml(r.snippet));

        if (isSelected) {
            setBackground(new Color(0xE6E0CC));
        } else {
            setBackground(index % 2 == 0 ? Color.WHITE : new Color(0xF7F4EC));
        }
        return this;
    }

    private static String toHtml(String s) {
        if (s == null || s.isEmpty()) return "";
        // 先把 HTML 危险字符转义，再把 [[xxx]] 替换成红色加粗
        String esc = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        esc = esc.replace("[[", "<b><font color='#C0392B'>")
                 .replace("]]", "</font></b>");
        return "<html><div style='width:880px'>" + esc + "</div></html>";
    }
}
