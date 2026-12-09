package cn.kennylee.banyan.samples.thirdparty.support;

import cn.kennylee.banyan.samples.thirdparty.fake.FakeThirdPartyApplication;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClient;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClientBuilder;
import cn.kennylee.banyan.thirdparty.client.ThirdPartyClients;
import cn.kennylee.banyan.thirdparty.json.JacksonJsonCodecs;
import cn.kennylee.banyan.thirdparty.json.JsonOptions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 端到端测试基类：真实启动假第三方服务端，客户端用真实默认传输发请求。
 *
 * <p>服务端随机端口，测试结束关闭。所有用例都不依赖外部服务。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public abstract class AbstractEndToEndTest {

    /** 假第三方服务端上下文。 */
    private static ConfigurableApplicationContext server;

    /** 服务端端口。 */
    private static int port;

    /**
     * 启动假第三方服务端。
     */
    @BeforeAll
    static void startFakeServer() {
        server = new SpringApplicationBuilder(FakeThirdPartyApplication.class)
                .run("--server.port=0", "--spring.main.banner-mode=off");
        port = Integer.parseInt(server.getEnvironment().getProperty("local.server.port"));
    }

    /** 关闭假第三方服务端。 */
    @AfterAll
    static void stopFakeServer() {
        if (server != null) {
            server.close();
        }
    }

    /**
     * 获取服务端的基础地址。
     *
     * @return 基础地址
     */
    protected static String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    /**
     * 拼出完整地址。
     *
     * @param path 路径
     * @return 完整地址
     */
    protected static String url(String path) {
        return baseUrl() + path;
    }

    /**
     * 开始声明一个客户端：基础地址指向假第三方，带默认 JSON 编解码。
     *
     * @param name 客户端名称
     * @return 构建器
     */
    protected static ThirdPartyClientBuilder clientBuilder(String name) {
        return ThirdPartyClients.builder(name)
                .baseUrl(baseUrl())
                .jsonCodec(JacksonJsonCodecs.forOptions(JsonOptions.defaults()));
    }

    /**
     * 声明一个按业务码判成功的客户端：code 为 0 才成功。
     *
     * @param name 客户端名称
     * @return 构建器
     */
    protected static ThirdPartyClientBuilder successByCodeBuilder(String name) {
        return clientBuilder(name)
                .successWhen(response -> "0".equals(response.json().path("code").asText()));
    }

    /**
     * 构造一个按业务码判成功的客户端。
     *
     * @param name 客户端名称
     * @return 客户端
     */
    protected static ThirdPartyClient successByCodeClient(String name) {
        return successByCodeBuilder(name).build();
    }

    /**
     * 构造一个带指定 JSON 约定的客户端。
     *
     * @param name    客户端名称
     * @param options JSON 约定
     * @return 客户端
     */
    protected static ThirdPartyClient jsonClient(String name, JsonOptions options) {
        return clientBuilder(name)
                .jsonCodec(JacksonJsonCodecs.forOptions(options))
                .build();
    }
}
