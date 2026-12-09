package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.samples.thirdparty.support.CollectingLogger;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.log.ExchangeLogOptions;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.junit.jupiter.api.Test;
import org.slf4j.event.Level;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 日志端到端：三层级别、脱敏、截断、调用标识串联、重试时每次尝试都有报文。
 *
 * @author kennylee
 * @since 0.1.0
 */
class LoggingTest extends AbstractEndToEndTest {

    /** 成功调用：摘要 INFO，请求头与报文 DEBUG。 */
    @Test
    void successLogsSummaryAtInfoAndDetailsAtDebug() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.has(Level.INFO, "摘要")).isTrue();
        assertThat(logger.has(Level.DEBUG, "请求头")).isTrue();
        assertThat(logger.has(Level.DEBUG, "请求体")).isTrue();
        assertThat(logger.has(Level.DEBUG, "响应头")).isTrue();
        assertThat(logger.has(Level.DEBUG, "响应体")).isTrue();
    }

    /** 报文层调到 INFO 时报文常开。 */
    @Test
    void bodyLevelInfoMakesBodyAlwaysOn() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger,
                ExchangeLogOptions.defaults().bodyLevel(Level.INFO));

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.has(Level.INFO, "请求体")).isTrue();
        assertThat(logger.has(Level.INFO, "响应体")).isTrue();
    }

    /** 请求头层与报文层级别各自独立。 */
    @Test
    void headerAndBodyLevelsAreIndependent() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults()
                .headerLevel(Level.TRACE).bodyLevel(Level.DEBUG));

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.has(Level.TRACE, "请求头")).isTrue();
        assertThat(logger.has(Level.DEBUG, "请求体")).isTrue();
        assertThat(logger.has(Level.TRACE, "请求体")).isFalse();
    }

    /** 整体关闭后无任何输出。 */
    @Test
    void disabledLoggingOutputsNothing() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger,
                ExchangeLogOptions.defaults().enabled(false));

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.entries()).isEmpty();
    }

    /** 业务失败摘要为 WARN。 */
    @Test
    void businessFailureIsWarn() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(RuntimeException.class);

        // then
        assertThat(logger.has(Level.WARN, "摘要")).isTrue();
        assertThat(logger.summary()).contains("1001");
        assertThat(logger.summary()).contains("余额不足");
    }

    /** 服务器失败摘要为 ERROR。 */
    @Test
    void serverFailureIsError() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(RuntimeException.class);

        // then
        assertThat(logger.has(Level.ERROR, "摘要")).isTrue();
        assertThat(logger.summary()).contains("500");
    }

    /** 传输失败摘要为 ERROR。 */
    @Test
    void transportFailureIsError() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .baseUrl("http://127.0.0.1:1")
                .logger(logger)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/never"), JsonNode.class))
                .isInstanceOf(RuntimeException.class);

        // then
        assertThat(logger.has(Level.ERROR, "摘要")).isTrue();
        assertThat(logger.summary()).contains("传输失败");
    }

    /** 降级生效摘要为 WARN。 */
    @Test
    void fallbackAppliedIsWarn() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .fallback(ctx -> "degraded")
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(logger.has(Level.WARN, "降级")).isTrue();
        assertThat(logger.summary()).contains("降级");
    }

    /** 降级自身失败摘要为 ERROR。 */
    @Test
    void fallbackFailureIsError() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .fallback(ctx -> {
                    throw new IllegalStateException("降级失败");
                })
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), String.class))
                .isInstanceOf(RuntimeException.class);

        // then
        assertThat(logger.has(Level.ERROR, "降级")).isTrue();
    }

    /** 二进制下载只打字节数，不打内容。 */
    @Test
    void binaryDownloadLogsByteCountOnly() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = clientBuilder("fake")
                .logger(logger)
                .logging(ExchangeLogOptions.defaults())
                .build();

        // when
        client.executeForBytes(HttpRequestSpec.get("/fake/binary"));

        // then
        assertThat(logger.summary()).contains("字节数=14");
        assertThat(logger.allText()).doesNotContain("binary-content");
    }

    /** 同一调用的所有日志行带同一个调用标识。 */
    @Test
    void allLinesShareExchangeId() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        Set<String> ids = logger.entries().stream()
                .map(CollectingLogger.Entry::message)
                .map(LoggingTest::extractExchangeId)
                .filter(id -> !id.isEmpty())
                .collect(java.util.stream.Collectors.toSet());

        assertThat(ids).hasSize(1);
    }

    /** 两次调用的调用标识不同。 */
    @Test
    void twoCallsHaveDifferentExchangeIds() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        Set<String> ids = logger.entries().stream()
                .map(CollectingLogger.Entry::message)
                .map(LoggingTest::extractExchangeId)
                .filter(id -> !id.isEmpty())
                .collect(java.util.stream.Collectors.toSet());

        assertThat(ids).hasSize(2);
    }

    /** 日志坐标优先级：单次覆盖 > 客户端配置 > 客户端名。 */
    @Test
    void logCoordinatePriority() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .logCoordinate("[CLIENT]")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);
        client.execute(HttpRequestSpec.get("/fake/orders").logCoordinate("[CALL]"), JsonNode.class);

        // then
        java.util.List<String> summaries = logger.entries().stream()
                .filter(e -> e.category().contains("摘要"))
                .map(CollectingLogger.Entry::message)
                .toList();

        assertThat(summaries.get(0)).contains("[CLIENT]");
        assertThat(summaries.get(1)).contains("[CALL]");
        assertThat(summaries.get(1)).doesNotContain("[CLIENT]");
    }

    /** 未配置日志坐标时用客户端名。 */
    @Test
    void logCoordinateFallsBackToClientName() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = loggedClient(logger, ExchangeLogOptions.defaults());

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.summary()).contains("fake");
    }

    /** 每次尝试都输出该次的请求头与报文。 */
    @Test
    void eachAttemptLogsItsOwnHeadersAndBody() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .retry(RetrySettings.defaults().maxAttempts(2)
                        .initialBackoff(Duration.ofMillis(10))
                        .retryOn(Set.of(FailureCategory.HTTP_STATUS)))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(RuntimeException.class);

        // then
        long responseBodyLines = logger.entries().stream()
                .filter(e -> e.category().contains("响应体"))
                .count();
        assertThat(responseBodyLines).isEqualTo(2);
    }

    /** 摘要层只在最后输出一行。 */
    @Test
    void summaryIsOutputOnce() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .retry(RetrySettings.defaults().maxAttempts(2)
                        .initialBackoff(Duration.ofMillis(10))
                        .retryOn(Set.of(FailureCategory.HTTP_STATUS)))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(RuntimeException.class);

        // then
        long summaryLines = logger.entries().stream()
                .filter(e -> e.category().contains("摘要"))
                .count();
        assertThat(summaryLines).isEqualTo(1);
    }

    /** 敏感请求头按名单脱敏。 */
    @Test
    void sensitiveHeadersAreMasked() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .tokenSupplier(() -> "secret-token", () -> {
                })
                .authApplier((request, token) -> request.header("Authorization", "Bearer " + token))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        String headerLog = logger.entries().stream()
                .filter(e -> e.category().contains("请求头"))
                .map(CollectingLogger.Entry::message)
                .findFirst()
                .orElse("");

        assertThat(headerLog).contains("Authorization=***");
        assertThat(headerLog).doesNotContain("secret-token");
    }

    /** 敏感查询参数脱敏。 */
    @Test
    void sensitiveQueryParamsAreMasked() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .requestSigner(request -> request.query("sign", "sig-secret-value"))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.allText()).doesNotContain("sig-secret-value");
        assertThat(logger.allText()).contains("sign=***");
    }

    /** 关闭脱敏后打印原值（排查问题时用）。 */
    @Test
    void maskingCanBeDisabled() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .logging(ExchangeLogOptions.defaults().withoutMasking())
                .requestSigner(request -> request.query("sign", "sig-secret-value"))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.allText()).contains("sig-secret-value");
    }

    /** 报文按上限截断并带截断标记。 */
    @Test
    void bodyIsTruncatedWithMarker() {
        // given
        CollectingLogger logger = new CollectingLogger();
        cn.kennylee.banyan.commons.log.LoggingOptions logging =
                new cn.kennylee.banyan.commons.log.LoggingOptions();
        logging.setMaxBodyLength(10);
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .logging(ExchangeLogOptions.of(logging))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        String bodyLog = logger.entries().stream()
                .filter(e -> e.category().contains("响应体"))
                .map(CollectingLogger.Entry::message)
                .findFirst()
                .orElse("");

        assertThat(bodyLog).contains("truncated");
    }

    /** 敏感报文字段脱敏。 */
    @Test
    void sensitiveBodyFieldsAreMasked() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.post("/fake/echo")
                .body(Map.of("cardNo", "6222000000000000")), JsonNode.class);

        // then
        assertThat(logger.allText()).doesNotContain("6222000000000000");
        assertThat(logger.allText()).contains("cardNo");
    }

    /** 快照保留原始值，排查时不需要关脱敏。 */
    @Test
    void snapshotKeepsRawValuesWhileLogIsMasked() {
        // given
        CollectingLogger logger = new CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .logger(logger)
                .requestSigner(request -> request.query("sign", "sig-secret-value"))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        var result = client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        // 日志脱敏
        assertThat(logger.allText()).doesNotContain("sig-secret-value");
        // 快照保留原值
        assertThat(result.getSnapshot().getUrl()).contains("sign=sig-secret-value");
    }

    /** 构造一个带收集式日志的客户端。 */
    private static ThirdPartyClient loggedClient(CollectingLogger logger, ExchangeLogOptions options) {
        return successByCodeBuilder("fake")
                .logger(logger)
                .logging(options)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();
    }

    /** 从日志内容里取出调用标识。 */
    private static String extractExchangeId(String message) {
        int index = message.indexOf("exchangeId=");
        if (index < 0) {
            return "";
        }
        int start = index + "exchangeId=".length();
        int end = start;
        while (end < message.length() && !Character.isWhitespace(message.charAt(end))
                && message.charAt(end) != ',' && message.charAt(end) != ']') {
            end++;
        }
        return message.substring(start, end);
    }
}
