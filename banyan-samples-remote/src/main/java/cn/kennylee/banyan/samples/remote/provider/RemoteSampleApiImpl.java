package cn.kennylee.banyan.samples.remote.provider;

import cn.kennylee.banyan.samples.remote.api.EchoReq;
import cn.kennylee.banyan.samples.remote.api.EchoResp;
import cn.kennylee.banyan.samples.remote.api.RemoteSampleApi;
import org.springframework.stereotype.Service;

/**
 * 接口实现：不需要写 controller，也不需要重复标注参数注解。
 *
 * @author kennylee
 * @since 0.1.0
 */
@Service
public class RemoteSampleApiImpl implements RemoteSampleApi {

    @Override
    public EchoResp echo(EchoReq req) {
        return new EchoResp("impl:" + req.message());
    }

    @Override
    public String validated(EchoReq req) {
        return "ok:" + req.message();
    }
}
