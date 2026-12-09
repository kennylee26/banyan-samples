package cn.kennylee.banyan.samples.thirdparty.fake;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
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
            if (name.equalsIgnoreCase("token") || name.equalsIgnoreCase("sign")
                    || name.equalsIgnoreCase("authorization")) {
                headerCopy.put(name, value);
            }
        });
        data.put("headers", headerCopy);
        return success(data);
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
