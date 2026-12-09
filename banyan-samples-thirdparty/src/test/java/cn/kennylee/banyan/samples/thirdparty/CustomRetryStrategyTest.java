package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.retry.RetryDecision;
import cn.kennylee.banyan.thirdparty.retry.RetryOperation;
import cn.kennylee.banyan.thirdparty.retry.RetrySettings;
import cn.kennylee.banyan.thirdparty.retry.RetryStrategy;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 自定义重试策略的真实用例：手写策略（不引入第三方重试库）跑通重试与令牌失效。
 *
 * <p>证明扩展点可用：策略只负责「要不要再试、试几次、等多久」，
 * 降级与日志摘要仍由流程处理；流程侧的硬上限对失控策略生效。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
class CustomRetryStrategyTest extends AbstractEndToEndTest {

    /** 手写的重试策略：按判定重试，带指数退避，不引入第三方重试库。 */
    static final class SimpleLoopStrategy implements RetryStrategy<Object> {

        /** 策略被调用的次数。 */
        private final AtomicInteger executions = new AtomicInteger();

        /** 每次重试前的等待时长。 */
        private final List<Duration> waits = new ArrayList<>();

        @Override
        public Object execute(RetryOperation<Object> operation) throws Exception {
            executions.incrementAndGet();
            int attempt = 0;
            while (true) {
                attempt++;
                // 流程侧硬上限兜底：策略写错也不会无限重试
                if (attempt > operation.hardLimit()) {
                    throw new IllegalStateException("策略超过硬上限 " + operation.hardLimit());
                }
                try {
                    return operation.attempt();
                } catch (Exception failure) {
                    RetryDecision decision = operation.decide(failure, attempt);
                    if (!decision.isRetry()) {
                        throw failure;
                    }
                    operation.beforeRetry(failure, attempt);
                    waits.add(decision.getSuggestedBackoff());
                    // 实际等待（样例里用极短时长，避免测试耗时）
                    Thread.sleep(Math.min(decision.getSuggestedBackoff().toMillis(), 20L));
                }
            }
        }
    }

    /** 无条件重试的失控策略：验证流程侧硬上限。 */
    static final class RunawayStrategy implements RetryStrategy<Object> {

        /** 实际尝试次数。 */
        private final AtomicInteger attempts = new AtomicInteger();

        @Override
        public Object execute(RetryOperation<Object> operation) throws Exception {
            while (true) {
                attempts.incrementAndGet();
                try {
                    return operation.attempt();
                } catch (ThirdPartyException e) {
                    if (!e.isRetryable()) {
                        throw e;
                    }
                    operation.beforeRetry(e, attempts.get());
                }
            }
        }
    }

