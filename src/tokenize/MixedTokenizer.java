package tokenize;

import java.util.ArrayList;
import java.util.List;

/**
 * 中英混合分词器。
 *  - 中文（CJK 范围）：bigram，"机器学习" -> ["机器","器学","学习"]
 *  - 英文 / 数字：连续的 [a-zA-Z0-9]+ 取整段 token，统一转小写
 *  - 其他字符（空白、标点）：作为切分点丢弃
 *
 * Bigram 是中文搜索引擎里最简单可用的方案：实现 30 行代码，召回率高，
 * 不需要词典。代价是会引入"器学"这种伪词，但对小型项目影响很小。
 */
public class MixedTokenizer implements Tokenizer {

    @Override
    public List<String> tokenize(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isEmpty()) return out;

        StringBuilder en = new StringBuilder();
        char prevCJK = 0;        // 上一次的中文字符，用于和当前字符拼成 bigram

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (isCJK(c)) {
                // 切断英文 token
                flushEnglish(en, out);
                out.add(String.valueOf(c));                    // 单字也算一个 token，召回更稳
                if (prevCJK != 0) {
                    out.add(new String(new char[]{prevCJK, c})); // 标准 bigram
                }
                prevCJK = c;
            } else if (isAlphaNum(c)) {
                en.append(Character.toLowerCase(c));
                prevCJK = 0;
            } else {
                // 标点 / 空白
                flushEnglish(en, out);
                prevCJK = 0;
            }
        }
        flushEnglish(en, out);
        return out;
    }

    private static void flushEnglish(StringBuilder en, List<String> out) {
        if (en.length() > 0) {
            out.add(en.toString());
            en.setLength(0);
        }
    }

    private static boolean isCJK(char c) {
        // CJK Unified Ideographs 主区。够覆盖常用汉字。
        return c >= 0x4E00 && c <= 0x9FFF;
    }

    private static boolean isAlphaNum(char c) {
        return (c >= 'a' && c <= 'z')
            || (c >= 'A' && c <= 'Z')
            || (c >= '0' && c <= '9');
    }
}
