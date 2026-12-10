# banyan-samples-thirdparty

`banyan-thirdparty-spring` 的可运行样例：一个模块里包含假第三方服务端与客户端，验证第三方 HTTP 防腐层的完整链路。

## 一、这个样例验证什么

- **完整链路**：客户端用真实的默认传输打测试进程内启动的 HTTP 服务端，不是内存替身；覆盖真实 socket、header、报文与编码。
- **每个第三方一个 definition**：用构建器声明差异（鉴权、签名、成功判定、错误分类、响应解包、JSON 约定），不继承任何基类。
- **交换快照**：成功结果与失败异常都能拿到原始请求与响应报文、header、耗时、每次尝试记录；异常消息与文本输出不含报文。
- **失败两类**：服务器类（连接失败、读取超时、HTTP 状态码异常、响应无法解析、组装或签名失败）与业务类（业务失败、限流、鉴权失效、自定义），第三方原始码与消息原样保留。读取超时抛独立的 `ThirdPartyTimeoutException`（服务器异常子类），可单独捕获。
- **重试与令牌失效**：普通预算与令牌失效预算各自独立计数；令牌失效后失效旧令牌、重试拿到新令牌成功。
- **降级三层**：接口级 > 客户端级 > 应用级，高优先级整体覆盖不叠加；默认只对服务器类失败降级。
- **日志三层**：摘要、请求头、报文各自可配级别；脱敏覆盖请求头、地址查询参数、JSON 报文字段（含转义形式），每项都有开关。
- **JSON 约定**：命名策略、日期时间格式、null 处理、未知字段处理、Long 精度、键排序六项按第三方生效；同一实体可混用驼峰与下划线。
- **扩展点可用**：用 `HttpURLConnection` 手写的自定义传输、用 lambda 手写的自定义重试策略都能跑通全部端点，**不引入任何第三方 HTTP 客户端库或重试库**。
- **适配器层可用**：[`OrderPlatformProperties`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderPlatformProperties.java) + [`OrderPlatformConfiguration`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderPlatformConfiguration.java) 从 yml 装配客户端与适配器；[`OrderAdapter`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderAdapter.java) 按接口提供业务方法（POST JSON、GET 查询参数、签名、失败翻译）。
- **两个客户端并存**：订单平台（签名 + JSON）与物流平台（静态令牌 + 表单）并排，展示不同第三方约定的装配差异；物流平台还覆盖表单 POST 与 DELETE 请求。
- **第三个平台不鉴权**：通知平台不配鉴权、额外带 `X-Notice` 头，用 `banyan-sign` 做防重签名，并由假服务端 `@OpenApiSigned` 真实验签。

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
| `POST /fake/order/query` | 订单查询：POST JSON 请求体 |
| `POST /fake/order/create` | 订单创建：POST JSON 请求体 |
| `GET /fake/order/list` | 订单列表：GET 查询参数 |
| `POST /fake/order/cancel` | 订单取消：POST JSON 请求体 |
| `POST /fake/biz-fail` | 业务码失败（POST 版本，供适配器样例使用） |
| `POST /fake/server-fail` | 服务器失败（POST 版本，供适配器样例使用） |
| `POST /fake/logistics/shipment` | 创建运单：POST 表单 |
| `GET /fake/logistics/shipment` | 查询运单：GET 查询参数 |
| `DELETE /fake/logistics/shipment` | 删除运单：DELETE |
| `POST /fake/logistics/fail` | 物流业务失败：HTTP 200 + `success=false` |
| `POST /fake/logistics/echo` | 物流回显：表单体与请求头 |
| `POST /fake/notice` | 通知推送：`@OpenApiSigned` 验签，回显报文、额外请求头与签名随机串 |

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
| `TimeoutTest` | 读取超时按请求生效并抛 `ThirdPartyTimeoutException`；客户端级读取超时；单次覆盖优先；连接超时按实例生效；默认传输忽略请求上的连接超时；连接失败归类为 TRANSPORT；超时可重试 |
| `FallbackTest` | 接口级覆盖客户端级且不叠加；客户端级覆盖应用级；只配应用级；应用级开关默认关闭；显式禁用不回落到客户端级；业务失败默认不降级；显式允许后生效；降级值类型不符抛异常；降级自身失败不吞原始失败；降级返回 null 继续抛原始失败；降级只在重试用尽后执行；成功路径不受影响 |
| `LoggingTest` | 三层级别各自可配；整体关闭无输出；业务失败 WARN；服务器失败 ERROR；传输失败 ERROR；降级生效 WARN；降级失败 ERROR；二进制只打字节数；同一调用的日志共用调用标识；两次调用标识不同；日志坐标优先级；每次尝试都有请求头与报文；摘要只输出一行；敏感头 / 查询参数 / 报文字段脱敏；关闭脱敏后打印原值；报文截断；快照保留原始值 |
| `CustomTransportTest` | 自定义传输（`HttpURLConnection` 手写）跑通全部端点；收到正确的待发请求；计时仍由流程给出；业务失败 / HTTP 500 / 二进制 / 表单 / 文本；鉴权与签名仍由流程注入；重试、降级、日志仍由流程提供；失败归类正确；用 `TransportException.timeout(cause)` 显式标注超时；不引入第三方 HTTP 客户端库 |
| `CustomRetryStrategyTest` | 自定义重试策略（lambda 手写）跑通成功、重试、令牌失效；不重试业务失败；快照记录每次尝试；降级与日志仍由流程提供；流程侧硬上限对失控策略生效；策略拿到的重试设置与硬上限正确；判定要求失效令牌；不引入第三方重试库 |
| `AutoConfigurationTest` | 正常加载五个默认 bean；总开关关闭时不注册任何 bean；自定义传输 / 重试策略 / JSON 编解码 / 日志输出 bean 覆盖默认；缺 Jackson 时跳过装配且应用正常启动；配置非法时启动失败；客户端未设超时取配置默认值；客户端设置覆盖默认值；工厂构造的客户端用默认编解码 |
| `OrderAdapterTest` | 配置类装配适配器；POST JSON 查询与创建、GET 列表、取消；成功也能取快照；业务失败翻译成 `OrderBizException`；服务器失败与连接失败翻译成 `OrderResultUnknownException` |
| `OrderPlatformConfigurationTest` | 客户端与适配器由配置类注册为 bean；appKey、时间戳与签名随请求发送；JSON 按平台要求转下划线；appSecret 不出现在请求里 |
| `LogisticsAdapterTest` | 表单 POST 创建、GET 查询、DELETE 删除；`success=false` 翻译成业务失败；服务器失败与连接失败翻译成结果未知 |
| `LogisticsPlatformConfigurationTest` | bean 注册；静态令牌随请求发送；表单体是 urlencoded 键值对且 Content-Type 正确 |
| `NoticeAdapterTest` | 不鉴权 + 额外请求头 + `banyan-sign` 防重签名；服务端验签通过；每次调用 nonce 不同；错误密钥被拒绝 |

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

