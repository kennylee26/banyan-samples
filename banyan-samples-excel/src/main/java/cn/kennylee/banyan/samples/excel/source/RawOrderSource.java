package cn.kennylee.banyan.samples.excel.source;

import cn.kennylee.banyan.excel.exporter.BatchSource;
import cn.kennylee.banyan.excel.exporter.ExportCursor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 按列号表达的行数据源，供无表头导出使用。
 *
 * @author kennylee
 * @since 0.1.0
 */
public class RawOrderSource implements BatchSource<Map<String, Object>> {

    /** 全量数据。 */
    private final List<Map<String, Object>> data;

    /**
     * 构造实例。
     *
     * @param data 全量数据
     */
    public RawOrderSource(List<Map<String, Object>> data) {
        this.data = data;
    }

    @Override
    public List<Map<String, Object>> loadNextBatch(ExportCursor cursor, int batchSize) {
        int from = cursor.exportedCount();
        if (from >= data.size()) {
            return List.of();
        }
        int to = Math.min(data.size(), from + batchSize);
        return new ArrayList<>(data.subList(from, to));
    }
}
