# 瑞吉外卖 —— 双端认证与统一响应改造

基于 Spring Boot 2.7.18 + MyBatis-Plus 3.5.3.2。本次改造把原先的 Session + MD5 登录，
替换为 **统一 Result 响应 + JWT 双密钥 + BCrypt + ThreadLocal 身份传递 + 拦截器鉴权**。

---

## 一、三条约定（先看这里）

全项目**只有三个状态码**，HTTP 状态始终为 200，前端只需判断 `code`：

| code | 含义 | 典型场景 |
| --- | --- | --- |
| `200` | 成功 | 登录、发码、查询当前用户、修改密码成功 |
| `400` | 必填项没填 | 手机号为 `""`、验证码为空、用户名为空、原密码为空、请求体缺失 |
| `4001` | 业务失败 | 填了但格式不对、验证码错误/过期、密码错误、账号锁定、未登录/token 无效、唯一键冲突、系统异常 |

```json
{"code": 200, "msg": "成功", "data": {"token": "eyJhbGciOi...", "user": {...}}}
{"code": 400, "msg": "手机号不能为空", "data": null}
{"code": 4001, "msg": "手机号格式不正确", "data": null}
```

> 必填用 `@NotBlank`/`@NotNull`，格式用 `@Pattern`/业务校验；
> `GlobalExceptionHandler` 根据校验注解区分两者，Service 抛出的 `BusinessException` 默认映射为 4001。

---

## 二、快速开始

### 1. 环境

JDK 11 或 17、Maven 3.6+、MySQL 8.x。本机数据库配置在 `src/main/resources/application.yml`
（`localhost:3306/reggie`，root / 空密码），按实际环境修改。

### 2. 数据库

- **全新环境**：执行 `sql/db_reggie.sql`（已包含 BCrypt 初始密码和锁定字段）。
- **已有旧库**：先执行 `sql/upgrade_login_v2.sql`（补锁定字段和测试员工），
  再执行 `sql/upgrade_auth_bcrypt.sql`（把 MD5 密码换成 BCrypt 哈希）。

初始账号：`admin / admin123`（管理员）、`test01 / test1234`（用于失败锁定测试）。
顾客无需预建账号，首次用手机号登录会自动注册。

### 3. 启动与访问

```bat
mvn -DskipTests clean package
java -Dfile.encoding=UTF-8 -jar target/reggie_take_out-1.0-SNAPSHOT.jar
```

| 端 | 页面 | 主要接口 |
| --- | --- | --- |
| 用户端 | `http://localhost:8080/front/page/login/login.html` | `/user/auth/sendCode`、`/user/auth/login` |
| 管理端 | `http://localhost:8080/backend/page/login/login.html` | `/admin/auth/login` |

> `reggie.demo.enabled` 默认 `true`，发码接口会在 `data.value` 回显验证码，课堂可直接跑通。
> **上线前必须设为 `false` 并接入短信服务**，否则验证码会泄露。

---

## 三、接口一览

| 方法 | 路径 | 参数 | 成功 data | 鉴权 |
| --- | --- | --- | --- | --- |
| POST | `/user/auth/sendCode` | `{"phone"}` | `{value, demo, expireSeconds}` | 无需 |
| POST | `/user/auth/login` | `{"phone","code"}` | `{token, user}` | 无需 |
| GET | `/user/auth/current` | 无 | 当前用户 | 用户 token |
| POST | `/user/auth/logout` | 无 | 提示语 | 用户 token |
| POST | `/admin/auth/login` | `{"username","password"}` | `{token, employee}` | 无需 |
| GET | `/admin/auth/current` | 无 | 当前员工 | 管理端 token |
| POST | `/admin/auth/changePassword` | `{"oldPassword","newPassword"}` | 提示语 | 管理端 token |
| POST | `/admin/auth/logout` | 无 | 提示语 | 管理端 token |
| GET | `/admin/employee/{id}` | 路径参数 `id` | 指定员工账号（`password` 已置空） | 管理端 token |
| POST | `/employee/status/{status}` | `{"ids":[...]}` | 实际更新人数 | 管理端 token |

受保护接口在请求头携带：`Authorization: Bearer <token>`。
旧路径 `/user/sendMsg`、`/user/login`、`/employee/login` 保留为兼容别名，返回同样的统一 Result。

`/admin/employee/{id}` 复用 `EmployeeService.getById()`，返回前将 `password` 置空；
不带令牌访问会被 `AuthInterceptor` 直接拦截，返回 `code=4001`。

---

## 四、17 条测试请求

`docs/api-tests.http` 已按编号写好 17 条可直接运行的请求（IntelliJ HTTP Client），
第 1 / 5 / 12 条会自动保存验证码和 token。覆盖：

| 编号 | 场景 | 期望 code |
| --- | --- | --- |
| 1 | 用户端发码成功并回显 | 200 |
| 2 / 3 | 手机号为空 / 格式错误 | 400 / 4001 |
| 4 | 60 秒内重复发码 | 4001 |
| 5 | 验证码登录（自动注册） | 200 |
| 6 / 7 / 8 | 验证码为空 / 格式错 / 验证码错 | 400 / 4001 / 4001 |
| 9 / 10 | 未带 token / 带 token 访问 current | 4001 / 200 |
| 11 | 用户 token 访问管理端接口 | 4001 |
| 12 | 管理端登录成功 | 200 |
| 13 / 14 | 用户名为空 / 密码错误 | 400 / 4001 |
| 15 | 管理端 token 获取员工 | 200 |
| 16 / 17 | 新密码复杂性不足 / 原密码为空 | 4001 / 400 |

