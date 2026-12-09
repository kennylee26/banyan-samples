# banyan-samples-thirdparty

`banyan-thirdparty-spring` 的可运行样例：一个模块里包含假第三方服务端与客户端，验证第三方 HTTP 防腐层的完整链路。

## 一、这个样例验证什么

- **完整链路**：客户端用真实的默认传输打测试进程内启动的 HTTP 服务端，不是内存替身；覆盖真实 socket、header、报文与编码。
- **每个第三方一个 definition**：用构建器声明差异（鉴权、签名、成功判定、错误分类、响应解包、JSON 约定），不继承任何基类。
- **交换快照**：成功结果与失败异常都能拿到原始请求与响应报文、header、耗时、每次尝试记录；异常消息与文本输出不含报文。
- **失败两类**：服务器类（连接失败、读取超时、HTTP 状态码异常、响应无法解析、组装或签名失败）与业务类（业务失败、限流、鉴权失效、自定义），第三方原始码与消息原样保留。
- **重试与令牌失效**：普通预算与令牌失效预算各自独立计数；令牌失效后失效旧令牌、重试拿到新令牌成功。
- **降级三层**：接口级 > 客户端级 > 应用级，高优先级整体覆盖不叠加；默认只对服务器类失败降级。
- **日志三层**：摘要、请求头、报文各自可配级别；脱敏覆盖请求头、地址查询参数、JSON 报文字段（含转义形式），每项都有开关。
- **JSON 约定**：命名策略、日期时间格式、null 处理、未知字段处理、Long 精度、键排序六项按第三方生效；同一实体可混用驼峰与下划线。
- **扩展点可用**：用 `HttpURLConnection` 手写的自定义传输、用 lambda 手写的自定义重试策略都能跑通全部端点，**不引入任何第三方 HTTP 客户端库或重试库**。
- **适配器层可用**：[`OrderAdapter`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/OrderAdapter.java) 示范应用侧怎么持有客户端、拼业务请求、把两类失败翻译成自己的异常。

## 二、启动

假第三方服务端（默认端口 `18780`，可用 `SERVER_PORT` 覆盖）：

```bash
SERVER_PORT=18780 mvn -pl banyan-samples-thirdparty spring-boot:run
```

端点清单：

| 端点 | 用途 |
|---|---|
| `GET /fake/orders?orderNo=X1` | 正常调用：成功业务码与 `data` 字段 |
| `GET /fake/biz-fail` | 业务码失败：HTTP 200 但业务码表示失败 |
| `GET /fake/server-fail` | 服务器失败：HTTP 500 |
| `GET /fake/slow?delayMillis=500` | 慢响应：用于触发读取超时 |
| `POST /fake/token` | 发放令牌：每次发放新版本，旧版本失效 |
| `GET /fake/protected` | 需要令牌的受保护端点：令牌不匹配时返回令牌失效业务码 |
| `GET /fake/redirect` | 重定向到 `/fake/orders` |
| `GET /fake/binary` | 二进制响应 |
| `POST /fake/echo` | 回显请求：请求体与关键请求头原样返回 |
| `GET /fake/token-requests` | 令牌请求次数 |

测试用例不依赖这个端口：它们用 `SpringApplicationBuilder` 在随机端口拉起服务端，测完关闭。

## 三、关键配置项

`application.yml` 显式列出 `banyan-thirdparty-spring` 的全部键（与 [`application.yml`](src/main/resources/application.yml) 一致），**值全部是框架默认值**——不为了演示改默认值；需要不同值的用例在测试里用 `ApplicationContextRunner` 或构建器方法覆盖。

