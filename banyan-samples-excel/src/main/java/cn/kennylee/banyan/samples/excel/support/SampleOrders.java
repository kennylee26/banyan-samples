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

    /** 列号：订单号。 */
    private static final String COL_ORDER_NO = "A";

    /** 列号：客户。 */
    private static final String COL_CUSTOMER = "B";

    /** 列号：金额。 */
    private static final String COL_AMOUNT = "C";

    /** 列号：状态。 */
    private static final String COL_STATUS = "D";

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
            row.put(COL_ORDER_NO, String.format(Locale.ROOT, "ORD-%05d", i + 1));
            row.put(COL_CUSTOMER, "客户" + (i % 10));
            row.put(COL_AMOUNT, BigDecimal.valueOf(100L + i));
            row.put(COL_STATUS, i % 2 == 0 ? "PAID" : "PENDING");
            rows.add(row);
        }
        return rows;
    }
}
