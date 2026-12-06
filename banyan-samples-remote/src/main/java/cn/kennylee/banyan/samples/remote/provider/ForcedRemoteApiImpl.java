package cn.kennylee.banyan.samples.remote.provider;

import org.springframework.stereotype.Service;

/**
 * 注解强制开启服务端的实现。
 *
 * @author kennylee
 * @since 0.1.0
 */
@Service
public class ForcedRemoteApiImpl implements ForcedRemoteApi {

    @Override
    public String forced() {
        return "forced";
    }
}
