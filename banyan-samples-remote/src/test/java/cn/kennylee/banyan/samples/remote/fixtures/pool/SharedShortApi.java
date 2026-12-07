package cn.kennylee.banyan.samples.remote.fixtures.pool;

import cn.kennylee.banyan.remote.RemoteClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 共用连接池且各自超时不同的样例接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(name = "shared-short", url = "${sample.remote.timeoutpool.url}", connectionPool = "shared-pool", readTimeout = 100)
public interface SharedShortApi {

    /**
     * 调用慢接口。
     *
     * @return 响应内容
     */
    @GetMapping("/slow")
    String slow();

    /**
     * 取服务端看到的来源端口。
     *
     * @return 端口
     */
    @GetMapping("/port")
    String port();
}
