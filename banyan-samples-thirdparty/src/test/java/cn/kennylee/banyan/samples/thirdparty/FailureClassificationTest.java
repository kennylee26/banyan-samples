package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 失败分类端到端：四类失败的异常类型，异常带报文但异常消息不含报文。
 *
 * @author kennylee
 * @since 0.1.0
 */
class FailureClassificationTest extends AbstractEndToEndTest {

    /** HTTP 500 → 服务器异常。 */
    @Test
    void http500IsServerException() {
        // given
        ThirdPartyClient client = successByCodeClient("fake");

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/server-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyServerException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.HTTP_STATUS);
                    assertThat(exception.getFailure().isServerSide()).isTrue();
                });
    }

    /** 业务码失败 → 业务异常。 */
    @Test
    void businessCodeFailureIsBusinessException() {
        // given
        ThirdPartyClient client = successByCodeClient("fake");

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyBusinessException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.BUSINESS);
                    assertThat(exception.getFailure().isServerSide()).isFalse();
                    assertThat(exception.getFailure().getVendorCode()).isEqualTo("1001");
                    assertThat(exception.getFailure().getVendorMessage()).isEqualTo("余额不足");
                });
    }

    /** 连接失败 → 传输类，状态码 0。 */
    @Test
    void connectionFailureIsTransport() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .baseUrl("http://127.0.0.1:1")
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/never"), JsonNode.class))
                .isInstanceOf(ThirdPartyServerException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.TRANSPORT);
                    assertThat(exception.getSnapshot().getStatus()).isZero();
                    assertThat(exception.getSnapshot().getResponseBody()).isNull();
                    assertThat(exception.getSnapshot().getRequestBody()).isNull();
                });
    }

    /** 响应无法解析 → 服务器类。 */
    @Test
    void unparseableResponseIsServerSide() {
        // given
        ThirdPartyClient client = clientBuilder("fake").build();

        // /fake/binary 返回二进制；按 JSON 解析会失败
        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/binary"), OrderHolder.class))
                .isInstanceOf(ThirdPartyServerException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.UNPARSEABLE);
                    assertThat(exception.getFailure().isServerSide()).isTrue();
                });
    }

    /** 组装或签名阶段失败 → 组装失败，服务器类。 */
    @Test
    void signerFailureIsAssembly() {
        // given
        ThirdPartyClient client = clientBuilder("fake")
                .requestSigner(request -> {
                    throw new IllegalStateException("签名密钥缺失");
                })
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/orders"), JsonNode.class))
                .isInstanceOf(ThirdPartyServerException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getFailure().getCategory())
                            .isEqualTo(FailureCategory.ASSEMBLY);
                    assertThat(exception.getFailure().isServerSide()).isTrue();
                    assertThat(exception.isRetryable()).isFalse();
                });
    }

    /** 异常携带完整快照。 */
    @Test
    void exceptionCarriesSnapshot() {
        // given
        ThirdPartyClient client = successByCodeClient("fake");

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.post("/fake/echo").body(java.util.Map.of("k", "v"))
                                .query("q", "1"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    assertThat(exception.getSnapshot()).isNotNull();
                    assertThat(exception.getSnapshot().getRequestBody()).contains("\"k\":\"v\"");
                    assertThat(exception.getSnapshot().getUrl()).contains("q=1");
                    assertThat(exception.getSnapshot().getStatus()).isEqualTo(200);
                    assertThat(exception.getSnapshot().getResponseBody()).isNotNull();
                    assertThat(exception.getSnapshot().getDurationMillis())
                            .isGreaterThanOrEqualTo(0L);
                });
    }

    /** 异常消息与 toString 不含报文与请求头。 */
    @Test
    void exceptionMessageExcludesPayloadAndHeaders() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .authApplier((request, token) -> request.header("Authorization", "Bearer secret-token"))
                .tokenSupplier(() -> "secret-token", () -> {
                })
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.post("/fake/echo").body(java.util.Map.of("cardNo", "6222000000000000"))
                                .skipAuth(), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    String message = exception.getMessage();
                    String text = exception.toString();

                    assertThat(message).doesNotContain("secret-token");
                    assertThat(message).doesNotContain("6222000000000000");
                    assertThat(text).doesNotContain("secret-token");
                    assertThat(text).doesNotContain("6222000000000000");
                    // 摘要信息仍在
                    assertThat(message).contains("fake");
                });
    }

    /** 快照的 toString 不含报文。 */
    @Test
    void snapshotToStringExcludesPayload() {
        // given
        ThirdPartyClient client = successByCodeClient("fake");

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    String text = exception.getSnapshot().toString();
                    assertThat(text).doesNotContain("余额不足");
                    assertThat(text).contains("fake");
                });
    }

    /** 原始头只通过快照取用，不进日志。 */
    @Test
    void rawHeadersOnlyInSnapshot() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .tokenSupplier(() -> "secret-token", () -> {
                })
                .authApplier((request, token) -> request.header("Authorization", "Bearer " + token))
                .build();

        // when
        assertThatThrownBy(() -> client.execute(
                        HttpRequestSpec.get("/fake/biz-fail"), JsonNode.class))
                .isInstanceOf(ThirdPartyException.class)
                .satisfies(e -> {
                    ThirdPartyException exception = (ThirdPartyException) e;
                    // 原始头在快照里
                    assertThat(exception.getSnapshot().getRawRequestHeaders())
                            .containsKey("Authorization");
                    // 脱敏副本已替换
                    assertThat(exception.getSnapshot().getRequestHeaders().get("Authorization"))
                            .containsExactly("***");
                });
    }

    /** 测试用的响应包装对象。 */
    public static final class OrderHolder {

        private String orderNo;

        public String getOrderNo() {
            return orderNo;
        }

        public void setOrderNo(String orderNo) {
            this.orderNo = orderNo;
        }
    }
}
