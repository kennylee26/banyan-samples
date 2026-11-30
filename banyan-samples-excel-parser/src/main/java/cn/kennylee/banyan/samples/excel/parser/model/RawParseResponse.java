package cn.kennylee.banyan.samples.excel.parser.model;

import java.util.List;

/**
 * 无表头按列号解析的响应。
 *
 * @param totalRows 实际读取行数
 * @param truncated 是否因最大行数截断
 * @param rows      按列号转出的行
 * @author kennylee
 * @since 0.1.0
 */
public record RawParseResponse(int totalRows, boolean truncated, List<RawOrderView> rows) {

    /**
     * 复制列表，避免外部修改。
     */
    public RawParseResponse {
        rows = rows == null ? List.of() : List.copyOf(rows);
    }
}
