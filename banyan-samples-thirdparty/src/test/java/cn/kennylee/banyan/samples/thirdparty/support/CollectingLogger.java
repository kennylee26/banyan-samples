package cn.kennylee.banyan.samples.thirdparty.support;

import org.slf4j.event.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 收集式日志输出：记录每条日志，供测试断言级别、脱敏与串联。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class CollectingLogger implements cn.kennylee.banyan.thirdparty.log.ExchangeLogger {

    /** 收到的日志。 */
    private final List<Entry> entries = new ArrayList<>();

    @Override
    public void log(Level level, String category, String message) {
        entries.add(new Entry(level, category, message));
    }

    /**
     * 获取收到的全部日志。
     *
     * @return 日志列表
     */
    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    /**
     * 是否有指定级别与类别的日志。
     *
     * @param level    级别
     * @param category 类别（包含匹配）
     * @return true 表示有
     */
    public boolean has(Level level, String category) {
        return entries.stream()
                .anyMatch(e -> e.level() == level && e.category().contains(category));
    }

    /**
     * 获取最后一条摘要日志的内容。
     *
     * @return 摘要内容；没有时为空串
     */
    public String summary() {
        return entries.stream()
                .filter(e -> e.category().contains("摘要"))
                .map(Entry::message)
                .reduce((first, second) -> second)
                .orElse("");
    }

    /**
     * 全部日志内容拼成一段文本，便于断言是否含某值。
     *
     * @return 拼接后的文本
     */
    public String allText() {
        StringBuilder builder = new StringBuilder();
        entries.forEach(e -> builder.append(e.message()).append('\n'));
        return builder.toString();
    }

    /**
     * 清空已收到的日志。
     */
    public void clear() {
        entries.clear();
    }

    /**
     * 一条日志。
     *
     * @param level    级别
     * @param category 类别
     * @param message  内容
     */
    public record Entry(Level level, String category, String message) {
    }
}
