package cn.kennylee.banyan.samples.remote.fixtures.configured;

import cn.kennylee.banyan.remote.RemoteClient;
import cn.kennylee.banyan.samples.remote.api.EchoReq;
import cn.kennylee.banyan.samples.remote.api.EchoResp;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 自动命名模式下按服务配置名称与地址的接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient
public interface ConfiguredSampleApi {

    /**
     * 回显消息。
     *
     * @param req 请求
     * @return 处理后的消息
     */
    @PostMapping("/remote/echo")
    EchoResp echo(@RequestBody EchoReq req);
}