真实项目里第三方接入分两层：**客户端**封装协议（域名、密钥、签名、JSON 约定、重试），**适配器**封装业务（每个接口一个方法）。业务代码只注入适配器。

样例按平台分包，一个包一个适配器：

```text
adapter/
├── order/        OrderAdapter       签名鉴权、下划线 JSON、POST JSON 与 GET
├── logistics/    LogisticsAdapter   静态令牌、表单 POST、DELETE
├── notice/       NoticeAdapter      不鉴权、X-Notice、sign 模块防重签名
└── support/      公共失败翻译与解包
```

| 平台 | 适配器 | 客户端定义的差异 | 详解 |
|---|---|---|---|
| 订单 | `order/OrderAdapter` | appKey + 时间戳 + 签名；下划线 JSON；POST JSON、GET | 本节 |
| 物流 | `logistics/LogisticsAdapter` | 静态令牌；表单 POST、DELETE；`success` 布尔判定 | 第七节 |
| 通知 | `notice/NoticeAdapter` | 不鉴权；额外 `X-Notice` 头；`banyan-sign` 防重签名 | 第十节 |

三个适配器分别由 `OrderPlatformConfiguration`、`LogisticsPlatformConfiguration`、`NoticePlatformConfiguration` 注册为 bean，业务代码只注入适配器。下面以订单平台为例说明写法，其余两个只是客户端约定不同。

