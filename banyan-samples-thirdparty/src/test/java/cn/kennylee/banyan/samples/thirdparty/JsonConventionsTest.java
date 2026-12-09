package cn.kennylee.banyan.samples.thirdparty;

import cn.kennylee.banyan.samples.thirdparty.support.AbstractEndToEndTest;
import cn.kennylee.banyan.samples.thirdparty.support.OrderDto;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.exchange.HttpRequestSpec;
import cn.kennylee.banyan.thirdparty.json.JacksonJsonCodecs;
import cn.kennylee.banyan.thirdparty.json.JsonOptions;
import cn.kennylee.banyan.thirdparty.json.KeyOrdering;
import cn.kennylee.banyan.thirdparty.json.PropertyNaming;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JSON 约定端到端：命名策略、混搭命名、入参形态、键排序、日期格式。
 *
 * @author kennylee
 * @since 0.1.0
 */
class JsonConventionsTest extends AbstractEndToEndTest {

    /** 两个第三方命名风格不同，各自序列化互不影响。 */
    @Test
    void twoClientsKeepIndependentNaming() {
        // given
        ThirdPartyClient asIs = jsonClient("fake", JsonOptions.defaults());
        ThirdPartyClient underline = jsonClient("fake", 
                JsonOptions.defaults().naming(PropertyNaming.underline()));

        // when
        String first = asIs.execute(
                HttpRequestSpec.post("/fake/echo").body(new MixedDto()), String.class).getData();
        String second = underline.execute(
                HttpRequestSpec.post("/fake/echo").body(new MixedDto()), String.class).getData();

        // then
        // 回显的请求体里：asIs 保持驼峰，underline 转下划线
        assertThat(first).contains("userName");
        assertThat(second).contains("user_name");
    }

