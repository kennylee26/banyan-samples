package cn.kennylee.banyan.samples.excel.parser.model;

import java.math.BigDecimal;

/**
 * 无表头读取后按列号转出的订单视图。
 *
 * @param orderNo 订单号（A 列）
 * @param mobile  手机号（B 列）
 * @param amount  金额（C 列）
 * @author kennylee
 * @since 0.1.0
 */
public record RawOrderView(String orderNo, String mobile, BigDecimal amount) {
}
