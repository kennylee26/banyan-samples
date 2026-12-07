package cn.kennylee.banyan.samples.remote.fixtures.error.undefined;

import cn.kennylee.banyan.remote.RemoteClient;
import cn.kennylee.banyan.remote.TriState;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 超时与连接池样例接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(name = "missing-pool", url = "${sample.remote.timeoutpool.url}", connectionPool = "missing-pool")
public interface MissingPoolApi {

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
