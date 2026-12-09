/**
 * 第三方适配器样例：按平台分包，每个平台一个包、一个适配器。
 *
 * <p>{@code order} 订单平台、{@code logistics} 物流平台、{@code notice} 通知平台；
 * {@code support} 放跨平台公共件。适配器负责拼请求与翻译失败，鉴权、签名、判定、
 * 解包、重试与日志由各平台配置类里的客户端 definition 声明。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
package cn.kennylee.banyan.samples.thirdparty.adapter;
