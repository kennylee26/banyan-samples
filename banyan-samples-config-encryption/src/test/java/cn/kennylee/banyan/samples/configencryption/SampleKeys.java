package cn.kennylee.banyan.samples.configencryption;

/**
 * 样例用密钥：只用于演示，随仓库公开，不用于任何真实环境。
 *
 * <p>样例要能跑就必须带密钥，于是样例里的密文等于明文——这是刻意接受的：
 * 只放演示数据，绝不放任何真实环境的凭证。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
final class SampleKeys {

    /** 当前密钥。 */
    static final String CURRENT = "sample-only-key-not-for-production-9f3a7c";

    /** 轮换演示用的旧密钥。 */
    static final String OLD = "sample-old-key-rotation-demo-2b8e41";

    private SampleKeys() {
    }
}