| 配置项 | 样例值 | 默认值 / 说明 |
|---|---|---|
| `banyan.thirdparty.enabled` | `true` | 总开关，默认 `true` |
| `banyan.thirdparty.connect-timeout` | `3s` | 默认连接超时，默认 `3s`；默认 JDK 传输按实例生效 |
| `banyan.thirdparty.read-timeout` | `20s` | 默认读取超时，默认 `20s`；按请求生效 |
| `banyan.thirdparty.retry.max-attempts` | `1` | 默认重试次数（含首次），默认 `1` 即不重试 |
| `banyan.thirdparty.retry.initial-backoff` | `1s` | 默认初始退避，默认 `1s` |
| `banyan.thirdparty.retry.backoff-multiplier` | `1.0` | 默认退避倍数，默认 `1.0` |
| `banyan.thirdparty.retry.max-backoff` | `30s` | 默认最大退避，默认 `30s` |
| `banyan.thirdparty.retry.max-auth-retries` | `1` | 默认令牌失效重试上限，默认 `1` |
| `banyan.thirdparty.fallback.enabled` | `false` | 应用级降级总开关，默认 `false` |
| `banyan.thirdparty.fallback.on` | 服务器类 5 项 | 应用级可降级的失败类别 |
| `banyan.thirdparty.logging.enabled` | `true` | 是否输出交换日志，默认 `true` |
| `banyan.thirdparty.logging.summary-level` | `INFO` | 摘要层级别，默认 `INFO` |
| `banyan.thirdparty.logging.header-level` | `DEBUG` | 请求头层级别，默认 `DEBUG` |
| `banyan.thirdparty.logging.body-level` | `DEBUG` | 报文层级别，默认 `DEBUG` |
| `banyan.thirdparty.logging.max-body-length` | `2048` | 日志报文打印上限，默认 `2048` |
| `banyan.thirdparty.logging.mask-sensitive` | `true` | 是否对请求头脱敏，默认 `true` |
| `banyan.thirdparty.logging.masked-headers` | 16 项 | 脱敏请求头名单 |
| `banyan.thirdparty.logging.ignored-headers` | `[]` | 不打印的请求头，默认空 |
| `banyan.thirdparty.snapshot.body-limit` | `64KB` | 快照报文上限，默认 `64KB` |

本前缀只承载跨第三方的默认值。每家的基础地址、密钥、令牌来源、签名、成功判定、错误分类、响应解包由使用方在代码中声明——**不在配置文件里声明第三方客户端**。

完整默认值与注释见 `banyan-thirdparty-spring` 模块的 `banyan-thirdparty-spring.yml`；跨仓，不在此处写链接。

## 四、测试用例索引

