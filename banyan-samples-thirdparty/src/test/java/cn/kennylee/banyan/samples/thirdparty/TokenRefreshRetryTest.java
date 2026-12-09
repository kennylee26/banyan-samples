package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 令牌失效刷新重试端到端：失效令牌后重试拿到新令牌成功、令牌端点自身失败不递归、关闭令牌失效重试。
 *
 * @author kennylee
 * @since 0.1.0
 */
class TokenRefreshRetryTest extends AbstractEndToEndTest {

    /** 令牌失效后失效旧令牌、重试拿到新令牌成功。 */
    @Test
    void tokenRefreshRetrySucceeds() {
        // given
        AtomicInteger evictCalls = new AtomicInteger();
        AtomicInteger tokenFetches = new AtomicInteger();
        List<String> tokensSent = new ArrayList<>();

        // 第一次用固定的过期令牌；失效函数被调用后才去取新令牌
        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> tokenFetches.getAndIncrement() == 0
                        ? "stale-token"
                        : fetchToken(), () -> evictCalls.incrementAndGet())
                .authApplier((request, token) -> {
                    tokensSent.add(token);
                    request.header("token", token);
                })
                .errorClassifier(response -> {
                    String code = response.json().path("code").asText();
                    if ("400001".equals(code)) {
                        return Failure.of(FailureCategory.AUTH, code, "令牌失效");
                    }
                    return "0".equals(code) ? null
                            : Failure.of(FailureCategory.BUSINESS, code, "失败");
                })
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(1))
                .build();

        // when
        // 第一次用旧令牌（服务端已发放新版本），触发失效 → 失效令牌 → 重试拿新令牌
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/protected"), JsonNode.class);

        // then
        assertThat(result.isDegraded()).isFalse();
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(2);
        assertThat(result.getSnapshot().getAuthRetries()).isEqualTo(1);
        assertThat(evictCalls.get()).isEqualTo(1);
        assertThat(tokensSent).containsExactly("stale-token", tokensSent.get(1));
        assertThat(tokensSent.get(1)).startsWith("token-");
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("PROTECTED");
        // 第一次尝试的记录反映令牌失效
        assertThat(result.getSnapshot().getAttemptRecords().get(0).getCategory())
                .isEqualTo(FailureCategory.AUTH);
        assertThat(result.getSnapshot().getAttemptRecords().get(1).isSuccess()).isTrue();
    }

    /** 令牌端点自身失败时不递归、不重试。 */
    @Test
    void tokenEndpointFailureDoesNotRecurse() {
        // given
        AtomicInteger tokenCalls = new AtomicInteger();
        AtomicInteger evictCalls = new AtomicInteger();

        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> {
                    tokenCalls.incrementAndGet();
                    throw new IllegalStateException("令牌服务不可用");
                }, () -> evictCalls.incrementAndGet())
                .authApplier((request, token) -> request.header("token", token))
                .retry(RetrySettings.defaults().maxAttempts(3).maxAuthRetries(2))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/protected"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory()).isEqualTo(FailureCategory.AUTH);
                    assertThat(exception.isRetryable()).isFalse();
                });

        // then
        // 令牌来源只被调用一次，不重试；失效函数未被调用
        assertThat(tokenCalls.get()).isEqualTo(1);
        assertThat(evictCalls.get()).isZero();
    }

    /** 关闭令牌失效重试时不重试。 */
    @Test
    void zeroAuthBudgetStopsRetry() {
        // given
        AtomicInteger evictCalls = new AtomicInteger();

        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "stale-token", () -> evictCalls.incrementAndGet())
                .authApplier((request, token) -> request.header("token", token))
                .errorClassifier(response -> {
                    String code = response.json().path("code").asText();
                    if ("400001".equals(code)) {
                        return Failure.of(FailureCategory.AUTH, code, "令牌失效");
                    }
                    return null;
                })
                .retry(RetrySettings.defaults().maxAttempts(2).maxAuthRetries(0))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/protected"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class);

        // then
        assertThat(evictCalls.get()).isZero();
    }

    /** 令牌请求本身不注入令牌（skipAuth）。 */
    @Test
    void tokenRequestDoesNotInjectToken() {
        // given
        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "token-abc", () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(java.util.Map.of()).skipAuth(),
                JsonNode.class);

        // then
        assertThat(result.getData().path("headers").path("token").isMissing()).isTrue();
    }

    /** 接口级关闭普通重试，令牌失效重试仍按客户端设置生效。 */
    @Test
    void interfaceDisablesNormalRetryButKeepsAuthRetry() {
        // given
        AtomicInteger tokenFetches = new AtomicInteger();
        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> tokenFetches.getAndIncrement() == 0
                        ? "stale-token"
                        : fetchToken(), () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .errorClassifier(response -> {
                    String code = response.json().path("code").asText();
                    if ("400001".equals(code)) {
                        return Failure.of(FailureCategory.AUTH, code, "令牌失效");
                    }
                    return "0".equals(code) ? null
                            : Failure.of(FailureCategory.BUSINESS, code, "失败");
                })
                // 客户端级允许普通重试 3 次、令牌失效重试 1 次
                .retry(RetrySettings.defaults().maxAttempts(3).maxAuthRetries(1))
                .build();

        // when
        // 该接口把普通预算压到 1：普通失败不再重试，令牌失效重试仍可执行
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/protected").maxAttempts(1), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(2);
        assertThat(result.getSnapshot().getAuthRetries()).isEqualTo(1);
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("PROTECTED");
    }

    /** 令牌失效预算与普通预算各自独立：令牌失效不消耗普通预算。 */
    @Test
    void authRetryDoesNotConsumeNormalBudget() {
        // given
        AtomicInteger round = new AtomicInteger();

        ThirdPartyClient client = dataNodeBuilder("fake")
                .tokenSupplier(() -> "token-" + round.incrementAndGet(), () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                // 全部判为令牌失效，验证令牌失效预算独立
                .errorClassifier(response -> Failure.of(FailureCategory.AUTH, "400001", "令牌失效"))
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(2))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/orders"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class);

        // then
        // 令牌失效预算 2 → 共 3 次尝试（普通预算 1 未被消耗）
        assertThat(round.get()).isEqualTo(3);
    }

    /** 调用假第三方的令牌端点取令牌。 */
    private static String fetchToken() {
        ThirdPartyClient tokenClient = dataNodeBuilder("fake-token").build();
        ExchangeResult<JsonNode> result = tokenClient.execute(
                HttpRequestSpec.post("/fake/token"), JsonNode.class);
        return result.getData().path("token").asText();
    }

    /** 构造一个解包返回 data 子树的构建器。 */
    private static cn.kennylee.banyan.thirdparty.client.ThirdPartyClientBuilder
            dataNodeBuilder(String name) {
        return successByCodeBuilder(name)
                .responseDecoder((view, shape, codec) -> view.json().path("data"));
    }
}
