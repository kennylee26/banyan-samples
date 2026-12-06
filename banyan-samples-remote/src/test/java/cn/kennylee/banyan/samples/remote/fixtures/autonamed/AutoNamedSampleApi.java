package cn.kennylee.banyan.samples.remote.fixtures.autonamed;

import cn.kennylee.banyan.remote.RemoteClient;
import cn.kennylee.banyan.samples.remote.api.EchoReq;
import cn.kennylee.banyan.samples.remote.api.EchoResp;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 自动命名模式下未填写名称的接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(url = "${sample.remote.url:http://localhost:18769}")
public interface AutoNamedSampleApi {

    /**
     * 回显消息。
     *
     * @param req 请求
     * @return 处理后的消息
     */
    @PostMapping("/remote/echo")
    EchoResp echo(@RequestBody EchoReq req);
}
