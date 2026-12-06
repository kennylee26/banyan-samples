package cn.kennylee.banyan.samples.remote.fixtures.forced;

import cn.kennylee.banyan.remote.RemoteClient;
import cn.kennylee.banyan.remote.TriState;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 注解强制开启调用端的接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(name = "remote-sample", url = "${sample.remote.url:http://localhost:18769}", client = TriState.ENABLED)
public interface ClientForcedSampleApi {

    /**
     * 无参方法。
     *
     * @return 文本
     */
    @GetMapping("/fixture/forced")
    String forced();
}
