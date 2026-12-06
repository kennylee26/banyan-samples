# banyan-samples-remote

`banyan-remote-feign` 的可运行样例：一个模块里包含服务端与消费端两个应用，验证客户端自动注册、服务端 controller 自动生成、服务名的两种模式与三态开关。

## 一、这个样例验证什么

- **调用端自动注册**：标注 `@RemoteClient` 的接口自动成为 Feign 客户端，应用不需要 `@EnableFeignClients`。
- **服务端免写 controller**：同一个接口由实现 bean 提供逻辑，开启服务端后自动成为 HTTP 入口。
- **校验注解沿用**：校验规则写在接口参数上，实现类不重复标注；请求不合法时返回 400，客户端收到 `FeignException`。
- **服务名两种模式**：手动模式必须填写 `name`，缺失时启动失败；自动模式按包名截取，并支持按服务覆盖。
- **注解优先**：注解里的 `name` 优先于自动截取；`client` / `server` 三态开关优先于 yaml。

## 二、启动

服务端（默认端口 `18769`，可用 `SERVER_PORT` 覆盖）：

```bash
SERVER_PORT=18769 mvn -pl banyan-samples-remote spring-boot:run \
  -Dspring-boot.run.profiles=server
```

消费端（默认打包主类是服务端，启动消费端需要指定主类）：

```bash
mvn -pl banyan-samples-remote spring-boot:run \
  -Dspring-boot.run.main-class=cn.kennylee.banyan.samples.remote.consumer.ConsumerApplication \
  -Dspring-boot.run.profiles=consumer \
  -Dspring-boot.run.arguments=--server.port=18770
```

两个应用可以在同一台机器上同时启动：服务端提供 `/remote/echo` 与 `/remote/validated`，消费端通过 `sample.remote.url` 指向服务端。

## 三、关键配置项

`application.yml` 显式列出 `banyan-remote-feign` 的相关键（与 [`application.yml`](src/main/resources/application.yml) 一致）：

| 配置项 | 样例值 | 默认值 / 说明 |
|---|---|---|
| `banyan.remote.enabled` | `true` | 总开关，默认 `true` |
| `banyan.remote.auto-name` | `false` | `name` 必填模式，默认 `false` |
| `banyan.remote.service-name-depth` | `4` | 截取段数，默认 `4`，仅自动模式生效 |
| `banyan.remote.services` | `{}` | 按服务覆盖名称与地址，默认空 |
| `banyan.remote.client.enabled` | `true`（由 profile 调整） | 调用端开关，默认 `true` |
| `banyan.remote.client.base-packages` | `...samples.remote.api` | 调用端扫描包，默认取启动类所在包 |
| `banyan.remote.server.enabled` | `false`（由 profile 调整） | 服务端开关，默认 `false` |
| `banyan.remote.server.base-packages` | `...api`、`...provider` | 服务端扫描包，默认取启动类所在包 |

profile：

| profile | 用途 | 关键差异 |
|---|---|---|
| `server` | 服务端 | `client.enabled=false`、`server.enabled=true` |
| `consumer` | 消费端 | `client.enabled=true`、`server.enabled=false` |
| `server-off` | 验证注解优先 | `client.enabled=false`、`server.enabled=false` |

完整默认值与注释见 `banyan-remote-feign` 模块的 `banyan-remote-feign.yml`；跨仓，不在此处写链接。

## 四、测试用例索引

| 测试类 | 场景 |
|---|---|
| `ProviderControllerTest` | 自动生成的映射调用到实现 bean；接口上的校验注解生效（400 / 200） |
| `ProviderForcedServerTest` | yaml 关闭服务端时，注解 `server = ENABLED` 仍生成映射；未强制开启的接口返回 404 |
| `ConsumerEndToEndTest` | 真实启动服务端，客户端调用成功；校验通过；校验失败时客户端收到 400 |
| `ConsumerNameModesTest` | 手动模式缺 `name` 启动失败；自动模式按包名截取；按服务覆盖；注解优先；`client = ENABLED` 优先于 yaml |

## 五、测试

```bash
mvn -pl banyan-samples-remote test
```

先确保 banyan 库已安装到本地仓库：

```bash
(cd ../../banyan-starter && mvn clean install -DskipTests)
```

所有用例在模块内完成，不依赖外部服务；`ConsumerEndToEndTest` 会在随机端口内嵌启动服务端应用。
