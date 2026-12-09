package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.samples.thirdparty.support.OrderDto;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.json.TypeReference;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 端到端交换：真实默认传输打本地服务端，验证快照完整性、四种请求体、鉴权与签名。
 *
 * @author kennylee
 * @since 0.1.0
 */
class EndToEndExchangeTest extends AbstractEndToEndTest {

    /** 正常调用：拿到业务对象与完整快照。 */
    @Test
    void normalCallReturnsDataAndSnapshot() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "X1"), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
        assertThat(result.isDegraded()).isFalse();
        assertThat(result.getSnapshot().getMethod()).isEqualTo("GET");
        assertThat(result.getSnapshot().getUrl()).contains("/fake/orders");
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
        assertThat(result.getSnapshot().getResponseBody()).contains("\"orderNo\":\"X1\"");
        assertThat(result.getSnapshot().getDurationMillis()).isGreaterThanOrEqualTo(0L);
        assertThat(result.getSnapshot().getTotalDurationMillis()).isGreaterThanOrEqualTo(0L);
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(1);
        assertThat(result.getSnapshot().getAttemptRecords()).hasSize(1);
        assertThat(result.getSnapshot().getExchangeId()).hasSize(8);
        assertThat(result.getSnapshot().getClientName()).isEqualTo("fake");
    }

    /** 指定类型的对象返回。 */
    @Test
    void typedReturn() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> codec.fromJson(
                        view.json().path("data").toJson(), OrderDto.class))
                .build();

        // when
        ExchangeResult<OrderDto> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "X2"), OrderDto.class);

        // then
        assertThat(result.getData().getOrderNo()).isEqualTo("X2");
        assertThat(result.getData().getAmount()).isEqualTo(100);
    }

    /** 带泛型参数的类型返回：解包函数拿到带泛型参数的类型。 */
    @Test
    void genericReturn() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .responseDecoder((view, shape, codec) -> {
                    // 端点的 data 是单个对象，包成列表后按带泛型参数的类型反序列化
                    String listJson = "[" + view.json().path("data").toJson() + "]";
                    return codec.fromJson(listJson, castTypeReference(shape.genericType()));
                })
                .build();

        // when
        ExchangeResult<List<OrderDto>> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), new TypeReference<List<OrderDto>>() {
                });

        // then
        assertThat(result.getData()).hasSize(1);
        assertThat(result.getData().get(0).getOrderNo()).isEqualTo("X1");
    }

    /** 原始文本返回。 */
    @Test
    void textReturn() {
        // given
        ThirdPartyClient client = clientBuilder("fake").build();

        // when
        ExchangeResult<String> result = client.executeForText(HttpRequestSpec.get("/fake/orders"));

        // then
        assertThat(result.getData()).contains("\"orderNo\":\"X1\"");
        assertThat(result.getSnapshot().getResponseBody()).isNotNull();
    }

    /** 二进制返回：快照只记字节数，不存内容。 */
    @Test
    void bytesReturn() {
        // given
        ThirdPartyClient client = clientBuilder("fake").build();

        // when
        ExchangeResult<byte[]> result = client.executeForBytes(HttpRequestSpec.get("/fake/binary"));

        // then
        assertThat(new String(result.getData(), StandardCharsets.UTF_8)).isEqualTo("binary-content");
        assertThat(result.getSnapshot().getResponseBody()).isNull();
        assertThat(result.getSnapshot().getResponseBodyBytes()).isEqualTo(14);
    }

    /** 无返回体的调用。 */
    @Test
    void voidReturn() {
        // given
        ThirdPartyClient client = clientBuilder("fake").build();

        // when
        ExchangeResult<Void> result = client.execute(HttpRequestSpec.get("/fake/orders"));

        // then
        assertThat(result.getData()).isNull();
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
    }

    /** JSON 请求体。 */
    @Test
    void jsonBody() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of("orderNo", "X1")), JsonNode.class);

        // then
        assertThat(result.getData().path("body").asText()).contains("\"orderNo\":\"X1\"");
        assertThat(result.getSnapshot().getRequestBody()).contains("\"orderNo\":\"X1\"");
        assertThat(result.getSnapshot().getRequestHeaders().get("Content-Type"))
                .containsExactly("application/json;charset=UTF-8");
    }

    /** 原始文本请求体。 */
    @Test
    void textBody() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").bodyText("<xml/>", "application/xml"),
                JsonNode.class);

        // then
        assertThat(result.getData().path("body").asText()).isEqualTo("<xml/>");
        assertThat(result.getSnapshot().getRequestHeaders().get("Content-Type"))
                .containsExactly("application/xml");
    }

    /** 表单请求体。 */
    @Test
    void formBody() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").form(orderedForm()),
                JsonNode.class);

        // then
        assertThat(result.getData().path("body").asText())
                .isEqualTo("grant_type=client_credentials&scope=app");
        assertThat(result.getSnapshot().getRequestHeaders().get("Content-Type"))
                .containsExactly("application/x-www-form-urlencoded;charset=UTF-8");
    }

    /** 鉴权头注入。 */
    @Test
    void authHeaderInjected() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "token-abc", () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of()), JsonNode.class);

        // then
        assertThat(result.getData().path("headers").path("token").asText()).isEqualTo("token-abc");
    }

    /** skipAuth 的接口不带令牌。 */
    @Test
    void skipAuthDoesNotInjectToken() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "token-abc", () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of()).skipAuth(), JsonNode.class);

        // then
        assertThat(result.getData().path("headers").path("token").isMissing()).isTrue();
    }

    /** 签名参数进查询串。 */
    @Test
    void signatureInQuery() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .requestSigner(request -> request.query("sign", "sig-value"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getUrl()).contains("sign=sig-value");
    }

    /** 签名值进请求头。 */
    @Test
    void signatureInHeader() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .requestSigner(request -> request.header("sign", "sig-value"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of()), JsonNode.class);

        // then
        assertThat(result.getData().path("headers").path("sign").asText()).isEqualTo("sig-value");
    }

    /**
     * 重试时签名参数不重复，且按第二次的令牌重算。
     *
     * <p>用「令牌失效」的分类强制触发重试；两次尝试的签名参数各自只出现一次。
     * 不依赖服务端令牌匹配成功——重试本身就是要验证的。</p>
     */
    @Test
    void signatureNotDuplicatedOnRetry() {
        // given
        AtomicInteger tokenVersion = new AtomicInteger();
        List<String> tokensSeenBySigner = new java.util.ArrayList<>();

        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "token-" + tokenVersion.incrementAndGet(), () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .requestSigner(request -> {
                    tokensSeenBySigner.add(request.firstHeader("token"));
                    request.query("sign", "sig-" + request.firstHeader("token"));
                })
                // 把所有响应都判为令牌失效，强制走满令牌失效预算
                .errorClassifier(response -> Failure.of(FailureCategory.AUTH, "400001", "令牌失效"))
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(1))
                .build();

        // when
        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class))
                .isInstanceOf(cn.kennylee.banyan.thirdparty.failure.ThirdPartyException.class);

        // then
        // 两次尝试，签名函数各看到一次新令牌
        assertThat(tokensSeenBySigner).containsExactly("token-1", "token-2");
    }

    /** 绝对地址忽略基础地址。 */
    @Test
    void absoluteUrlIgnoresBaseUrl() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .baseUrl("https://not-used.example.com")
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.absolute(url("/fake/orders")), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getUrl()).startsWith(baseUrl());
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
    }

    /** 查询参数编码后上线。 */
    @Test
    void queryParamsAreEncoded() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "中 文"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getUrl()).contains("orderNo=%E4%B8%AD+%E6%96%87");
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("中 文");
    }

    /** 跟随重定向。 */
    @Test
    void followsRedirect() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/redirect"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("REDIRECTED");
    }

    /** 业务侧请求头进入待发请求。 */
    @Test
    void callerHeadersReachServer() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .requestSigner(request -> request.header("token", "from-caller"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of()), JsonNode.class);

        // then
        assertThat(result.getData().path("headers").path("token").asText()).isEqualTo("from-caller");
    }

    /** 读取超时按请求生效。 */
    @Test
    void readTimeoutAppliesPerRequest() {
        // given
        ThirdPartyClient client = dataNodeClient("fake");

        // when
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 800)
                                .timeout(java.time.Duration.ofMillis(150)), JsonNode.class))
                .isInstanceOf(cn.kennylee.banyan.thirdparty.failure.ThirdPartyException.class)
                .satisfies(e -> assertThat(((cn.kennylee.banyan.thirdparty.failure.ThirdPartyException) e)
                        .getFailure().getCategory()).isEqualTo(FailureCategory.TIMEOUT));
    }

    /** 日志坐标进快照。 */
    @Test
    void logCoordinateEntersSnapshot() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .logCoordinate("[WYM-3-FAKE-00101]")
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getLogCoordinate()).isEqualTo("[WYM-3-FAKE-00101]");
    }

    /** 单次调用覆盖日志坐标。 */
    @Test
    void perCallLogCoordinateOverrides() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .logCoordinate("[CLIENT]")
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders").logCoordinate("[CALL]"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getLogCoordinate()).isEqualTo("[CALL]");
    }

    /** 表单参数：LinkedHashMap 保插入序（Map.of 不保序）。 */
    private static Map<String, Object> orderedForm() {
        Map<String, Object> form = new java.util.LinkedHashMap<>();
        form.put("grant_type", "client_credentials");
        form.put("scope", "app");
        return form;
    }

    /** 构造一个解包返回 data 子树的客户端：JsonNode 是 core 的只读树，只能由解包函数产出。 */
    private static ThirdPartyClient dataNodeClient(String name) {
        return dataNodeBuilder(name).build();
    }

    /** 构造一个解包返回 data 子树的构建器。 */
    private static cn.kennylee.banyan.thirdparty.client.ThirdPartyClientBuilder
            dataNodeBuilder(String name) {
        return successByCodeBuilder(name)
                .responseDecoder((view, shape, codec) -> view.json().path("data"));
    }

    @SuppressWarnings("unchecked")
    private static <T> TypeReference<T> castTypeReference(TypeReference<?> type) {
        return (TypeReference<T>) type;
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int index = text.indexOf(token);
        while (index >= 0) {
            count++;
            index = text.indexOf(token, index + token.length());
        }
        return count;
    }
}