### 1. 配置与客户端：一个 bean 声明一次

[`OrderPlatformProperties`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderPlatformProperties.java) 从 yml 读域名、appKey、appSecret 与各接口路径：

```yaml
order:
  platform:
    base-url: https://api.example.com
    app-key: your-app-key
    app-secret: your-app-secret
    paths:
      query: /order/query
      create: /order/create
      cancel: /order/cancel
      list: /order/list
```

[`OrderPlatformConfiguration`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderPlatformConfiguration.java) 用它们装配客户端，并把适配器也注册成 bean：

```java
@Bean
ThirdPartyClient orderPlatformClient(ThirdPartyClientFactory factory, OrderPlatformProperties properties) {
    return factory.builder("order-platform")
            .baseUrl(properties.getBaseUrl())
            .jsonOptions(JsonOptions.defaults().naming(PropertyNaming.underline()))
            .requestSigner(request -> {
                String timestamp = String.valueOf(System.currentTimeMillis());
                request.header("X-App-Key", properties.getAppKey());
                request.header("X-Timestamp", timestamp);
                request.header("X-Sign", sign(properties.getAppSecret(), request.method(),
                        request.baseUri().getPath(), timestamp));
            })
            .successWhen(response -> "0".equals(response.json().path("code").asText()))
            .errorClassifier(OrderPlatformConfiguration::classify)
            .responseDecoder(ResponsePayload::decodeData)
            .retry(RetrySettings.defaults().maxAttempts(2))
            .build();
}

@Bean
OrderAdapter orderAdapter(@Qualifier("orderPlatformClient") ThirdPartyClient client,
                          OrderPlatformProperties properties) {
    return new OrderAdapter(client, properties);
}
```

要点：

- **多个客户端并存时按 bean 名注入**：同一上下文里有多个 `ThirdPartyClient` 时，Spring 无法按类型区分，`@Bean` 方法参数必须用 `@Qualifier("orderPlatformClient")` 指定；方法名就是 bean 名；
- 域名与密钥只在这里出现一次，appSecret 不随请求发送；
- 签名每次尝试重新计算，重试时时间戳不过期；
- `successWhen` 判定业务码，`errorClassifier` 把业务码翻译成失败类别（令牌失效、限流、业务失败），没有业务码时交回流程按 HTTP 状态判定；
- `decodeData` 统一取 `data` 字段，列表接口按泛型还原。

### 2. 适配器：每个接口一个方法

[`OrderAdapter`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/order/OrderAdapter.java) 持有客户端与配置，路径从 `properties.getPaths()` 取——新增接口只加方法，不用再注入路径：

| 方法 | 请求形态 | 说明 |
|---|---|---|
| `queryOrder(OrderQueryReq)` | POST + JSON 请求体 | 入参是请求对象 |
| `createOrder(CreateOrderReq)` | POST + JSON 请求体 | 带日志坐标 |
| `submitOrder(CreateOrderReq)` | POST + JSON 请求体 | 写操作：`maxAttempts(1)` 关闭普通重试，令牌失效重试仍生效 |
| `listOrders(OrderListQuery)` | GET + 查询参数 | 返回 `List<OrderView>` |
| `cancelOrder(CancelOrderReq)` | POST + JSON，`noFallback()` | 写操作不降级 |

```java
public OrderView createOrder(CreateOrderReq request) {
    return translate(() -> client.execute(
            HttpRequestSpec.post(properties.getPaths().getCreate())
                    .body(request)
                    .logCoordinate("订单创建"),
            OrderView.class)).getData();
}
```

