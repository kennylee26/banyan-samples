# banyan-samples-config-encryption

`banyan-spring-config-encryption` 的使用示例：配置文件里的密文值在 Environment 装配阶段解密后交给应用。

## 验证什么

- **本地配置文件**：密文被解密、明文逐字符原样返回、密文与明文可共存。
- **`spring.config.import` 导入的配置源**：导入的配置源里的密文同样被解密（与远程配置中心同一条导入路径）。
- **真实 Nacos 远程配置**：往 Nacos 写密文，应用用 `spring.config.import=nacos:xxx.yaml` 拉取后解密。
- **失败即失败**：出现密文而取不到密钥、密钥错误、密文被篡改、算法标识未知，一律启动失败，不降级为密文原值。
- **不停机换密钥**：旧密钥列表能解旧密文，移除后旧密文失败；列表里只存环境变量名。
- **严格模式**：默认关闭；开启后必须能取到密钥，敏感键明文只打 WARN。
- **总开关与可配置的名字**：`enabled=false` 时密文原样交给应用；前缀与密钥环境变量名可改。
- **密文生成器**：明文从标准输入读、密钥从环境变量读，命令行不传两者。

## 启动

```bash
BANYAN_ENCRYPT_PASSWORD='<密钥>' mvn spring-boot:run
```

`server.port` 默认 `0`（随机），启动日志会打印实际端口；需要固定时用 `SERVER_PORT`。

访问 `/sample/values` 回显解密后的四个配置值。

### 生成密文

密钥只从环境变量或系统属性读，明文只从标准输入读——命令行参数会进 shell 历史、进程列表与 CI 日志。

```bash
# 生成一个随机密钥
java -cp <banyan-commons.jar>:<banyan-spring-config-encryption.jar> \
  cn.kennylee.banyan.spring.configencryption.CipherTool genkey

# 加密一段明文：输入明文后回车，标准输出得到密文
BANYAN_ENCRYPT_PASSWORD='<密钥>' java -cp <banyan-commons.jar>:<banyan-spring-config-encryption.jar> \
  cn.kennylee.banyan.spring.configencryption.CipherTool
```

## 关键配置项

`application.yml` 显式列出 `banyan-spring-config-encryption` 的相关键（与 [`application.yml`](src/main/resources/application.yml) 一致）：

| 配置项 | 样例值 | 默认值 / 说明 |
|---|---|---|
| `banyan.spring.config-encryption.enabled` | `true` | 总开关，默认 `true`；关闭时不包装任何配置源 |
| `banyan.spring.config-encryption.prefix` | `BE` | 密文前缀，默认 `BE`；只写标识本身、不带括号，括号由实现补全 |
| `banyan.spring.config-encryption.password-property` | `banyan.encrypt.password` | 当前密钥的系统属性名，优先级最高 |
| `banyan.spring.config-encryption.password-env` | `BANYAN_ENCRYPT_PASSWORD` | 当前密钥的环境变量名，优先级次之 |
| `banyan.spring.config-encryption.password-file` | （未启用） | 当前密钥的密钥文件路径，优先级最低 |
| `banyan.spring.config-encryption.previous-password-envs` | `[]` | 旧密钥的环境变量名列表，默认空 |
| `banyan.spring.config-encryption.strict` | `false` | 严格模式，默认关闭 |
| `banyan.spring.config-encryption.sensitive-keys` | 8 个内置规则 | 严格模式的敏感键规则，整体替换内置规则 |

完整默认值与注释见 `banyan-spring-config-encryption` 模块的同名 yml。

**密钥来源优先级**：系统属性 → 环境变量 → 密钥文件，取到即用、不合并。密钥绝不从 Environment 读，本模块自身的配置键必须明文书写。

**Nacos 相关键**（仅 `NacosRemoteConfigTest` 用到）：`spring.cloud.nacos.config.server-addr`、`spring.config.import=nacos:<dataId>`。

## 测试用例索引

| 测试类 | 场景 | 需要 Docker |
|---|---|---|
| `LocalAndImportedSourceTest` | 本地配置文件密文解密、明文透传、导入配置源密文解密 | 否 |
| `FailureScenariosTest` | 缺密钥、密钥错误、密文被篡改、算法标识未知一律启动失败；失败信息不泄漏密钥与明文 | 否 |
| `KeyRotationTest` | 旧密钥解旧密文、新密钥解新密文、移除旧密钥后旧密文失败、列表只存名字、缺旧密钥被忽略 | 否 |
| `StrictModeTest` | 开启后缺密钥失败、敏感键明文告警、已加密不告警、非敏感键不告警、默认关闭、告警不打印明文值 | 否 |
| `EnabledSwitchTest` | 关闭后密文原样交给应用、关闭时不需要密钥、默认开启、自定义前缀 | 否 |
| `ReactiveStartupTest` | 模拟 gateway：MVC 与 WebFlux 共存时 `spring.main.web-application-type=reactive` 生效启动响应式容器；该属性写成密文也先解密再绑定；密文配置照常解密 | 否 |
| `CipherToolTest` | 真实子进程：标准输入读明文、拒绝命令行密钥与明文、`genkey` 输出随机密钥、缺密钥失败、输出不含密钥 | 否 |
| `NacosRemoteConfigTest` | 真实 Nacos：远程密文解密、远程明文透传、解不开的密文导致启动失败 | **是** |

### Nacos 测试默认不执行

`NacosRemoteConfigTest` 需要 Docker 与官方 `nacos/nacos-server:v2.4.3` 镜像（首次运行会拉取约 210MB），**默认跳过**。显式开启：

```bash
mvn -pl banyan-samples-config-encryption test -Dtest=NacosRemoteConfigTest \
    -Dbanyan.samples.nacos.enabled=true
```

两道门：系统属性 opt-in（默认关闭，CI 与没有 Docker 的环境不会跑）与 `@Testcontainers(disabledWithoutDocker = true)`（显式开启但没有 Docker 时自动跳过）。

该组测试断言**解密后的明文**，不是启动成功——Nacos 服务端不可达时客户端不抛异常、配置静默为空，只看启动成功会假绿。

## 测试

```bash
mvn -pl banyan-samples-config-encryption test
```

先确保 banyan 库已安装到本地仓库：

```bash
(cd ../../banyan-starter && mvn clean install -DskipTests)
```

测试用密钥随仓库公开（`SampleKeys` 与 surefire 的 `environmentVariables`），因此样例里的密文等于明文——**只放演示数据，绝不放任何真实环境的凭证**。