| 测试类 | 场景 |
|---|---|
| `EndToEndExchangeTest` | 正常调用与快照完整性；四种返回形态（对象 / 泛型 / 文本 / 二进制 / 无返回体）；JSON / 文本 / 表单三种请求体；鉴权头注入；`skipAuth` 不带令牌；签名进查询串与请求头；重试时签名参数不重复；绝对地址忽略基础地址；查询参数编码；跟随重定向；读取超时按请求生效；日志坐标 |
| `JsonConventionsTest` | 两家第三方命名风格不同互不影响；同一实体混用驼峰与下划线；入参为 bean / Map / List；Map 的键不被转换；null 处理；键排序；日期时间格式；长整数按字符串；内容类型覆盖；响应按约定反序列化 |
| `TokenRefreshRetryTest` | 令牌失效后失效旧令牌、重试拿到新令牌成功；令牌端点自身失败不递归；关闭令牌失效重试；令牌请求不注入令牌；令牌失效不消耗普通预算 |
| `FailureClassificationTest` | HTTP 500 → 服务器异常；业务码失败 → 业务异常；连接失败 → 传输类且状态码 0；响应无法解析；组装或签名失败；异常携带完整快照；异常消息与 `toString()` 不含报文与 header；快照 `toString()` 不含报文；原始头只在快照里 |
| `TimeoutTest` | 读取超时按请求生效；客户端级读取超时；单次覆盖优先；连接超时按实例生效；默认传输忽略请求上的连接超时；连接失败归类为 TRANSPORT；超时可重试 |
| `FallbackTest` | 接口级覆盖客户端级且不叠加；客户端级覆盖应用级；只配应用级；应用级开关默认关闭；显式禁用不回落到客户端级；业务失败默认不降级；显式允许后生效；降级值类型不符抛异常；降级自身失败不吞原始失败；降级返回 null 继续抛原始失败；降级只在重试用尽后执行；成功路径不受影响 |
| `LoggingTest` | 三层级别各自可配；整体关闭无输出；业务失败 WARN；服务器失败 ERROR；传输失败 ERROR；降级生效 WARN；降级失败 ERROR；二进制只打字节数；同一调用的日志共用调用标识；两次调用标识不同；日志坐标优先级；每次尝试都有请求头与报文；摘要只输出一行；敏感头 / 查询参数 / 报文字段脱敏；关闭脱敏后打印原值；报文截断；快照保留原始值 |
| `CustomTransportTest` | 自定义传输（`HttpURLConnection` 手写）跑通全部端点；收到正确的待发请求；计时仍由流程给出；业务失败 / HTTP 500 / 二进制 / 表单 / 文本；鉴权与签名仍由流程注入；重试、降级、日志仍由流程提供；失败归类正确；不引入第三方 HTTP 客户端库 |
| `CustomRetryStrategyTest` | 自定义重试策略（lambda 手写）跑通成功、重试、令牌失效；不重试业务失败；快照记录每次尝试；降级与日志仍由流程提供；流程侧硬上限对失控策略生效；策略拿到的重试设置与硬上限正确；判定要求失效令牌；不引入第三方重试库 |
| `AutoConfigurationTest` | 正常加载五个默认 bean；总开关关闭时不注册任何 bean；自定义传输 / 重试策略 / JSON 编解码 / 日志输出 bean 覆盖默认；缺 Jackson 时跳过装配且应用正常启动；配置非法时启动失败；客户端未设超时取配置默认值；客户端设置覆盖默认值；工厂构造的客户端用默认编解码 |
| `OrderAdapterTest` | 适配器返回业务视图；成功时也能取快照；业务失败翻译成 `OrderBizException`（第三方码保留）；服务器失败与连接失败翻译成 `OrderResultUnknownException` |

## 五、测试

```bash
mvn -pl banyan-samples-thirdparty test
```

先确保 banyan 库已安装到本地仓库：

```bash
(cd ../banyan-starter && mvn clean install -DskipTests)
```

所有用例在模块内完成，不依赖外部服务；端到端用例会在随机端口内嵌启动假第三方服务端。

单独跑某个测试类：

```bash
mvn -pl banyan-samples-thirdparty -Dtest=CustomTransportTest test
```

## 六、适配器层怎么写

库提供的是「每个第三方一个客户端」；应用侧通常再包一层适配器，把第三方契约挡在业务代码之外。样例的 [`OrderAdapter`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/OrderAdapter.java) 就是这一层。

适配器只做三件事：

1. **拼请求**：每个业务方法把路径、查询参数、请求体组装成 `HttpRequestSpec`；
2. **翻译失败**：业务失败 → 自己的 `OrderBizException`；结果未知（超时 / 5xx / 解析失败）→ 自己的 `OrderResultUnknownException`，提示调用方先查单；
3. **收敛结果**：把响应还原成应用自己的业务对象 `OrderView`。

鉴权、签名、成功判定、错误分类、响应解包、重试、令牌失效刷新、降级、日志与快照，全部在客户端 definition 里声明一次，适配器不重复。

客户端通常由 `ThirdPartyClientFactory` 构造：

```java
ThirdPartyClient client = factory.builder("order-platform")
        .baseUrl("https://api.example.com")
        .successWhen(response -> "0".equals(response.json().path("code").asText()))
        .responseDecoder((view, shape, codec) ->
                codec.fromJson(view.json().path("data").toJson(), OrderView.class))
        .build();

OrderAdapter adapter = new OrderAdapter(client, "/orders");
```

业务代码只依赖 `OrderAdapter`；需要原始报文时用 `queryOrderWithSnapshot`，异常里也能通过 `getSnapshot()` 取到。
