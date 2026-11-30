package cn.kennylee.banyan.samples.excel.support;

import cn.kennylee.banyan.samples.excel.model.OrderRow;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 样例数据工厂，供接口、测试与启动演示复用。
 *
 * @author kennylee
 * @since 0.1.0
 */
public final class SampleOrders {

    private SampleOrders() {
    }

    /**
     * 生成示例订单。
     *
     * @param count 数量
     * @return 示例订单
     */
    public static List<OrderRow> of(int count) {
        List<OrderRow> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(new OrderRow(
                String.format(Locale.ROOT, "ORD-%05d", i + 1),
                "客户" + (i % 10),
                BigDecimal.valueOf(100L + i),
                i % 2 == 0 ? "PAID" : "PENDING"));
        }
        return rows;
    }

    /**
     * 生成按列号表达的示例订单，key 为大写列名（A/B/C/D）。
     *
     * @param count 数量
     * @return 示例订单行
     */
    public static List<Map<String, Object>> raw(int count) {
        List<Map<String, Object>> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("A", String.format(Locale.ROOT, "ORD-%05d", i + 1));
            row.put("B", "客户" + (i % 10));
            row.put("C", BigDecimal.valueOf(100L + i));
            row.put("D", i % 2 == 0 ? "PAID" : "PENDING");
            rows.add(row);
        }
        return rows;
    }
}
