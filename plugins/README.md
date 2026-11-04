# Deadman 插件目录

本目录存放**可插拔**的支撑模块，与 `deadman-system`、`deadman-security` 等核心分层解耦。插件通过 SPI 或自动配置接入，在 `deadman-app` 中按需引入依赖即可启用。

## 插件一览

| 模块                                                                      | 配置前缀                             | 职责                                                                                                                                    | OpenAPI                                                                                                 |
| ------------------------------------------------------------------------- | ------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| [deadman-plugin-websocket](#deadman-plugin-websocket)                     | `deadman.plugin.websocket`           | WebSocket 多通道消息、持久化与重试                                                                                                      | —                                                                                                       |
| [deadman-plugin-wechat](#deadman-plugin-wechat)                           | `deadman.plugin.wechat-miniprogram`  | 微信小程序登录（多端 login-bindings）、OAuth/手机号 SPI                                                                                 | [WechatMiniprogramController.yaml](../doc/deadman-plugin-wechat/WechatMiniprogramController.yaml)       |
| [deadman-plugin-excel](#deadman-plugin-excel)                             | `deadman.plugin.excel`               | EasyExcel 导入导出工具包                                                                                                                | —                                                                                                       |
| [deadman-plugin-storage-local](#deadman-plugin-storage-local)             | `deadman.plugin.storage-local`       | 本地磁盘存储 Provider（依赖 extension-file）                                                                                            | 见 extension-file 文档 `/files/**`                                                                      |
| [deadman-plugin-storage-oss](#deadman-plugin-storage-oss)                 | `deadman.plugin.storage-oss`         | 阿里云 OSS 存储 Provider（依赖 extension-file）                                                                                         | 见 extension-file 文档                                                                                  |
| [deadman-plugin-pay-wechat](#deadman-plugin-pay-wechat)                   | `deadman.plugin.pay-wechat`          | 微信 JSAPI 支付 Provider 实现（依赖 extension-pay）                                                                                     | —                                                                                                       |
| [deadman-plugin-logistics-kuaidi100](#deadman-plugin-logistics-kuaidi100) | `deadman.plugin.logistics-kuaidi100` | 快递100 实时查单 Provider（依赖 extension-logistics）                                                                                   | —                                                                                                       |
| [deadman-plugin-im-tencent](#deadman-plugin-im-tencent)                   | `deadman.plugin.im-tencent`          | 腾讯云 IM：UserSig 签发、账号同步与用户域桥接 SPI                                                                                       | [ImClientAdminIntegration.md](../doc/deadman-plugin-im-tencent/ImClientAdminIntegration.md)             |
| [deadman-plugin-data-scope](#deadman-plugin-data-scope)                   | `deadman.plugin.data-scope`          | 数据权限：`@DataScope` + `@DataColumn` + MyBatis-Plus SQL 拼接                                                                          | [UserDataScopeAdminController.yaml](../doc/deadman-plugin-data-scope/UserDataScopeAdminController.yaml) |
| deadman-plugin-identity                                                   | `deadman.plugin.identity`            | 可复用实名/企业认证：活体检测、人脸比对与认证记录。文案在插件内 `i18n/deadman-plugin-identity/`                                         | 由 `deadman-component-wgb` 暴露 HTTP                                                                    |
| deadman-plugin-sms                                                        | `deadman.plugin.sms`                 | 可复用短信验证码：生成、限流、校验与可替换发送通道。文案在 `i18n/deadman-plugin-sms/`                                                   | 无 HTTP，由业务或 support 调用                                                                          |
| deadman-plugin-sms-login                                                  | `deadman.plugin.sms-login`           | 可复用验证码登录：按 `login-bindings` 注册 LoginProvider，用户开通由 `SmsLoginUserLoader` 桥接。文案在 `i18n/deadman-plugin-sms-login/` | `POST {组认证前缀}/login/sms`，用户端为 `/client/api/auth/login/sms`                                    |
| [deadman-plugin-asr](#deadman-plugin-asr)                                 | `deadman.plugin.asr`                 | 腾讯云一句话识别：`AsrService.recognize(byte[])` 将 MP3 转为文本，不持久化录音或识别结果                                                | 无 HTTP，由业务调用 `AsrService`                                                                        |

能力延伸模块见 [extensions/](../extensions/README.md)（支付 `deadman-extension-pay`、文件 `deadman-extension-file`、物流 `deadman-extension-logistics`）。

## 插拔方式

1. 在根 `pom.xml` 的 `<modules>` 与 `<dependencyManagement>` 中登记新插件（已有插件可跳过）。
2. 在 `deadman-app/pom.xml` 中增加依赖，例如：

   ```xml
   <dependency>
       <groupId>com.mtfm</groupId>
       <artifactId>deadman-plugin-excel</artifactId>
   </dependency>
   ```

3. 在 `application.yaml` 中配置并开关：`deadman.plugin.<kebab-name>.enabled`（环境变量 `DEADMAN_PLUGIN_<NAME>_ENABLED`）。
4. 移除依赖或设置 `enabled: false` 即可停用，不影响核心模块编译。

各插件通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 注册 `*AutoConfiguration`。

### 依赖约定

| 允许                                                   | 禁止                                |
| ------------------------------------------------------ | ----------------------------------- |
| `deadman-common`、`deadman-core`                       | 依赖 `deadman-system`（除特殊桥接） |
| 依赖其他插件（如 `storage-local` → `file`）            | 插件内直接写管理端 JWT 逻辑         |
| 依赖 `deadman-security`（登录 SPI、OAuth 注入 SPI）    | 与 `system` / `security` 形成环依赖 |
| 通过 SPI 与 **component** 桥接（如 wechat 手机号绑定） | 插件硬依赖 component 业务类         |

业务适配（如管理端 WebSocket 鉴权）放在 `deadman-app` 或对应 **component** 中实现 SPI。

---

## deadman-plugin-websocket

基于 Spring WebSocket 的消息通道插件。

| 能力       | 说明                                                         |
| ---------- | ------------------------------------------------------------ |
| 消息通道   | 业务侧通过 `MessageChannelFactory` 声明 Bean，按用户体系隔离 |
| 统一负载体 | `WsMessage`，通道可继承扩展                                  |
| 调度器     | `MessageDispatcher`：持久化 → 投递 → 重试                    |
| 持久化     | 表 `plugin_ws_message`（含于主库 `schema.sql`）              |
| 拦截器     | `MessageDeliveryInterceptor`，投递成功或最终失败后回调       |

**配置示例：**

```yaml
deadman:
  plugin:
    websocket:
      enabled: true
      endpoint-path: /ws
      dispatch:
        max-retry: 3
        retry-interval: 30s
        batch-size: 50
```

**连接地址：**

```
ws://{host}:{port}/ws/{channelCode}?token={jwt}
```

管理端站内信：`/ws/inbox?token={adminJwt}`；用户端站内信：`/ws/client-inbox?token={clientJwt}`。
通用通道鉴权参考 `deadman-app` 中 `AdminJwtWebSocketAuthenticator` / `ClientJwtWebSocketAuthenticator`。

**注册通道：**

```java
@Configuration
public class WebSocketChannelConfiguration {

    @Bean
    MessageChannel inboxMessageChannel(MessageChannelFactory factory) {
        return factory.create("inbox", "站内信收件箱");
    }
}
```

**发送消息：**

```java
@Autowired
@Qualifier("inboxMessageChannel")
private MessageChannel inboxMessageChannel;

inboxMessageChannel.dispatch("NEW_MESSAGE", String.valueOf(userId), Map.of("notificationId", id));
```

**SPI：** `WebSocketAuthenticator`、`MessageTransport`、`MessageDeliveryInterceptor`

---

## deadman-plugin-wechat

微信小程序能力，**与具体用户体系解耦**：仅依赖 `deadman-security` 的登录 Provider 框架与 OAuth 注入 SPI；与 `deadman-component-client` 等业务组件通过 **桥接层** 在 app 中组装。

| 能力           | 说明                                                                 |
| -------------- | -------------------------------------------------------------------- |
| 小程序登录     | 实现 `LoginProvider`，按 `login-bindings` 可同时注册到多个用户体系组 |
| 手机号绑定 SPI | `WechatPhoneBindingHandler`，由用户体系组件实现（如 client 桥接）    |
| OAuth 用户注入 | 通过 `OAuthLoginUserService`（security SPI），由目标用户体系提供实现 |

### 多端登录（login-bindings）

每项 binding 会动态注册一个独立的微信登录 Provider，endpoint 由目标组的 `authBasePath` + 路径段决定：

```yaml
deadman:
  plugin:
    wechat-miniprogram:
      enabled: true
      app-id: ${DEADMAN_WECHAT_MINIPROGRAM_APP_ID}
      app-secret: ${DEADMAN_WECHAT_MINIPROGRAM_APP_SECRET}
      login-bindings:
        - group-id: client
        - group-id: admin # 可选：管理端也支持微信登录
          login-path-segment: wechat-miniprogram # 可选，默认 wechat-miniprogram
```

| group-id | 登录 endpoint（默认路径段）                                                    |
| -------- | ------------------------------------------------------------------------------ |
| `client` | `POST /client/api/auth/login/wechat-miniprogram`                               |
| `admin`  | `POST /api/auth/wechat-miniprogram`（需 admin 组实现 `OAuthLoginUserService`） |

### 与 client 组件桥接

wechat 插件**不依赖** client 模块。在 `deadman-app` 同时引入两者时，client 自动装配桥接：

| 桥接类                              | 职责                                                                                      |
| ----------------------------------- | ----------------------------------------------------------------------------------------- |
| `ClientOAuthLoginUserService`       | 实现 `OAuthLoginUserService`，微信登录注入 client 用户                                    |
| `ClientWechatPhoneBindingHandler`   | 实现 `WechatPhoneBindingHandler`，绑定手机号到 client 账号                                |
| `ClientWechatMiniprogramController` | `GET/POST /client/api/wechat-miniprogram/binding`、`GET .../phone`、`POST .../phone/bind` |

桥接开关：`deadman.component.client.wechat.enabled`（默认 `true`，需 classpath 同时存在 wechat 插件）。

### 扩展新用户体系

1. 实现 `LoginProviderGroupContributor` 注册 API 前缀与认证路径
2. 实现 `OAuthLoginUserService`（`loginGroupId` 与组一致）
3. （可选）实现 `WechatPhoneBindingHandler`
4. 在 `login-bindings` 中增加 `group-id: {your-group}`

无需修改 wechat 插件源码。

**依赖：** `deadman-common`、`deadman-core`、`deadman-security`

**OpenAPI：** 手机号绑定接口见 [ClientWechatMiniprogramController](../doc/deadman-plugin-wechat/WechatMiniprogramController.yaml)（由 client 桥接提供）

---

## deadman-plugin-excel

基于 **EasyExcel 4.x** 的导入导出工具包，注入 `DeadExcelService` 使用。

| 能力     | 说明                                                              |
| -------- | ----------------------------------------------------------------- |
| 导入     | `importList(InputStream, Class<T>)`，支持 POJO / Record           |
| 导出     | `export(OutputStream, Class<T>, List<T>)`                         |
| 列注解   | `@DeadExcelColumn` 定义表头、列宽、日期格式                       |
| 自定义列 | `DeadExcelColumns` / `DeadExcelExporter` 链式裁剪、重命名、计算列 |

**配置示例：**

```yaml
deadman:
  plugin:
    excel:
      enabled: true
```

**使用示例：**

```java
@Autowired
private DeadExcelService deadExcelService;

// 导入
List<UserRow> rows = deadExcelService.importList(inputStream, UserRow.class);

// 导出（自定义列）
DeadExcelExporter.of(deadExcelService, UserRow.class)
    .data(users)
    .sheetName("用户列表")
    .columns(c -> c.only("userCode", "nickname").header("userCode", "用户编码"))
    .write(response.getOutputStream());
```

**依赖：** 仅 `deadman-common`（最轻量插件）

---

文件主能力见 [extensions/deadman-extension-file](../extensions/deadman-extension-file/README.md)（`deadman.plugin.file`）。

## deadman-plugin-storage-local

`FileStorageProvider` 的默认实现：文件落盘至本地目录，并映射 **`GET /files/**`\*\* 公开直链。

| 能力        | 说明                                              |
| ----------- | ------------------------------------------------- |
| Provider ID | `local`                                           |
| 存储路径    | `{base-path}/{bizType}/{yyyy/MM/dd}/{uuid}.ext`   |
| 直链        | `accessUrl` 如 `/files/avatar/2026/06/07/xxx.png` |
| 静态映射    | `LocalStorageWebMvcConfig` + 匿名 Security 链     |

**配置示例：**

```yaml
deadman:
  plugin:
    storage-local:
      enabled: true
      base-path: ${DEADMAN_PLUGIN_STORAGE_LOCAL_BASE_PATH:./data/files}
      public-url-prefix: /files
```

**依赖：** `deadman-extension-file`（须同时引入 extension 模块）

---

## deadman-plugin-storage-oss

阿里云 OSS 对象存储 Provider，为 file 插件提供 `providerId = oss` 的后端。

| 能力        | 说明                                                                |
| ----------- | ------------------------------------------------------------------- |
| Provider ID | `oss`                                                               |
| Bucket 路由 | `bizType` → Bucket 由插件配置 `bucket-routing` 解析，与业务标签解耦 |
| 物理定位    | 元数据 `storage_bucket` + `storage_key` 持久化，读删时还原          |
| 公开访问    | 支持 CDN 直链与签名 URL；可按 Bucket 覆盖 `bucket-access-modes`     |

**bizType 与 Bucket 分离：**

- `bizType`：业务分类标签，写入 `plugin_file_metadata.biz_type`，供查询审计
- `storage_bucket`：OSS 插件按路由选定，写入元数据，**不由业务方传入**
- `storage_key`：对象 Key，规则 `{bizType}/yyyy/MM/dd/{uuid}.ext`

**配置示例：**

```yaml
deadman:
  plugin:
    file:
      enabled: true
      default-provider: oss # 切换 OSS 为默认后端
    storage-oss:
      enabled: true
      endpoint: ${OSS_ENDPOINT}
      access-key-id: ${OSS_ACCESS_KEY_ID}
      access-key-secret: ${OSS_ACCESS_KEY_SECRET}
      default-bucket: engineering-public
      bucket-routing:
        rent: engineering-user-upload
        spare-part: engineering-merchant
        merchant-license: engineering-private
      cdn-domains:
        engineering-user-upload: https://cdn-user.example.com
      bucket-access-modes:
        engineering-private: signed
      public-url-mode: cdn
      signed-url-expire-seconds: 3600
```

**业务接入（插拔无关）：**

1. 业务组件 `pom.xml` 依赖 `deadman-extension-file`（及 `deadman-plugin-storage-oss`）
2. 调用 `FileService.upload(...)` 或 `POST /api/files/upload`，传入**已注册**的 `bizType`
3. 使用返回的 `accessUrl` / `fileCode` 写入业务表，**无需引用 common SPI**

**依赖：** `deadman-extension-file`（须同时引入 extension 模块）；默认 `enabled: false`，不影响现有 local 启动

---

## deadman-plugin-pay-wechat

微信 JSAPI 支付 **Provider 实现**（`providerId = wechat-jsapi`），依赖 [deadman-extension-pay](../extensions/deadman-extension-pay/README.md)。

| 能力     | 说明                                  |
| -------- | ------------------------------------- |
| Provider | `WechatJsapiPaymentProvider`          |
| 回调     | `WechatJsapiPayNotifyController`      |
| Mock     | `mock-enabled: true` 时无需真实商户号 |

**完整文档：** [deadman-plugin-pay-wechat/README.md](deadman-plugin-pay-wechat/README.md)

**依赖：** `deadman-extension-pay` + 本模块；默认 `enabled: false`

---

## deadman-plugin-pay-mock

Mock 支付 **Provider 实现**（`providerId = mock`），依赖 [deadman-extension-pay](../extensions/deadman-extension-pay/README.md)。

| 能力     | 说明                               |
| -------- | ---------------------------------- |
| Provider | `MockPaymentProvider`              |
| 回调     | `POST /client/api/pay/mock/notify` |
| 查单     | 默认返回 `SUCCESS`                 |

**完整文档：** [deadman-plugin-pay-mock/README.md](deadman-plugin-pay-mock/README.md)

**依赖：** `deadman-extension-pay` + 本模块；默认 `enabled: false`

**C 端文件上传（OSS 联调，独立能力）：**

| 模块                          | 接口                            |
| ----------------------------- | ------------------------------- |
| `deadman-support-client-file` | `POST /client/api/files/upload` |

---

## deadman-plugin-logistics-kuaidi100

快递100 物流渠道插件，实现 extension 中各领域 Provider SPI（实时查单、识别、面单、寄件等），依赖 [deadman-extension-logistics](../extensions/deadman-extension-logistics/README.md)。

**完整文档：** [deadman-plugin-logistics-kuaidi100/README.md](deadman-plugin-logistics-kuaidi100/README.md)

**依赖：** `deadman-extension-logistics` + 本模块；默认 `enabled: false`

---

## deadman-plugin-im-tencent

腾讯云 IM：UserSig 签发、账号同步，以及 `ImUserRealmBridge` 用户域桥接 SPI。

**完整文档：** [deadman-plugin-im-tencent/README.md](deadman-plugin-im-tencent/README.md)

**接入说明：** [ImClientAdminIntegration.md](../doc/deadman-plugin-im-tencent/ImClientAdminIntegration.md)

**依赖：** 本模块；默认 `enabled: true`

---

## deadman-plugin-data-scope

管理端行级数据权限：用户独立的 `user_data_scope` 配置决定可见范围（与角色解耦）。**插件自包含**，移除后 common/system/security 无残留。

| 数据范围         | 说明                                      |
| ---------------- | ----------------------------------------- |
| `ALL`            | 全部数据                                  |
| `DEPT`           | 本部门（未配置用户默认）                  |
| `DEPT_AND_CHILD` | 本部门及下级                              |
| `SELF`           | 仅本人                                    |
| `CUSTOM`         | 自定义，可见部门见 `user_data_scope_dept` |

**API：**

- `GET/PUT /api/users/{userId}/data-scope` — 查询/分配数据范围
- 用户详情 VO 不再包含 dataScope，请单独调用上述接口

**OpenAPI：** [UserDataScopeAdminController.yaml](../doc/deadman-plugin-data-scope/UserDataScopeAdminController.yaml)

**运行时：** 登录后预热 Redis 缓存；`DataScopeContextFilter` 注入请求上下文；`@DataScope` 开启调用链过滤；MyBatis 拦截器读取 `@DataColumn` 拼接 SQL。

**注解（`deadman-plugin-data-scope` 模块内 `annotation` 包）：**

| 注解                        | 作用                                                           |
| --------------------------- | -------------------------------------------------------------- |
| `@DataScope`                | Service/Controller 方法或类启用数据隔离                        |
| `@DataScopeIgnore`          | 忽略数据隔离                                                   |
| `@DataColumn(dept=, user=)` | Mapper 声明部门/用户过滤列（表名默认从实体 `@TableName` 推导） |

业务模块（如 `deadman-system`）依赖 `deadman-plugin-data-scope` 打注解；`deadman-app` 引入同一插件后切面与拦截器生效。插件通过 common SPI 与 system 解耦，无 Maven 环依赖。

**与 core 集成：** 用户领域事件在 `deadman-common`；system 发布、插件监听；SPI：`DataScopeUserBridge`、`DataScopeDepartmentTreeBridge`。

**配置：**

```yaml
deadman:
  plugin:
    data-scope:
      enabled: true
      # columns:  # 可选 YAML 兜底，大项目优先用 @DataColumn
      #   some_table:
      #     dept-column: dept_id
      #     user-column: user_id
```

**示例：**

- `UserBaseMapper`：`@DataColumn(dept = "department_id", user = "id")`
- `UserAdminQueryService.pageUsers`：`@DataScope`

---

## deadman-plugin-asr

腾讯云语音识别的一句话识别（`SentenceRecognition`）。只暴露 `AsrService.recognize(byte[])`，不依赖具体用户体系，也不保存录音或识别正文。

| 能力 | 说明                                                                          |
| ---- | ----------------------------------------------------------------------------- |
| 入参 | MP3 原始字节；空音频或超过 2MB 直接拒绝，以保证 Base64 后低于接口 3MB 限制    |
| 时长 | 单段最多 60 秒；更长内容由调用方分段录入后自行拼接                            |
| 模型 | `engine`，默认 `16k_zh`，可换成账号已开通的方言模型                           |
| 凭据 | `secret-id`、`secret-key`；未配置时调用返回业务错误，不向客户端暴露供应商响应 |

`enabled: true` 时才装配 `AsrService`。插件本身没有 HTTP 接口，业务侧鉴权后再调用。

**配置示例：**

```yaml
deadman:
  plugin:
    asr:
      enabled: true
      secret-id: ${DEADMAN_PLUGIN_ASR_SECRET_ID:}
      secret-key: ${DEADMAN_PLUGIN_ASR_SECRET_KEY:}
      engine: 16k_zh
```

**调用：**

```java
String text = asrService.recognize(mp3Bytes);
```

**依赖：** `deadman-common` 与腾讯云 ASR SDK。腾讯云账号需开通语音识别及对应模型。自动测试不调用真实收费接口。

**完整文档：** [deadman-plugin-asr/README.md](deadman-plugin-asr/README.md)

---

## 新增插件规范

1. 在 `plugins/deadman-plugin-{name}/` 下新建子模块，父 POM 为根项目 `deadman-admin`。
2. 包根：`com.mtfm.deadman.plugin.{name}`（子域可再分包，如 `wechat.miniprogram`）。
3. 在根 `pom.xml` 的 `<modules>` 与 `<dependencyManagement>` 登记 artifact。
4. 提供 `Deadman{Name}PluginAutoConfiguration` + `AutoConfiguration.imports`。
5. 配置类：`{Name}PluginProperties`，前缀 `deadman.plugin.{kebab-name}`。
6. 不反向依赖 `deadman-system`；鉴权、RBAC 桥接放在 `deadman-app` 或 **components**。
7. 若有独立表，DDL 放在 `src/main/resources/db/{name}/schema.sql`，插件表名建议 `plugin_{name}_*`。
8. 有 HTTP 接口时，在 [doc/](../doc/README.md) 下补充 OpenAPI YAML。

### 插件 vs 组件

|          | **Plugin**                 | **Component**                             |
| -------- | -------------------------- | ----------------------------------------- |
| 定位     | 工具、基础设施、可替换实现 | 完整业务域（独立 API 前缀、用户体系可选） |
| 开关     | `deadman.plugin.*`         | `deadman.component.*`                     |
| 目录     | `plugins/`                 | `components/`                             |
| 组件目录 | 一般不注册                 | 注册 `DeadmanComponentDescriptor`         |

详见 [components/README.md](../components/README.md)。
