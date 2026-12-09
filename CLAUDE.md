# CLAUDE.md

`banyan-samples` 是独立的公共仓库，放 `banyan` 的可运行集成样例；本身不发布、不是库。

## 与 banyan 的关系

- `banyan-starter` 是库；模块内的纯单元/契约测试放各模块 `src/test`。
- 新增 banyan 能力时，默认在本仓补一个「需要整个应用跑起来」的集成样例。
- **单元测试**验证类/方法契约；**本仓用例**验证真实容器、真实客户端/服务端链路与配置组合，两者不要混为一谈。

## 模块约定

- 每个样例是独立 Maven 模块，在根 `pom.xml` 的 `<modules>` 登记。
- 尽量覆盖多情景：正常、边界、失败、自定义配置、关闭开关。
- 不写死本地地址：端口用 `SERVER_PORT` 或随机端口，broker 地址用 `${ENV_VAR:default}` 占位符。
- 测试优先使用内嵌基础设施，不要求外部服务。
- 公共仓库 README 不写公司内部名词、不写本地绝对路径、不写个人环境。

## 🔴 测试规范

每个 `@Test` / `@ParameterizedTest` 方法体必须用 `// given` / `// when` / `// then` 分三段，段间空一行、顺序固定，空段可省略；只为分段加注释，不新增变量、断言或拆分调用。断言不要绑死 locale / 时区 / 编码。

写完用库仓的 `scripts/check-test-layout.py` 自检：

```bash
python3 ../banyan-starter/scripts/check-test-layout.py banyan-samples-thirdparty
```

**🔴 代码评审的 Standards 轴必须把工作区通用代码规范（`my-code-spec`）的全部文件列入来源**，不能只查仓内文档。

## application.yml 约定

样例的 `application.yml` 是**使用示范**，不是内部运行参数：必须把所引入 banyan 模块的配置项显式写出来。

- **显式列出该样例相关模块的配置项**：至少包含模块 `enabled` 总开关、样例用到的子开关与参数；每个键用行内注释标出默认值与作用。不要只写一个 `banyan.xxx.enabled: true` 就结束。
- **只写与样例当前行为一致的值**：不为了「演示」改变默认行为。默认关闭的可选能力（如 `banyan.spring.mvc.jackson.enabled`）保持关闭并注明「默认关闭」。
- **不抄全量键表**：完整键表在各库模块的 `<artifactId>.yml` 与 banyan-starter 根 `CONFIGURATION.md`；样例 yml 的注释用文字指向对应模块的参考文件（跨仓，不写链接、不写绝对路径）。
- **原生中间件配置照常显式**：`spring.kafka.*`、`rocketmq.*` 等后端原生配置保持原样，不塞进 `banyan.*`。
- 多模块样例（如 mq 家族）各子模块只写自己用到的能力开关与本模块实例，不要为了统一把无关模块的键复制过去。

## README 要求

每个模块 README 必须写清楚：

1. 这个样例验证什么能力；
2. 如何启动与固定端口；
3. 关键配置项（与 `application.yml` 显式列出的键保持一致）；
4. 测试用例索引（按场景列）；
5. 如何单独跑测试，以及先安装 banyan 库的命令。
