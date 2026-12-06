package cn.kennylee.banyan.samples.remote.api;

import cn.kennylee.banyan.remote.RemoteClient;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 调用方与服务方共用的远程接口。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RemoteClient(name = "remote-sample", url = "${sample.remote.url:http://localhost:18769}")
public interface RemoteSampleApi {

    /**
     * 回显消息。
     *
     * @param req 请求
     * @return 处理后的消息
     */
    @PostMapping("/remote/echo")
    EchoResp echo(@RequestBody EchoReq req);

    /**
     * 带校验的回显。
     *
     * @param req 请求，message 不能为空
     * @return 处理后的消息
     */
    @PostMapping("/remote/validated")
    String validated(@Validated @RequestBody EchoReq req);
}
