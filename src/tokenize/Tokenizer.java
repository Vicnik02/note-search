package tokenize;

import java.util.List;

/**
 * 分词器策略接口。
 * 不同实现：纯英文按空白切、纯中文 bigram、中英混合……可以热插拔。
 */
public interface Tokenizer {
    /** 把一段文本切成 token 列表。同一 token 的多次出现会重复出现在结果里，便于上层统计 tf。 */
    List<String> tokenize(String text);
}