### 3. 失败翻译与快照

`translate` 把库的两类异常翻成应用自己的异常：

- 业务失败 → `OrderBizException`，带第三方码与消息；
- 结果未知（超时 / 5xx / 解析失败 / 连接失败）→ `OrderResultUnknownException`，提示先查单，不能当作没发生直接重发。

成功与失败都能从快照取原始报文：业务代码通常只用 `queryOrder`，排查时用 `queryOrderWithSnapshot`，异常里通过 `getSnapshot()` 取到。

## 七、第二个客户端：表单 POST 与 DELETE

[`LogisticsPlatformConfiguration`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/logistics/LogisticsPlatformConfiguration.java) 与订单平台并列，展示另一套第三方约定：

| 差异点 | 订单平台 | 物流平台 |
|---|---|---|
| 鉴权 | appKey + 时间戳 + 签名 | 静态令牌 `X-Api-Token` |
| JSON 命名 | 下划线 | 驼峰（默认） |
| 成功判定 | `code=0` | `success=true` |
| 失败码 | `code` 分级 | `success=false` + `code` |
| 请求形态 | POST JSON、GET 查询参数 | POST 表单、DELETE、GET |

适配器方法与请求形态：

| 方法 | 形态 |
|---|---|
| `createShipment(ShipmentCreateForm)` | POST 表单（`application/x-www-form-urlencoded`） |
| `queryShipment(String)` | GET + 查询参数 |
| `queryShipmentWithTimeout(String, Duration)` | GET + 查询参数，接口级读取超时（连接超时只能客户端级） |
| `deleteShipment(String)` | DELETE + 查询参数 |

表单接口的适配器写法：入参对象自己转成有序键值对。

```java
public ShipmentView createShipment(ShipmentCreateForm form) {
    return translate(() -> client.execute(
            HttpRequestSpec.post(properties.getPaths().getCreate())
                    .form(form.toForm())
                    .logCoordinate("创建运单"),
            ShipmentView.class)).getData();
}
```

失败翻译复用通用异常 [`AdapterCallException`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/support/AdapterCallException.java)：`isResultUnknown()` 区分「第三方明确拒绝」与「结果未知，先查询确认」。需求简单的平台不必每家各写一套异常。

## 八、日志：请求、请求头与响应在哪里打

**不需要在适配器或配置类里写日志代码。** 每次尝试由流程统一输出三层日志，适配器只用 `logCoordinate("订单查询")` 给这条链路加业务坐标。

一次调用的顺序（日志触发点都在流程里，不在适配器）：

```mermaid
sequenceDiagram
    autonumber
    participant A as OrderAdapter
    participant C as ThirdPartyClient<br/>(DefaultThirdPartyClient)
    participant L as ExchangeLogging
    participant G as ExchangeLogger<br/>(Slf4jExchangeLogger)
    participant H as ExchangeHttpClient<br/>(JdkExchangeHttpClient)

    A->>C: execute(spec, OrderView.class)
    C->>C: toMutableRequest / applyAuth / requestSigner
    C->>C: toRawRequest（序列化 body）
    C->>L: requestSent(prefix, rawRequest, url)
    L->>G: [请求] 方法 + 地址
    L->>G: [请求头] 多值头（脱敏）
    L->>G: [请求体] 原始报文（截断）
    C->>H: send(rawRequest)
    H-->>C: RawResponse
    C->>L: attemptResponse(prefix, rawRequest, rawResponse, bodyText)
    L->>G: [响应头] 多值头
    L->>G: [响应体] 原始报文（截断）
    C->>C: classify（成功 / 业务失败 / 服务器失败）
    alt 可重试且未超预算
        C->>L: retry(prefix, attemptNumber, category)
        L->>G: [重试] WARN
        C->>C: 退避后重新组装、重新签名
    end
    C->>L: summary(snapshot, failure, result)
    L->>G: [摘要] INFO / WARN / ERROR
    alt 服务器类失败且配置了降级
        C->>L: fallbackApplied(prefix, category, reason)
        L->>G: [降级] WARN
    end
    C-->>A: ExchangeResult 或 ThirdPartyException
```

