package cn.kennylee.banyan.samples.thirdparty.adapter.support;

import cn.kennylee.banyan.thirdparty.exchange.RawResponseView;
import cn.kennylee.banyan.thirdparty.exchange.Shape;
import cn.kennylee.banyan.thirdparty.failure.Failure;
import cn.kennylee.banyan.thirdparty.failure.FailureCategory;
import cn.kennylee.banyan.thirdparty.json.JsonNode;
import cn.kennylee.banyan.thirdparty.json.ThirdPartyJsonCodec;

/**
 * 统一解包：取响应里的 {@code data} 字段再还原为目标类型。
 *
 * <p>多个第三方共用同一种响应外壳时用它，避免每个配置类各写一份。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public final class ResponsePayload {

    /** 工具类不可实例化。 */
    private ResponsePayload() {
    }

    /**
     * 取出 data 字段并还原；文本、二进制、无返回体形态不经过业务解包。
     *
     * @param response 原始响应
     * @param shape    目标形态
     * @param codec    该客户端生效的编解码
     * @return 业务数据
     */
    public static Object decodeData(RawResponseView response, Shape shape, ThirdPartyJsonCodec codec) {
        if (shape.rawType() == null && shape.genericType() == null) {
            return null;
        }
        JsonNode data = response.json().path("data");
        String json = data.toJson();
        if ("null".equals(json)) {
            return null;
        }
        if (shape.genericType() != null) {
            return codec.fromJson(json, shape.genericType());
        }
        return codec.fromJson(json, shape.rawType());
    }

    /**
     * 按 {@code success} 布尔字段判定失败，供用该约定的平台共用。
     *
     * @param response 原始响应
     * @return 失败分类；成功或结构不符时返回 null
     */
    public static Failure classifyBySuccess(RawResponseView response) {
        JsonNode success = response.json().path("success");
        if (success.isMissing() || success.asBoolean()) {
            return null;
        }
        return Failure.of(FailureCategory.BUSINESS,
                response.json().path("code").asText(),
                response.json().path("msg").asText());
    }
}