也可用 curl，例如：

```bat
curl -X POST http://localhost:8080/user/auth/sendCode -H "Content-Type: application/json" -d "{\"phone\":\"13800001111\"}"
curl -X POST http://localhost:8080/user/auth/login -H "Content-Type: application/json" -d "{\"phone\":\"13800001111\",\"code\":\"123456\"}"
curl http://localhost:8080/user/auth/current -H "Authorization: Bearer 粘贴上一步返回的token"
```

---

## 五、关键实现

| 文件 | 作用 |
| --- | --- |
| `common/Result.java`、`ResultCode.java` | 统一 `code/msg/data`；全局只允许 200 / 400 / 4001 |
| `common/BusinessException.java` | 业务异常携带 code，默认 4001 |
| `common/GlobalExceptionHandler.java` | 业务异常、参数校验（`@NotBlank`→400，`@Pattern`→4001）、唯一键冲突、兜底异常统一翻译为 Result |
| `common/JwtTokenProvider.java` | **JWT 双密钥**：用户端用 `user-secret`，管理端用 `admin-secret`，并校验 role，token 无法跨端冒用 |
| `common/LoginContext.java`、`LoginIdentity.java` | ThreadLocal 保存当前请求身份，`requireId()` 供 Controller / Service 使用，`afterCompletion` 清理 |
| `interceptor/AuthInterceptor.java` | 白名单放行静态资源和登录接口；按路径选密钥验签；未登录返回 4001 |
| `config/PasswordConfig.java` | BCryptPasswordEncoder（strength=10）；登录用 `matches`，改密用 `encode` |
| `config/JwtProperties.java` | `reggie.jwt.*` 配置：双密钥与有效期 |
| `controller/UserAuthController.java` | 手机号 + 验证码登录、首次登录自动注册、演示模式回显验证码 |
| `controller/AdminAuthController.java` | 管理端登录、当前员工、修改密码、退出 |
| `service/UserVerificationService.java` | 六位 `SecureRandom` 验证码，按手机号存储，5 分钟有效 / 60 秒重发 / 一次性使用 |
| `service/impl/EmployeeServiceImpl.java` | BCrypt 校验、15 分钟内失败 5 次锁定 15 分钟；`updateStatusBatch()` 批量启停并打印账号明细 |
| `controller/EmployeeController.java` | `POST /employee/status/{status}` 批量启停员工（0 停用 / 1 启用） |
| `dto/BatchStatusRequest.java` | 批量启停请求体，`ids` 用 `@NotEmpty` 校验（空 → 400） |
| `backend/page/employee/employee.html` | 员工列表增加全选复选框与批量启用/停用按钮，停用前二次确认 |
| `filter/LoginCheckFilter.java` | 已废弃保留，不再注册为 Filter |

### 批量启用/停用员工

管理端员工查询页支持勾选（含全选）后批量启停：调用 `POST /employee/status/{status}`，
`status=0` 停用、`status=1` 启用，请求体为 `{"ids":[1,2,3]}`。 ids 为空返回 400，
status 非法或 id 不存在返回 4001。更新前先 `listByIds` 查出目标账号，更新后在 IDEA 控制台打印
`批量停用员工成功，共 N 人：用户名(姓名, id=…)`，便于确认被操作的账号；需要恢复时全选后点“批量启用”。

> 已将 `application.yml` 的 MyBatis `log-impl` 改为 `Slf4jImpl`，SQL 明细默认不再打印到控制台，
> 避免刷屏把上面的业务日志顶掉（原 `StdOutImpl` 会逐行打印 SQL）。本项目仅有 `application.yml`，
> 不存在报告中提到的 `application-h2.yml`。

配置项（`application.yml`）：

```yaml
reggie:
  demo:
    enabled: true          # 演示模式回显验证码，生产环境改为 false
  login:
    code-ttl-seconds: 300  # 验证码有效期
    code-send-interval-seconds: 60
  jwt:
    user-secret: "reggie-user-secret-2026-classroom-demo-key"
    admin-secret: "reggie-admin-secret-2026-classroom-demo-key"
    expire-seconds: 43200
```

演示“验证码过期 / 重发间隔”可临时改小参数：

```bat
java -Dfile.encoding=UTF-8 -jar target/reggie_take_out-1.0-SNAPSHOT.jar --reggie.login.code-ttl-seconds=2 --reggie.login.code-send-interval-seconds=2
```

---

## 六、常见问题

| 问题 | 处理 |
| --- | --- |
| 接口返回 `code=400` | 检查必填字段是否为空或请求体缺失 |
| 接口返回 `code=4001` | 看 `msg`：格式错、验证码错、密码错、未登录或系统异常都归这里 |
| 提示“登录状态无效，请重新登录” | token 过期或跨端使用（用户 token 不能访问 `/admin/**`），重新登录 |
| 账号被锁定 | 等待 15 分钟，或执行 `UPDATE employee SET failed_attempts=0, first_fail_time=NULL, lock_until=NULL WHERE username='test01';` |
| 升级脚本报字段已存在 | 脚本已执行过，跳过即可 |
| 改密后登录失败 | 改密需使用新密码；密码须 6～20 位且同时包含字母和数字 |
| JWT 启动报错密钥长度不足 | `user-secret` / `admin-secret` 均不得少于 32 字节 |
| 8080 端口占用 | 改 `application.yml` 的 `server.port`，或结束占用进程 |

生产环境提示：关闭演示回显、替换两把 JWT 密钥为随机强密钥、验证码改用短信/Redis 存储、
密码修改接口建议要求原 token 失效（前端收到 200 后删除本地 token 重新登录）。
