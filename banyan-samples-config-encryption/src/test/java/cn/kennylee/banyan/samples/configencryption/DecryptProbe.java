package cn.kennylee.banyan.samples.configencryption;

import cn.kennylee.banyan.commons.crypto.AesGcmConfigCipher;

/**
 * 解密探针：把一段完整信封解成明文，输出到标准输出。
 *
 * <p>库的 {@code ConfigDecryptor} 是包级私有，样例用不了；这里用公开的
 * {@code ConfigCipher} 接口直接解负载，验证生成器产出的密文与运行时格式一致。</p>
 *
 * <p>密钥只从环境变量读。</p>
 *
 * @author kennylee
 * @since 0.1.0
 */
public final class DecryptProbe {

    /** 密钥环境变量名。 */
    private static final String PASSWORD_ENV = "BANYAN_ENCRYPT_PASSWORD";

    /** 默认前缀。 */
    private static final String PREFIX = "BE(";

    /** 后缀。 */
    private static final String SUFFIX = ")";

    private DecryptProbe() {
    }

    /**
     * 解密一段完整信封并打印明文。
     *
     * @param args 第一个参数是完整信封
     */
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("用法：DecryptProbe <完整信封>");
            System.exit(2);
        }
        String secret = System.getenv(PASSWORD_ENV);
        if (secret == null || secret.isBlank()) {
            System.err.println("密钥未提供：请设置环境变量 " + PASSWORD_ENV);
            System.exit(3);
        }
        String envelope = args[0].trim();
        if (!envelope.startsWith(PREFIX) || !envelope.endsWith(SUFFIX)) {
            System.err.println("不是完整信封：" + envelope);
            System.exit(4);
        }
        String body = envelope.substring(PREFIX.length(), envelope.length() - SUFFIX.length());
        int separator = body.indexOf(':');
        if (separator <= 0) {
            System.err.println("信封缺少算法标识：" + envelope);
            System.exit(5);
        }
        String algorithm = body.substring(0, separator);
        String payload = body.substring(separator + 1);
        if (!AesGcmConfigCipher.NAME.equals(algorithm)) {
            System.err.println("本探针只解 aes-gcm，收到：" + algorithm);
            System.exit(6);
        }
        System.out.println(new AesGcmConfigCipher().decrypt(payload, secret));
    }
}
