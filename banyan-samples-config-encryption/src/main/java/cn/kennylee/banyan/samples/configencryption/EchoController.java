package cn.kennylee.banyan.samples.configencryption;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 回显解密后的配置值，用于验证密文在绑定前已被解开。
 *
 * @author kennylee
 * @since 0.1.0
 */
@RestController
@RequestMapping("/sample")
public class EchoController {

    /** 本地配置文件里的密文，解密后应是明文。 */
    @Value("${sample.local.secret:}")
    private String localSecret;

    /** 本地配置文件里的明文，应原样返回。 */
    @Value("${sample.local.plain:}")
    private String localPlain;

    /** 通过 spring.config.import 导入的配置源里的密文。 */
    @Value("${sample.imported.secret:}")
    private String importedSecret;

    /** 真实 Nacos 远程配置里的密文；未启用 Nacos 时为空。 */
    @Value("${sample.nacos.secret:}")
    private String nacosSecret;

    /**
     * 回显四个配置值。
     *
     * @return 配置值摘要
     */
    @GetMapping("/values")
    public Map<String, String> values() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("localSecret", localSecret);
        result.put("localPlain", localPlain);
        result.put("importedSecret", importedSecret);
        result.put("nacosSecret", nacosSecret);
        return result;
    }
}