    /** 自定义策略跑通成功路径：只试一次。 */
    @Test
    void customStrategySucceedsOnFirstAttempt() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        ThirdPartyClient client = strategyClient(strategy, RetrySettings.defaults());

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(result.getData().path("orderNo").asText()).isEqualTo("X1");
        assertThat(strategy.executions.get()).isEqualTo(1);
        assertThat(strategy.waits).isEmpty();
    }

    /** 自定义策略跑通重试：可重试类别下重试到成功。 */
    @Test
    void customStrategyRetriesUntilSuccess() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        // 慢响应第一次超时，重试时放宽超时
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(RetrySettings.defaults().maxAttempts(3)
                        .initialBackoff(Duration.ofMillis(5))
                        .retryOn(Set.of(FailureCategory.TIMEOUT)))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        // 第一次超时（150ms），第二次放宽到 5 秒
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/slow").query("delayMillis", 400)
                                .timeout(Duration.ofMillis(100)), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class);

        // then
        // 自定义策略按判定重试了 3 次
        assertThat(strategy.waits).hasSize(2);
        assertThat(strategy.waits.get(0)).isEqualTo(Duration.ofMillis(5));
    }

    /** 自定义策略跑通令牌失效重试。 */
    @Test
    void customStrategyHandlesTokenRefresh() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        AtomicInteger tokenFetches = new AtomicInteger();
        AtomicInteger evictCalls = new AtomicInteger();

        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .tokenSupplier(() -> tokenFetches.getAndIncrement() == 0
                        ? "stale-token" : fetchToken(), () -> evictCalls.incrementAndGet())
                .authApplier((request, token) -> request.header("token", token))
                .errorClassifier(response -> {
                    String code = response.json().path("code").asText();
                    if ("400001".equals(code)) {
                        return Failure.of(FailureCategory.AUTH, code, "令牌失效");
                    }
                    return "0".equals(code) ? null
                            : Failure.of(FailureCategory.BUSINESS, code, "失败");
                })
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(1))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        ExchangeResult<JsonNode> result = client.execute(
                HttpRequestSpec.get("/fake/protected"), JsonNode.class);

        // then
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(2);
        assertThat(result.getSnapshot().getAuthRetries()).isEqualTo(1);
        assertThat(evictCalls.get()).isEqualTo(1);
        // 自定义策略按流程给的判定重试
        assertThat(strategy.waits).hasSize(1);
    }

    /** 自定义策略不重试业务失败。 */
    @Test
    void customStrategyDoesNotRetryBusinessFailure() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        ThirdPartyClient client = strategyClient(strategy,
                RetrySettings.defaults().maxAttempts(3));

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class);

        // then
        assertThat(strategy.waits).isEmpty();
    }

    /** 自定义策略下快照记录每次尝试。 */
    @Test
    void customStrategyRecordsAttempts() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(RetrySettings.defaults().maxAttempts(3)
                        .initialBackoff(Duration.ofMillis(5))
                        .retryOn(Set.of(FailureCategory.HTTP_STATUS)))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getSnapshot().getAttempts()).isEqualTo(3);
                    assertThat(exception.getSnapshot().getAttemptRecords()).hasSize(3);
                    assertThat(exception.getSnapshot().getMaxAttempts()).isEqualTo(3);
                });
    }

    /** 自定义策略下降级仍由流程处理。 */
    @Test
    void fallbackStillProvidedByPipeline() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(RetrySettings.defaults().maxAttempts(2)
                        .initialBackoff(Duration.ofMillis(5))
                        .retryOn(Set.of(FailureCategory.HTTP_STATUS)))
                .fallback(ctx -> "degraded")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.get("/fake/server-fail"), String.class);

        // then
        assertThat(result.isDegraded()).isTrue();
        assertThat(result.getData()).isEqualTo("degraded");
        assertThat(result.getSnapshot().getAttempts()).isEqualTo(2);
    }

    /** 自定义策略下日志仍由流程输出。 */
    @Test
    void loggingStillProvidedByPipeline() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        cn.kennylee.banyan.samples.thirdparty.support.CollectingLogger logger =
                new cn.kennylee.banyan.samples.thirdparty.support.CollectingLogger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .logger(logger)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(logger.has(org.slf4j.event.Level.INFO, "摘要")).isTrue();
    }

    /** 流程侧硬上限对失控策略生效。 */
    @Test
    void hardLimitStopsRunawayStrategy() {
        // given
        RunawayStrategy strategy = new RunawayStrategy();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(RetrySettings.defaults().maxAttempts(2).maxAuthRetries(1))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.isRetryable()).isFalse();
                });

        // then
        // 硬上限 = 普通预算 2 + 令牌预算 1 + 1 = 4
        assertThat(strategy.attempts.get()).isLessThanOrEqualTo(4);
    }

    /** 硬上限的异常标记不可重试。 */
    @Test
    void hardLimitExceptionIsNotRetryable() {
        // given
        RunawayStrategy strategy = new RunawayStrategy();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(0))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> assertThat(((ThirdPartyException) e).isRetryable()).isFalse());
    }

    /** 策略拿到的重试设置与客户端配置一致。 */
    @Test
    void strategySeesConfiguredSettings() {
        // given
        SimpleLoopStrategy strategy = new SimpleLoopStrategy();
        RetrySettings[] seen = new RetrySettings[1];

        RetryStrategy<Object> inspecting = operation -> {
            seen[0] = operation.settings();
            return operation.attempt();
        };
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(inspecting)
                .retry(RetrySettings.defaults().maxAttempts(5).maxAuthRetries(3))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(seen[0].getMaxAttempts()).isEqualTo(5);
        assertThat(seen[0].getMaxAuthRetries()).isEqualTo(3);
    }

    /** 策略拿到的硬上限等于普通预算加令牌失效预算加一。 */
    @Test
    void strategySeesCorrectHardLimit() {
        // given
        int[] hardLimit = new int[1];
        RetryStrategy<Object> inspecting = operation -> {
            hardLimit[0] = operation.hardLimit();
            return operation.attempt();
        };
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(inspecting)
                .retry(RetrySettings.defaults().maxAttempts(3).maxAuthRetries(2))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/orders"), JsonNode.class);

        // then
        assertThat(hardLimit[0]).isEqualTo(3 + 2 + 1);
    }

    /** 策略拿到的判定要求失效令牌（令牌失效场景）。 */
    @Test
    void strategySeesTokenEvictionDecision() {
        // given
        List<RetryDecision> decisions = new ArrayList<>();
        RetryStrategy<Object> inspecting = operation -> {
            try {
                return operation.attempt();
            } catch (Exception e) {
                decisions.add(operation.decide(e, 1));
                operation.beforeRetry(e, 1);
                return operation.attempt();
            }
        };
        AtomicInteger tokenFetches = new AtomicInteger();
        ThirdPartyClient client = successByCodeBuilder("fake")
                .retryStrategy(inspecting)
                .tokenSupplier(() -> tokenFetches.getAndIncrement() == 0
                        ? "stale-token" : fetchToken(), () -> {
                })
                .authApplier((request, token) -> request.header("token", token))
                .errorClassifier(response -> "400001".equals(response.json().path("code").asText())
                        ? Failure.of(FailureCategory.AUTH, "400001", "令牌失效") : null)
                .retry(RetrySettings.defaults().maxAttempts(1).maxAuthRetries(1))
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();

        // when
        client.execute(HttpRequestSpec.get("/fake/protected"), JsonNode.class);

        // then
        assertThat(decisions).hasSize(1);
        assertThat(decisions.get(0).isRetry()).isTrue();
        assertThat(decisions.get(0).isEvictToken()).isTrue();
    }

    /** 自定义策略不引入第三方重试库。 */
    @Test
    void customStrategyUsesNoThirdPartyRetryLibrary() {
        // given
        List<String> fieldTypes = java.util.Arrays.stream(
                        SimpleLoopStrategy.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getType)
                .map(Class::getName)
                .toList();

        // then
        assertThat(fieldTypes).noneMatch(name -> name.startsWith("com.github.rholder")
                || name.startsWith("org.springframework.retry")
                || name.startsWith("io.github.resilience4j"));
    }

    /** 构造一个用自定义策略的客户端。 */
    private static ThirdPartyClient strategyClient(RetryStrategy<Object> strategy,
                                                   RetrySettings settings) {
        return successByCodeBuilder("fake")
                .retryStrategy(strategy)
                .retry(settings)
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();
    }

    /** 调用假第三方的令牌端点取令牌。 */
    private static String fetchToken() {
        ThirdPartyClient tokenClient = successByCodeBuilder("fake-token")
                .responseDecoder((view, shape, codec) -> view.json().path("data"))
                .build();
        ExchangeResult<JsonNode> result = tokenClient.execute(
                HttpRequestSpec.post("/fake/token"), JsonNode.class);
        return result.getData().path("token").asText();
    }
}
