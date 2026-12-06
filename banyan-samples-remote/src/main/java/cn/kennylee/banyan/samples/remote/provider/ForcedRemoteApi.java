package cn.kennylee.banyan.samples.remote.provider;

import cn.kennylee.banyan.remote.RemoteClient;
import cn.kennylee.banyan.remote.TriState;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 注解强制开启服务端的接口，用于验证三态开关优先于 yaml。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(name = "remote-sample", server = TriState.ENABLED)
public interface ForcedRemoteApi {

    /**
     * 无参方法。
     *
     * @return 文本
     */
    @GetMapping("/remote/forced")
    String forced();
}