具体位置：

| 日志 | 触发点 |
|---|---|
| `[请求]` `[请求头]` `[请求体]` | `DefaultThirdPartyClient.AttemptOperation#attempt` 第 4 步前，`logging.requestSent(...)` |
| `[响应头]` `[响应体]` | 同上，`transport.send(...)` 返回后，`logging.attemptResponse(...)` |
| `[重试]` | 同一次尝试判定为可重试后，`logging.retry(...)` |
| `[摘要]` | `execute(...)` 层每次调用结束，`logging.summary(...)` |
| `[降级]` | `execute(...)` 层降级生效或失败时 |

`DefaultThirdPartyClient` 里看不到 `log.info` 是刻意分层：它只调 `ExchangeLogging`，由后者做格式化、脱敏与级别判断，再交给 `ExchangeLogger`；默认实现 `Slf4jExchangeLogger` 才真正调用 slf4j。要换成自己的日志通道（例如推送到消息队列）时，实现 `ExchangeLogger` 即可，流程不动。

三层日志的级别与配置：

| 层 | 内容 | 默认级别 | 配置项 |
|---|---|---|---|
| 摘要 | 方法、地址、状态码、耗时、尝试次数、结果与失败类别 | `INFO` | `logging.summary-level` |
| 请求头 / 响应头 | 多值头，按名单脱敏 | `DEBUG` | `logging.header-level` |
| 请求体 / 响应体 | 原始报文，按长度截断、按字段脱敏 | `DEBUG` | `logging.body-level` |

日志类别固定为 `摘要` / `请求` / `请求头` / `请求体` / `响应头` / `响应体` / `重试` / `降级`，logger 名是 `cn.kennylee.banyan.thirdparty.exchange`。

**排查时想看报文**，二选一：

```yaml
banyan:
  thirdparty:
    logging:
      header-level: INFO   # 默认 DEBUG
      body-level: INFO     # 默认 DEBUG
```

或在 logback 里单独调这个 logger：

```xml
<logger name="cn.kennylee.banyan.thirdparty.exchange" level="DEBUG"/>
```

实际输出示意（请求头按默认名单脱敏）：

```text
[摘要] exchangeId=3f9a1c02 坐标=订单查询 order-platform POST https://api.example.com/order/query → 200 耗时=12ms 总耗时=13ms 尝试=1（普通上限=2，AUTH重试=0） 结果=成功
[请求] exchangeId=3f9a1c02 坐标=订单查询 → POST https://api.example.com/order/query
[请求头] exchangeId=3f9a1c02 坐标=订单查询 X-App-Key=[***] X-Timestamp=[1796800000000] Content-Type=[application/json;charset=UTF-8]
[请求体] exchangeId=3f9a1c02 坐标=订单查询 {"order_no":"X1"}
[响应头] exchangeId=3f9a1c02 坐标=订单查询 Content-Type=[application/json;charset=UTF-8]
[响应体] exchangeId=3f9a1c02 坐标=订单查询 {"code":"0","msg":"ok","data":{"order_no":"X1","amount":100}}
```

说明：

- 日志脱敏只管输出，**快照永远保留原始值**：成功结果与异常都能通过 `getSnapshot()` 取到未打码的报文，不受日志级别影响；
- 查询参数与 JSON 报文字段的脱敏名单在 core 的 `ExchangeLogOptions`，按客户端配置：`maskedQueryParams(...)`、`maskedBodyFields(...)`、`withoutMasking()`；yml 里的 `logging.masked-headers` 只管请求头；
- 排查完记得把级别调回，避免生产打全量报文。

完整场景见 `LoggingTest`（22 个用例）。

## 九、替换 HTTP 传输

传输层是 `ExchangeHttpClient` 接口，只有一个方法：

```java
RawResponse send(RawRequest request);
```