    /** 同一实体混用驼峰与下划线：显式指定的名字不被命名策略覆盖。 */
    @Test
    void mixedNamingInSameEntity() {
        // given
        ThirdPartyClient client = jsonClient("fake", 
                JsonOptions.defaults().naming(PropertyNaming.underline()));

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new MixedDto()), String.class).getData();

        // then
        // userId 显式指定，保持驼峰；其余未指定的转下划线
        assertThat(echoed).contains("userId");
        assertThat(echoed).contains("user_name");
        assertThat(echoed).doesNotContain("user_id");
    }

    /** 入参为 bean。 */
    @Test
    void beanBody() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults());

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new MixedDto()), String.class).getData();

        // then
        assertThat(echoed).contains("userName");
    }

    /** 入参为 Map：键原样输出，不被命名策略转换。 */
    @Test
    void mapKeysAreNotRenamed() {
        // given
        ThirdPartyClient client = jsonClient("fake", 
                JsonOptions.defaults().naming(PropertyNaming.underline()));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userName", "kenny");
        body.put("order_no", "X1");

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(body), String.class).getData();

        // then
        assertThat(echoed).contains("userName");
        assertThat(echoed).contains("order_no");
        assertThat(echoed).doesNotContain("user_name");
    }

    /** 入参为 List。 */
    @Test
    void listBody() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults());

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(List.of(new MixedDto(), new MixedDto())),
                String.class).getData();

        // then
        assertThat(echoed).contains("userName");
        // 列表序列化后回显体里有两个 userName
        assertThat(echoed.split("userName", -1).length - 1).isEqualTo(2);
    }

    /** null 值默认不输出。 */
    @Test
    void nullsExcludedByDefault() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults());

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new WithNull()), String.class).getData();

        // then
        assertThat(echoed).doesNotContain("remark");
    }

    /** 配置输出 null 值后输出。 */
    @Test
    void nullsIncludedWhenConfigured() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults().includeNulls(true));

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new WithNull()), String.class).getData();

        // then
        assertThat(echoed).contains("remark");
    }

    /** 键排序：签名覆盖序列化后的 JSON 时需要。 */
    @Test
    void naturalKeyOrdering() {
        // given
        ThirdPartyClient insertion = jsonClient("fake", JsonOptions.defaults());
        ThirdPartyClient natural = jsonClient("fake", 
                JsonOptions.defaults().keyOrdering(KeyOrdering.NATURAL));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("z", 1);
        body.put("a", 2);
        body.put("m", 3);

        // when
        String first = insertion.execute(
                HttpRequestSpec.post("/fake/echo").body(body), String.class).getData();
        String second = natural.execute(
                HttpRequestSpec.post("/fake/echo").body(body), String.class).getData();

        // then
        // 回显的请求体是转义后的 JSON 字符串；按带引号的键名定位，避免撞上其它字符
        assertThat(keyOrder(first)).containsExactly("z", "a", "m");
        assertThat(keyOrder(second)).containsExactly("a", "m", "z");
    }

    /** 日期时间格式按约定输出。 */
    @Test
    void dateTimePattern() {
        // given
        ThirdPartyClient client = jsonClient("fake", 
                JsonOptions.defaults().dateTimePattern("yyyy-MM-dd HH:mm:ss"));

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new WithDate()), String.class).getData();

        // then
        assertThat(echoed).contains("2024-01-02 03:04:05");
    }

    /** 默认日期时间按 ISO-8601。 */
    @Test
    void defaultDateTimeIsIso() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults());

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(new WithDate()), String.class).getData();

        // then
        assertThat(echoed).contains("2024-01-02T03:04:05");
    }

    /** 长整数按字符串输出。 */
    @Test
    void longAsString() {
        // given
        ThirdPartyClient client = jsonClient("fake", JsonOptions.defaults().longAsString(true));

        // when
        String echoed = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of("id", 9007199254740993L)),
                String.class).getData();

        // then
        // 数字被转成字符串输出（回显体里带转义）
        assertThat(echoed).contains("9007199254740993");
        assertThat(echoed).doesNotContain(":9007199254740993");
    }

    /** JSON 请求体的默认内容类型可按第三方覆盖。 */
    @Test
    void jsonContentTypeOverride() {
        // given
        ThirdPartyClient client = clientBuilder("fake")
                .jsonCodec(JacksonJsonCodecs.forOptions(JsonOptions.defaults()))
                .jsonContentType("application/json;charset=utf-8")
                .build();

        // when
        ExchangeResult<String> result = client.execute(
                HttpRequestSpec.post("/fake/echo").body(Map.of("k", "v")), String.class);

        // then
        assertThat(result.getSnapshot().getRequestHeaders().get("Content-Type"))
                .containsExactly("application/json;charset=utf-8");
    }

    /** 响应解包按约定反序列化。 */
    @Test
    void responseDecodingByConvention() {
        // given
        ThirdPartyClient client = successByCodeBuilder("fake")
                .jsonCodec(JacksonJsonCodecs.forOptions(
                        JsonOptions.defaults().naming(PropertyNaming.underline())))
                .responseDecoder((view, shape, codec) -> codec.fromJson(
                        view.json().path("data").toJson(), UnderlineDto.class))
                .build();

        // when
        // 端点返回的 data 是 {orderNo, amount}；下划线约定下 orderNo → order_no
        ExchangeResult<UnderlineDto> result = client.execute(
                HttpRequestSpec.get("/fake/orders").query("orderNo", "X1"), UnderlineDto.class);

        // then
        // 响应字段是驼峰 orderNo，下划线约定期望 order_no，因此读不到——这验证约定确实生效
        assertThat(result.getData().getOrderNo()).isNull();
    }

    /** 从回显文本里按出现顺序取出 z / a / m 三个键名。 */
    private static List<String> keyOrder(String echoed) {
        List<String> keys = new java.util.ArrayList<>();
        for (String key : List.of("z", "a", "m")) {
            int index = echoed.indexOf("\\\"" + key + "\\\"");
            keys.add(key + "@" + index);
        }
        keys.sort(java.util.Comparator.comparingInt(k -> Integer.parseInt(k.split("@")[1])));
        return keys.stream().map(k -> k.split("@")[0]).toList();
    }

    /** 测试用实体：混用显式名字与未指定名字。 */
    public static final class MixedDto {

        @JsonProperty("userId")
        private String userId = "u1";

        private String userName = "kenny";

        private String orderNo = "X1";

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getUserName() {
            return userName;
        }

        public void setUserName(String userName) {
            this.userName = userName;
        }

        public String getOrderNo() {
            return orderNo;
        }

        public void setOrderNo(String orderNo) {
            this.orderNo = orderNo;
        }
    }

    /** 测试用实体：带 null 字段。 */
    public static final class WithNull {

        private String orderNo = "X1";

        private String remark;

        public String getOrderNo() {
            return orderNo;
        }

        public void setOrderNo(String orderNo) {
            this.orderNo = orderNo;
        }

        public String getRemark() {
            return remark;
        }

        public void setRemark(String remark) {
            this.remark = remark;
        }
    }

    /** 测试用实体：带日期。 */
    public static final class WithDate {

        private LocalDateTime at = LocalDateTime.of(2024, 1, 2, 3, 4, 5);

        public LocalDateTime getAt() {
            return at;
        }

        public void setAt(LocalDateTime at) {
            this.at = at;
        }
    }

    /** 测试用实体：下划线约定。 */
    public static final class UnderlineDto {

        private String orderNo;

        public String getOrderNo() {
            return orderNo;
        }

        public void setOrderNo(String orderNo) {
            this.orderNo = orderNo;
        }
    }
}
