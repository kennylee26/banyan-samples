package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyTimeoutException;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import cn.kennylee.banyan.thirdparty.transport.ExchangeHttpClient;
import cn.kennylee.banyan.thirdparty.transport.RawRequest;
import cn.kennylee.banyan.thirdparty.transport.TransportException;
import cn.kennylee.banyan.thirdparty.transport.TransportFailure;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 自定义传输的真实用例：用 {@code HttpURLConnection} 手写的传输跑通全部端点。
 *
 * <p>证明扩展点可用：换成自己的 HTTP 客户端工具后，鉴权、签名、重试、降级、日志与计时
 * 仍由流程提供；且不引入任何第三方 HTTP 客户端库。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class CustomTransportTest extends AbstractEndToEndTest {

    /** 自定义传输跑通正常调用：业务数据与快照完整。 */
    @Test
    void customTransportSendsAndFillsResponse() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "X1"), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
        assertThat(result.getSnapshot().getStatus()).isEqualTo(200);
        assertThat(result.getSnapshot().getResponseBody()).contains("\"orderNo\":\"X1\"");
        assertThat(transport.callCount()).isEqualTo(1);
    }

    /** 自定义传输收到正确的待发请求：方法、地址、多值头、请求体、超时。 */
    @Test
    void customTransportReceivesCorrectRawRequest() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        client.execute(HttpRequestSpec.post("/fake/echo")
                .body(Map.of("orderNo", "X1"))
                .header("X-Tag", "a")
                .header("X-Tag", "b")
                .timeout(Duration.ofSeconds(5)), JsonNode.class);

        // then
        RawRequest request = transport.requests().get(0);
        assertThat(request.getMethod()).isEqualTo("POST");
        assertThat(request.getUri().toString()).isEqualTo(url("/fake/echo"));
        assertThat(request.getHeaders().get("X-Tag")).containsExactly("a", "b");
        assertThat(request.getHeaders().get("Content-Type"))
                .containsExactly("application/json;charset=UTF-8");
        assertThat(UrlConnectionTransport.utf8(request.getBody())).contains("\"orderNo\":\"X1\"");
        assertThat(request.getReadTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(request.isFollowRedirects()).isTrue();
    }

    /** 自定义传输下计时仍由流程给出。 */
    @Test
    void durationIsMeasuredByPipeline() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getDurationMillis()).isGreaterThanOrEqualTo(0L);
        assertThat(result.getSnapshot().getTotalDurationMillis()).isGreaterThanOrEqualTo(0L);
    }

    /** 自定义传输跑通业务码失败。 */
    @Test
    void customTransportHandlesBusinessFailure() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.BUSINESS);
                    assertThat(exception.getFailure().getVendorCode()).isEqualTo("1001");
                });
    }

    /** 自定义传输跑通 HTTP 500。 */
    @Test
    void customTransportHandlesServerFailure() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.HTTP_STATUS));
    }

    /** 自定义传输跑通二进制响应。 */
    @Test
    void customTransportHandlesBinary() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        // 二进制端点没有业务码，不配成功判定
        ThirdPartyClient client = clientBuilder("fake")
                .transport(transport)
                .build();

        // when
        ExchangeResult<byte[]> result = client.executeForBytes(HttpRequestSpec.get("/fake/binary"));

        // then
        assertThat(new String(result.getData(), java.nio.charset.StandardCharsets.UTF_8))
                .isEqualTo("binary-content");
        assertThat(result.getSnapshot().getResponseBodyBytes()).isEqualTo(14);
        assertThat(result.getSnapshot().getResponseBody()).isNull();
    }

    /** 自定义传输跑通表单请求体。 */
    @Test
    void customTransportHandlesFormBody() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo")
                        .form(Map.of("grant_type", "client_credentials")), JsonNode.class);

        // then
        assertThat(result.getData().path("body").asText())
                .isEqualTo("grant_type=client_credentials");
    }

    /** 自定义传输跑通文本请求体。 */
    @Test
    void customTransportHandlesTextBody() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = customTransportClient(transport);

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").bodyText("<xml/>", "application/xml"),
                JsonNode.class);

        // then
        assertThat(result.getData().path("body").asText()).isEqualTo("<xml/>");
    }

    /** 自定义传输下鉴权与签名仍由流程注入。 */
    @Test
    void authAndSigningStillProvidedByPipeline() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .tokenSupplier(() -> "token-abc", () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .requestSigner(request -> request.query("sign", "sig-value"))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of()), JsonNode.class);

        // then
        // 鉴权头与签名参数由流程注入，传输层不感知
        assertThat(result.getData().path("headers").path("token").asText()).isEqualTo("token-abc");
        RawRequest request = transport.requests().get(0);
        assertThat(request.getUri().toString()).contains("sign=sig-value");
    }

    /** 自定义传输下重试仍由流程控制。 */
    @Test
    void retryStillProvidedByPipeline() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .retry(RetrySettings.defaults().maxAttempts(2)
                        .initialBackoff(Duration.ofMillis(10))
                        .retryOn(java.util.Set.of(FailureCategory.HTTP_STATUS)))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class);

        // then
        assertThat(transport.callCount()).isEqualTo(2);
    }

    /** 自定义传输下降级仍由流程控制。 */
    @Test
    void fallbackStillProvidedByPipeline() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .fallback(ctx -> "degraded")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("degraded");
    }

    /** 自定义传输下日志仍由流程输出。 */
    @Test
    void loggingStillProvidedByPipeline() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        cn.kennylee.banyan.samples.thirdparty.support.CollectingLogger logger =
                new cn.kennylee.banyan.samples.thirdparty.support.CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .logger(logger)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.has(org.slf4j.event.Level.INFO, "摘要")).isTrue();
        assertThat(logger.has(org.slf4j.event.Level.DEBUG, "响应体")).isTrue();
    }

    /** 自定义传输的失败归类正确。 */
    @Test
    void transportFailureIsClassified() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .baseUrl("http://127.0.0.1:1")
                .transport(transport)
                .readTimeout(Duration.ofSeconds(2))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/never"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.TRANSPORT));
    }

    /** 自定义传输的读取超时归类为 TIMEOUT。 */
    @Test
    void readTimeoutIsClassified() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 800)
                                .timeout(Duration.ofMillis(150)), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).getFailure().getCategory())
                        .isEqualTo(FailureCategory.TIMEOUT));
    }

    /** 自定义传输用显式工厂标注超时：原始异常类型不在自动识别列表里也归为 TIMEOUT。 */
    @Test
    void customTransportCanDeclareTimeoutExplicitly() {
        // given
        ExchangeHttpClient transport = request -> {
            throw TransportException.timeout(new java.io.IOException("vendored client timeout"));
        };
        ThirdPartyClient client = successByCodeBuilder("fake")
                .transport(transport)
                .build();

        // when
        assertThatThrownBy(() -> client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class))
                .isInstanceOf(ThirdPartyTimeoutException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory()).isEqualTo(FailureCategory.TIMEOUT);
                });
    }

    /** 传输异常保留原始异常。 */
    @Test
    void transportExceptionKeepsCause() {
        // given
        UrlConnectionTransport transport = new UrlConnectionTransport();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .baseUrl("http://127.0.0.1:1")
                .transport(transport)
                .readTimeout(Duration.ofSeconds(2))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/never"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(e.getCause()).isNotNull());
    }

    /** 失败归类按异常类型判定。 */
    @Test
    void failureClassificationByExceptionType() {
        // when
        assertThat(UrlConnectionTransport.classify(new java.net.ConnectException("refused")))
                .isEqualTo(TransportFailure.CONNECT);
        assertThat(UrlConnectionTransport.classify(new java.net.SocketTimeoutException("read")))
                .isEqualTo(TransportFailure.TIMEOUT);
        assertThat(UrlConnectionTransport.classify(new java.io.IOException("other")))
                .isEqualTo(TransportFailure.OTHER);
    }

    /** 自定义传输不引入第三方 HTTP 客户端库。 */
    @Test
    void customTransportUsesNoThirdPartyHttpClient() {
        // when
        assertThat(UrlConnectionTransport.implementationNote())
                .contains("no third-party HTTP client");

        // then
        // 传输实现的 import 里只有 JDK 的 java.net / java.io
        List<String> imports = java.util.Arrays.stream(
                        UrlConnectionTransport.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getType)
                .map(Class::getName)
                .toList();
        assertThat(imports).noneMatch(name -> name.startsWith("cn.hutool")
                || name.startsWith("org.apache.http")
                || name.startsWith("okhttp"));
    }

    /** 构造一个用自定义传输的客户端。 */
    private static ThirdPartyClient customTransportClient(UrlConnectionTransport transport) {
        return successByCodeBuilder("fake")
                .transport(transport)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();
    }
}