它只负责三件事：按待发请求发出请求；把状态码、响应头、响应体字节填进 `RawResponse`；失败时抛 `TransportException`。**不解析响应、不判定业务码、不重试、不打日志**——这些仍由流程完成，耗时也由流程测量，所以换任何 HTTP 客户端都自动获得重试、降级、日志与快照。

### 全局替换：注册一个 bean

自动装配的默认传输带 `@ConditionalOnMissingBean`，注册自己的实现即可整体替换：

```java
@Bean
ExchangeHttpClient myHttpClient() {
    return new UrlConnectionTransport();
}
```

### 按客户端替换：builder

只有某个第三方要用别的客户端时，在它的 definition 上指定：

```java
return factory.builder("order-platform")
        .baseUrl(properties.getBaseUrl())
        .transport(new UrlConnectionTransport())
        .build();
```

### 例子

[`UrlConnectionTransport`](src/test/java/cn/kennylee/banyan/samples/thirdparty/UrlConnectionTransport.java) 用 JDK 自带的 `HttpURLConnection` 手写了一份传输，不引入任何第三方 HTTP 客户端库；[`CustomTransportTest`](src/test/java/cn/kennylee/banyan/samples/thirdparty/CustomTransportTest.java) 用它跑通全部端点，并断言鉴权、签名、重试、降级、日志、失败归类仍由流程提供。底层客户端抛的超时异常不在自动识别列表里时，用 `TransportException.timeout(cause)` 显式标注为读取超时。

## 十、不鉴权、额外请求头与防重签名

[`NoticeAdapter`](src/main/java/cn/kennylee/banyan/samples/thirdparty/adapter/notice/NoticeAdapter.java) 是第三个适配器，覆盖前两个没有的场景。

### 不鉴权

两种写法：

- **整个平台不鉴权**：definition 里不配 `tokenSupplier` / `authApplier`，通知平台就是这样；
- **单个接口不鉴权**：`HttpRequestSpec.get(...).skipAuth()`，该请求既不注入令牌也不执行签名（`EndToEndExchangeTest#skipAuthDoesNotInjectToken` 有覆盖）。

### 额外请求头

在 `requestSigner` 里直接加：

```java
request.header("X-Notice", properties.getNotice());
```

### 防重签名：接 `banyan-sign`

客户端用 `banyan-sign-client` 的 `OpenApiRequestSigner`：

```java
OpenApiRequestSigner signer = OpenApiRequestSigner.builder()
        .keyId(properties.getKeyId())
        .secret(properties.getSecret())
        .plainBody()                 // 只签名，不加密报文
        .build();

return factory.builder("notice-platform")
        .baseUrl(properties.getBaseUrl())
        .requestSigner(request -> {
            request.header("X-Notice", properties.getNotice());
            SignedRequest signed = signer.sign(unsigned(request));
            signed.headers().forEach(request::header);   // X-Banyan-* 签名头
        })
        .successWhen(response -> response.json().path("success").asBoolean())
        .responseDecoder(ResponsePayload::decodeData)
        .build();
```

三个要点：

1. **签名对最终发送的原文计算**，所以适配器用 `bodyText(json, "application/json")` 传已序列化的报文，而不是 bean——避免签名与发送各序列化一次导致不一致；
2. **每次尝试都重新签名**：重试时时间戳与 nonce 都会变化，服务端的防重校验不会误杀；
3. **服务端真实验签**：假服务端的 `/fake/notice` 标了 `@OpenApiSigned`，配置在 `application.yml` 的 `banyan.openapi-sign.keys`。测试 `wrongSecretIsRejected` 用错误密钥调用会被拒绝，证明不是只发头不校验。

适配器本身只做拼请求与失败翻译：

```java
public NoticeReceipt notify(String payload) {
    return translate(() -> client.execute(
            HttpRequestSpec.post(properties.getPaths().getNotify())
                    .bodyText(payload, "application/json")
                    .logCoordinate("通知推送"),
            NoticeReceipt.class)).getData();
}
```
