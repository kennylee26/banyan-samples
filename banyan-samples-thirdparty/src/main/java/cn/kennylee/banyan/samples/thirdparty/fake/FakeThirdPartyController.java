package cn.kennylee.banyan.samples.thirdparty.fake;

import cn.kennylee.banyan.openapi.sign.annotation.OpenApiSigned;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 假第三方的可控端点。
 *
 * <p>每个端点对应防腐层的一项能力：正常调用、业务码失败、服务器失败、慢响应、
 * 令牌保护、令牌发放、重定向、二进制、请求回显。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
@RestController
@RequestMapping("/fake")
public class FakeThirdPartyController {

    /** 成功业务码。 */
    public static final String SUCCESS_CODE = "0";

    /** 令牌失效业务码。 */
    public static final String TOKEN_INVALID_CODE = "400001";

    /** 回显的请求头：鉴权、签名与令牌相关。 */
    private static final Set<String> ECHO_HEADERS = Set.of(
            "token", "sign", "authorization", "x-app-key", "x-sign", "x-timestamp");

    /** 当前令牌版本。 */
    private final AtomicInteger tokenVersion = new AtomicInteger();

    /** 令牌请求次数。 */
    private final AtomicInteger tokenRequests = new AtomicInteger();

    /**
     * 正常调用：返回成功业务码与 data 字段。
     *
     * @param orderNo 订单号
     * @return 成功响应
     */
    @GetMapping("/orders")
    public Map<String, Object> orders(@RequestParam(required = false) String orderNo) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderNo", orderNo == null ? "X1" : orderNo);
        data.put("amount", 100);
        return success(data);
    }

    /**
     * 业务码失败：HTTP 200 但业务码表示失败。
     *
     * @return 业务失败响应
     */
    @GetMapping("/biz-fail")
    public Map<String, Object> bizFail() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", "1001");
        body.put("msg", "余额不足");
        return body;
    }

    /**
     * 服务器失败：HTTP 500。
     *
     * @return 500 响应
     */
    @GetMapping("/server-fail")
    public ResponseEntity<Map<String, Object>> serverFail() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "internal");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    /**
     * 业务码失败（POST 版本，供 POST 接口的适配器样例使用）。
     *
     * @return 业务失败响应
     */
    @PostMapping("/biz-fail")
    public Map<String, Object> bizFailPost() {
        return bizFail();
    }

    /**
     * 服务器失败（POST 版本，供 POST 接口的适配器样例使用）。
     *
     * @return 500 响应
     */
    @PostMapping("/server-fail")
    public ResponseEntity<Map<String, Object>> serverFailPost() {
        return serverFail();
    }

    /**
     * 慢响应：延迟后返回，用于触发读取超时。
     *
     * @param delayMillis 延迟毫秒数
     * @return 成功响应
     * @throws InterruptedException 延迟被中断
     */
    @GetMapping("/slow")
    public Map<String, Object> slow(@RequestParam(defaultValue = "500") long delayMillis)
            throws InterruptedException {
        Thread.sleep(delayMillis);
        return success(Map.of("orderNo", "SLOW"));
    }

    /**
     * 发放令牌：每次发放新版本，旧版本失效。
     *
     * @return 含 token 的响应
     */
    @PostMapping("/token")
    public Map<String, Object> token() {
        tokenRequests.incrementAndGet();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", "token-" + tokenVersion.incrementAndGet());
        data.put("expiresIn", 3600);
        return success(data);
    }

    /**
     * 需要令牌的受保护端点：令牌缺失或不匹配时返回令牌失效业务码。
     *
     * @param token 请求头里的令牌
     * @return 成功或令牌失效响应
     */
    @GetMapping("/protected")
    public Map<String, Object> protectedEndpoint(
            @RequestHeader(value = "token", required = false) String token) {
        String current = "token-" + tokenVersion.get();
        if (token == null || !token.equals(current)) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("code", TOKEN_INVALID_CODE);
            body.put("msg", "令牌失效");
            return body;
        }
        return success(Map.of("orderNo", "PROTECTED"));
    }

    /**
     * 重定向到 /fake/orders。
     *
     * @return 302 响应
     */
    @GetMapping("/redirect")
    public ResponseEntity<Void> redirect() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, "/fake/orders?orderNo=REDIRECTED")
                .build();
    }

    /**
     * 二进制响应。
     *
     * @return 二进制内容
     */
    @GetMapping("/binary")
    public ResponseEntity<byte[]> binary() {
        byte[] bytes = "binary-content".getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    /**
     * 回显请求：请求体与关键请求头原样返回。
     *
     * @param body    请求体
     * @param headers 请求头
     * @return 回显内容
     */
    @PostMapping("/echo")
    public Map<String, Object> echo(@RequestBody(required = false) String body,
                                    @RequestHeader Map<String, String> headers) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("body", body);
        Map<String, String> headerCopy = new LinkedHashMap<>();
        headers.forEach((name, value) -> {
            if (ECHO_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                headerCopy.put(name, value);
            }
        });
        data.put("headers", headerCopy);
        return success(data);
    }

    /**
     * 订单查询：POST JSON 请求体。
     *
     * @return 成功响应
     */
    @PostMapping("/order/query")
    public Map<String, Object> orderQuery() {
        return success(Map.of("order_no", "X1", "amount", 100));
    }

    /**
     * 订单创建：POST JSON 请求体。
     *
     * @return 成功响应
     */
    @PostMapping("/order/create")
    public Map<String, Object> orderCreate() {
        return success(Map.of("order_no", "NEW-1", "amount", 200));
    }

    /**
     * 订单提交：写操作，供适配器演示接口级关闭普通重试。
     *
     * @return 成功响应
     */
    @PostMapping("/order/submit")
    public Map<String, Object> orderSubmit() {
        return success(Map.of("order_no", "SUB-1", "amount", 300));
    }

    /**
     * 订单列表：GET 查询参数。
     *
     * @return 成功响应，data 为订单数组
     */
    @GetMapping("/order/list")
    public Map<String, Object> orderList() {
        return success(List.of(
                Map.of("order_no", "X1", "amount", 100),
                Map.of("order_no", "X2", "amount", 120)));
    }

    /**
     * 订单取消：POST JSON 请求体。
     *
     * @return 成功响应
     */
    @PostMapping("/order/cancel")
    public Map<String, Object> orderCancel() {
        return success(Map.of("cancelled", true));
    }

    /**
     * 创建运单：POST 表单（{@code application/x-www-form-urlencoded}）。
     *
     * @return 成功响应，成功标志是 success 布尔字段
     */
    @PostMapping("/logistics/shipment")
    public Map<String, Object> createShipment() {
        return Map.of("success", true,
                "data", Map.of("shipmentNo", "S1", "status", "CREATED"));
    }

    /**
     * 删除运单：DELETE。
     *
     * @return 成功响应
     */
    @DeleteMapping("/logistics/shipment")
    public Map<String, Object> deleteShipment() {
        return Map.of("success", true, "data", Map.of("deleted", true));
    }

    /**
     * 查询运单：GET + 查询参数。
     *
     * @param shipmentNo 运单号
     * @return 成功响应
     */
    @GetMapping("/logistics/shipment")
    public Map<String, Object> queryShipment(@RequestParam(defaultValue = "S1") String shipmentNo) {
        return Map.of("success", true,
                "data", Map.of("shipmentNo", shipmentNo, "status", "IN_TRANSIT"));
    }

    /**
     * 物流慢接口：延迟后返回，供适配器验证接口级读取超时。
     *
     * @param delayMillis 延迟毫秒数
     * @return 成功响应
     * @throws InterruptedException 延迟被中断
     */
    @GetMapping("/logistics/slow")
    public Map<String, Object> logisticsSlow(@RequestParam(defaultValue = "500") long delayMillis)
            throws InterruptedException {
        Thread.sleep(delayMillis);
        return Map.of("success", true,
                "data", Map.of("shipmentNo", "S-SLOW", "status", "IN_TRANSIT"));
    }

    /**
     * 物流业务失败：HTTP 200 但 success=false。
     *
     * @return 业务失败响应
     */
    @PostMapping("/logistics/fail")
    public Map<String, Object> logisticsFail() {
        return Map.of("success", false, "code", "L001", "msg", "运单不存在");
    }

    /**
     * 物流回显：请求体与请求头原样返回，供测试断言表单编码与令牌头。
     *
     * @param body    请求体
     * @param headers 请求头
     * @return 成功响应，data 含 body 与 headers
     */
    @PostMapping("/logistics/echo")
    public Map<String, Object> logisticsEcho(@RequestBody(required = false) String body,
                                             @RequestHeader Map<String, String> headers) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("body", body == null ? "" : body);
        data.put("headers", headers);
        return Map.of("success", true, "data", data);
    }

    /**
     * 通知推送：由 sign 模块的拦截器验签，验签失败不会进入本方法。
     *
     * @param body   明文请求体
     * @param notice 额外请求头
     * @param nonce  防重随机串
     * @return 成功响应，回显收到的内容
     */
    @PostMapping("/notice")
    @OpenApiSigned
    public Map<String, Object> notice(@RequestBody(required = false) String body,
                                      @RequestHeader(value = "X-Notice", required = false) String notice,
                                      @RequestHeader(value = "X-Banyan-Nonce", required = false) String nonce) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("received", body == null ? "" : body);
        data.put("notice", notice);
        data.put("nonce", nonce);
        return Map.of("success", true, "data", data);
    }

    /**
     * 令牌请求次数，供测试断言令牌刷新。
     *
     * @return 令牌请求次数
     */
    @GetMapping("/token-requests")
    public Map<String, Object> tokenRequestCount() {
        return success(Map.of("count", tokenRequests.get()));
    }

    /** 构造成功响应。 */
    private Map<String, Object> success(Object data) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", SUCCESS_CODE);
        body.put("msg", "ok");
        body.put("data", data);
        return body;
    }
}
