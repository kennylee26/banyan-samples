package cn.kennylee.banyan.samples.thirdparty.adapter.support;

import cn.kennylee.banyan.samples.thirdparty.adapter.support.AdapterCallException;
import cn.kennylee.banyan.thirdparty.exchange.ExchangeResult;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyBusinessException;
import cn.kennylee.banyan.thirdparty.failure.ThirdPartyServerException;

import java.util.function.Supplier;

/**
 * 适配器公共调用：把库的两类失败翻译成通用适配器异常。
 *
 * <p>需要专用异常的平台（例如订单平台）在自己的适配器里翻译，不使用本类。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public final class AdapterCall {

    /** 工具类不可实例化。 */
    private AdapterCall() {
    }

    /**
     * 执行调用并翻译失败。
     *
     * @param call 实际调用
     * @param <T>  业务数据类型
     * @return 结果对象
     * @throws AdapterCallException 业务失败或结果未知
     */
    public static <T> ExchangeResult<T> translate(Supplier<ExchangeResult<T>> call) {
        try {
            return call.get();
        } catch (ThirdPartyBusinessException e) {
            throw AdapterCallException.business(e);
        } catch (ThirdPartyServerException e) {
            throw AdapterCallException.unknownResult(e);
        }
    }
}
