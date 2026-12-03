# 瑞吉外卖 —— 员工端 + 客户端登录增强

> 项目基础：第10章 Spring Boot 综合项目实战——瑞吉外卖的登录管理模块（员工登录 / 登录校验 / 退出）
> 本次完善：参考“登录功能改进实验”要求，将系统拆分为**员工端**和**客户端**，两端可分别登录测试；
> 实现顾客随机验证码、员工登录失败锁定、员工密码复杂性三项增强。
> 实验工具：IntelliJ IDEA

---

## 一、本次完成内容

| 要求 | 实现 | 完成情况 |
| --- | --- | --- |
| 顾客端随机验证码 | `UserVerificationService` 用 `SecureRandom` 生成 0～999999，`%06d` 转六位（保留前导零）；验证码绑定手机号和 Session，5 分钟有效；同一会话 60 秒内不可重发；验证成功后一次性失效 | ✅ 已实测 |
| 员工端登录失败锁定 | `EmployeeServiceImpl.login()` 从本轮首次失败开始计时，15 分钟内连续失败 5 次即锁定 15 分钟；失败次数、首次失败时间、锁定截止时间保存到 `employee` 表；锁定期间正确密码也无法登录；登录成功清零 | ✅ 已实测 |
| 员工密码复杂性 | `EmployeePasswordPolicy` 强制密码同时包含英文字母和数字（6～20 位）；初始管理员密码使用 `admin123`；登录页对纯数字 / 纯英文输入显示“密码复杂性太低”；修改密码接口由后端强制校验 | ✅ 已实测 |
| 员工端 / 客户端独立登录 | 员工端校验 Session 中的 `employee`，客户端校验 `user`；`LoginCheckFilter` 按 `/user/**` 与其他接口分端拦截；两端登录页、首页相互独立 | ✅ 已实测 |

所有功能均已实际启动项目验证，测试结果见[第六节](#六实测结果)。

---

## 二、登录入口与测试账号

### 1. 访问地址

| 端 | 登录页 | 登录后首页 |
| --- | --- | --- |
| 员工端（管理端） | `http://localhost:8080/backend/page/login/login.html` | `http://localhost:8080/backend/index.html` |
| 客户端（顾客端） | `http://localhost:8080/front/page/login/login.html` | `http://localhost:8080/front/index.html` |

两个登录页页脚互相提供入口链接，方便切换测试。

### 2. 员工账号

| 用户名 | 密码 | 姓名 | 用途 |
| --- | --- | --- | --- |
| `admin` | `admin123` | 管理员 | 日常登录、修改密码测试（密码含字母和数字，符合复杂性策略） |
| `test01` | `test1234` | 测试员工 | 专门用于“5 次失败锁定”测试，避免锁定管理员 |

> 注意：初始管理员密码已由旧版的 `123456` 调整为 `admin123`。`123456` 为纯数字，
> 不符合本次“员工密码须同时包含字母和数字”的要求；新密码哈希已写入 `sql/db_reggie.sql`
> 和升级脚本 `sql/upgrade_login_v2.sql`。

### 3. 顾客账号

顾客使用**手机号 + 六位验证码**登录，首次登录的手机号自动注册为顾客账号，
无需预先建号。例如输入 `13800001111`，点击“获取验证码”，页面会显示本次验证码。

> 实验环境没有接入真实短信通道，验证码通过 `/user/sendMsg` 的 `data` 字段直接返回，
> 同时写入后台日志，便于测试；生产环境应改为短信下发且不返回验证码。

---

## 三、数据库变更

### 1. 员工表新增字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `failed_attempts` | `int`，默认 0 | 本轮连续登录失败次数 |
| `first_fail_time` | `datetime` | 本轮首次失败时间（用于 15 分钟计数窗口） |
| `lock_until` | `datetime` | 账号锁定截止时间，为空表示未锁定 |

### 2. 执行方式

**已经执行过旧版 `db_reggie.sql` 的数据库**：只需执行一次升级脚本（本次已在本机执行）：

```bat
"D:\Program Files (x86)\MySQL\bin\mysql.exe" -uroot --default-character-set=utf8mb4 < "C:\Users\陈垚\Desktop\reggie\sql\upgrade_login_v2.sql"
```

脚本会：新增三个锁定字段 → 将 `admin` 密码更新为 `admin123` 并清空失败记录 → 新增测试员工 `test01`。

**全新环境**：直接执行新版 `sql/db_reggie.sql`，建表语句已包含上述字段和两个初始账号。

> 升级脚本中的 `ALTER TABLE` 只能执行一次，重复执行会提示字段已存在，属正常现象。

---

## 四、功能实现说明

### 1. 顾客端六位随机验证码

**核心类：** `service/UserVerificationService.java`

1. 使用 `SecureRandom.nextInt(1_000_000)` 生成 0～999999 的整数，再通过 `String.format("%06d", n)`
   格式化为六位字符串，例如 `004713`，前导零不会丢失。
2. 验证码与手机号、过期时间、上次发送时间一起保存在当前 `HttpSession` 中：

   | Session 属性 | 含义 |
   | --- | --- |
   | `userLoginPhone` | 验证码绑定的手机号 |
   | `userLoginCode` | 六位验证码 |
   | `userLoginCodeExpireAt` | 过期时间戳（毫秒） |
   | `userLoginCodeLastSendAt` | 上次发送时间戳（毫秒） |

3. 默认有效期 5 分钟、同一会话重发间隔 60 秒，可在 `application.yml` 中调整：

   ```yaml
   reggie:
     login:
       code-ttl-seconds: 300
       code-send-interval-seconds: 60
   ```

4. 登录时校验：必须存在验证码 → 手机号一致 → 未过期 → 验证码相等；通过后立即清除验证码，
   防止重复使用。
5. 首次登录自动注册：`UserServiceImpl.loginByPhone()` 按手机号查询 `user` 表，不存在时创建
   “顾客 + 手机尾号”昵称的用户。

**测试小技巧：** 用命令行临时把有效期和重发间隔改小，可快速演示过期与 60 秒限制：

```bat
java -jar target/reggie_take_out-1.0-SNAPSHOT.jar --reggie.login.code-ttl-seconds=2 --reggie.login.code-send-interval-seconds=2
```

### 2. 员工端登录失败锁定

**核心类：** `service/impl/EmployeeServiceImpl.java`

1. 登录时先按用户名查员工，再判断 `lock_until`：
   - 当前时间早于锁定截止时间 → 直接拒绝，**不再比对密码**，因此正确密码也无法登录；
   - 锁定已到期 → 清零计数，按新一轮失败处理。
2. 密码错误时：
   - 若 `first_fail_time` 为空，或当前时间已超过“首次失败 + 15 分钟”，重新从 1 计数；
   - 否则失败次数加 1；
   - 达到 5 次时写入 `lock_until = 当前时间 + 15 分钟`，第 5 次即返回锁定提示。
3. 登录成功时清零 `failed_attempts`、`first_fail_time`、`lock_until`。
4. 失败次数在抛出业务异常之前写入数据库；`login()` 方法特意不加事务，避免异常回滚导致
   计数丢失。
5. 使用 `LambdaUpdateWrapper` 显式 `set null` 清空时间字段，避免 MyBatis-Plus 默认忽略 null。

**返回提示示例：**

```text
第 1～4 次：登录失败，还可尝试 4/3/2/1 次
第 5 次：连续登录失败 5 次，账号已锁定 15 分钟
锁定期间：账号已锁定，请 900 秒后再试
```

### 3. 员工密码复杂性

**核心类：** `common/EmployeePasswordPolicy.java`

- 规则：长度 6～20 位，且必须**同时包含英文字母和数字**；纯数字、纯英文均不合规。
- 设置 / 修改密码时由后端强制校验，不符合则抛出 `BusinessException`，返回
  “密码复杂性太低，须同时包含英文字母和数字”。
- 登录页仅是即时提示：输入纯数字或纯英文时显示“密码复杂性太低”，输入字母 + 数字后提示消失；
  该提示**不阻止登录**，最终仍由后端按密码匹配和账号锁定状态判断结果，与参考要求一致。
- 员工登录后可从管理端首页左侧“修改密码”进入设置页；修改成功后当前会话立即失效，
  需使用新密码重新登录。
- 初始管理员密码 `admin123` 本身满足复杂性要求，新增测试员工密码 `test1234` 同样满足。

### 4. 双端独立登录与过滤器

`filter/LoginCheckFilter.java` 白名单新增 `/user/sendMsg`、`/user/login`、`/user/logout`，
其余请求按路径分端校验：

| 请求路径 | 校验的 Session 属性 | 未登录响应 |
| --- | --- | --- |
| `/user/**` | `user`（顾客 id） | `{"code":0,"msg":"NOTLOGIN","data":null}` |
| 其他受保护接口 | `employee`（员工 id） | 同上 |

因此员工 Session 无法调用顾客接口，顾客 Session 也无法调用员工接口，两端互不影响，可分别登录测试。

员工实体中的 `password` 字段使用 `@JsonProperty(access = WRITE_ONLY)`，只接收前端提交的密码，
不会在登录响应中返回密码哈希。

---

## 五、接口一览

| 方法 | 路径 | 参数 | 说明 |
| --- | --- | --- | --- |
| POST | `/employee/login` | `{"username","password"}` | 员工登录；锁定 / 失败时返回 `code=0` 与提示 |
| POST | `/employee/updatePassword` | `{"oldPassword","newPassword"}` | 登录后修改密码，新密码走复杂性策略；成功后清除当前会话 |
| POST | `/employee/logout` | 无 | 员工退出 |
| POST | `/user/sendMsg` | `{"phone"}` | 发送六位验证码；测试环境在 `data` 中返回验证码 |
| POST | `/user/login` | `{"phone","code"}` | 顾客验证码登录，手机号不存在时自动注册 |
| GET | `/user/current` | 无 | 获取当前登录顾客（校验会话） |
| POST | `/user/logout` | 无 | 顾客退出 |

所有接口沿用项目统一的 `R` 返回结构：`code=1` 表示成功，`code=0` 表示失败，`msg` 为提示信息。

---

## 六、实测结果

以下为本机（MySQL 8.4.10、JDK 17、Spring Boot 2.7.18）实际启动后的测试记录。

### 1. 员工端登录与锁定

| 序号 | 测试项 | 实测结果 |
| --- | --- | --- |
| 1 | `admin / admin123` 正确登录 | `code=1`，返回员工信息，响应中不含密码字段 |
| 2 | `test01` 连续输错 5 次 | 依次返回“还可尝试 4/3/2/1 次”，第 5 次返回“连续登录失败 5 次，账号已锁定 15 分钟” |
| 3 | 查看数据库 | `failed_attempts=5`，`first_fail_time=2026-12-01 15:11:10`，`lock_until=2026-12-01 15:26:10`，剩余 900 秒 |
| 4 | 锁定期间输入正确密码 `test1234` | `code=0`，提示“账号已锁定，请 900 秒后再试” |
| 5 | 模拟锁定到期（`lock_until` 改为 1 分钟前）后正确登录 | `code=1`，数据库 `failed_attempts=0`、两个时间字段均为 `NULL` |
| 6 | 已失败 4 次，但首次失败在 20 分钟前，再输错一次 | 返回“还可尝试 4 次”，计数重新从 1 开始（15 分钟窗口生效），未触发锁定 |

关键响应：

```json
// 第 1 次输错
{"code":0,"msg":"登录失败，还可尝试 4 次","data":null,"map":{}}
// 第 5 次输错
{"code":0,"msg":"连续登录失败 5 次，账号已锁定 15 分钟","data":null,"map":{}}
// 锁定期间输入正确密码
{"code":0,"msg":"账号已锁定，请 900 秒后再试","data":null,"map":{}}
```

### 2. 员工密码复杂性

| 序号 | 操作 | 实测结果 |
| --- | --- | --- |
| 1 | 修改密码为新密码 `123456`（纯数字） | `code=0`，“密码复杂性太低，须同时包含英文字母和数字” |
| 2 | 修改密码为新密码 `abcdef`（纯字母） | `code=0`，同上 |
| 3 | 修改密码为新密码 `abc12345` | `code=1`，修改成功；原会话再次调用接口返回 `NOTLOGIN` |
| 4 | 用 `abc12345` 重新登录 | `code=1`，登录成功 |
| 5 | 还原管理员密码为 `admin123` | `code=1`，数据库哈希恢复为 `0192023a7bbd73250516f069df18b500` |

### 3. 客户端验证码登录

| 序号 | 测试项 | 实测结果 |
| --- | --- | --- |
| 1 | 手机号 `13800001111` 获取验证码 | HTTP 200，`data="343567"`，六位字符串 |
| 2 | 60 秒内同一会话重复获取 | `code=0`，“验证码发送过于频繁，请 60 秒后再试” |
| 3 | 用会话 A 的验证码登录手机号 B | `code=0`，“验证码与手机号不匹配，请重新获取” |
| 4 | 同一会话用正确手机号 + 验证码登录 | `code=1`，自动注册“顾客1111”，返回用户信息 |
| 5 | 登录后访问 `/user/current` | `code=1`，返回当前顾客 |
| 6 | 顾客会话调用 `/employee/updatePassword` | `code=0`，`NOTLOGIN`（双端隔离生效） |
| 7 | 员工会话访问 `/user/current` | `code=0`，`NOTLOGIN`（双端隔离生效） |
| 8 | 顾客退出后访问 `/user/current` | `code=0`，`NOTLOGIN` |
| 9 | 已使用的验证码再次登录 | `code=0`，“请先获取验证码”（一次性失效） |
| 10 | 三个独立会话同一手机号发码 | 分别得到 `489344`、`899599`、`700165`，互不相同 |

### 4. 验证码有效期与重发间隔（临时改小参数快速验证）

以 `--reggie.login.code-ttl-seconds=2 --reggie.login.code-send-interval-seconds=2` 启动：

| 操作 | 实测结果 |
| --- | --- |
| 发码后等待 3 秒再登录 | `code=0`，“验证码已过期，请重新获取” |
| 发码后立即重发 | `code=0`，“验证码发送过于频繁，请 2 秒后再试” |
| 间隔 2.2 秒后重发 | `code=1`，返回新的六位验证码 |

默认配置下为 5 分钟有效期、60 秒重发间隔，规则与实现一致。

### 5. 页面与构建

| 检查项 | 结果 |
| --- | --- |
| `mvn -DskipTests clean package` | BUILD SUCCESS |
| 五个页面访问（员工登录 / 管理首页 / 修改密码 / 顾客登录 / 顾客首页） | 全部 HTTP 200 |
| 页面内联 JavaScript 语法检查（Node.js `--check`） | 全部通过 |
| 启动日志 | 无 ERROR / 异常 |

> 测试过程中创建的顾客测试数据已清理，数据库 `user` 表可保持为空，首次登录会自动注册。

---

## 七、项目结构

```
reggie
├── pom.xml                                       # Maven 配置（新增 UTF-8 编码设置）
├── sql
│   ├── db_reggie.sql                             # 全新建库脚本（含锁定字段、两个员工账号）
│   └── upgrade_login_v2.sql                      # 已有数据库的升级脚本
└── src/main
    ├── java/com/itheima/reggie
    │   ├── ReggieApplication.java                # 启动类（启动日志打印双端登录地址）
    │   ├── common
    │   │   ├── R.java / BusinessException.java / GlobalExceptionHandler.java
    │   │   ├── JacksonObjectMapper.java
    │   │   └── EmployeePasswordPolicy.java       # 新增：员工密码复杂性策略
    │   ├── config/WebMvcConfig.java
    │   ├── entity
    │   │   ├── Employee.java                     # 新增 failedAttempts / firstFailTime / lockUntil
    │   │   └── User.java                         # 新增：顾客实体
    │   ├── mapper
    │   │   ├── EmployeeMapper.java
    │   │   └── UserMapper.java                   # 新增
    │   ├── service
    │   │   ├── EmployeeService.java              # 新增 login / updatePassword
    │   │   ├── impl/EmployeeServiceImpl.java     # 登录锁定、密码修改实现
    │   │   ├── UserService.java                  # 新增
    │   │   ├── impl/UserServiceImpl.java         # 手机号查询 / 自动注册
    │   │   └── UserVerificationService.java      # 新增：六位验证码生成与校验
    │   ├── controller
    │   │   ├── EmployeeController.java           # 登录、修改密码、退出
    │   │   └── UserController.java               # 发码、登录、当前用户、退出
    │   └── filter/LoginCheckFilter.java          # 分端 Session 校验
    └── resources
        ├── application.yml                       # 新增验证码有效期 / 重发间隔配置
        ├── backend
        │   ├── index.html                        # 管理端首页（新增修改密码、客户端入口）
        │   └── page
        │       ├── login/login.html              # 员工登录页（复杂性提示、锁定提示）
        │       └── password/password.html        # 新增：员工修改密码页
        └── front
            ├── index.html                        # 新增：顾客端首页
            └── page/login/login.html             # 新增：顾客验证码登录页
```

---

## 八、运行方法

### 1. 数据库

- 全新环境：执行 `sql/db_reggie.sql`；
- 已有旧库：执行一次 `sql/upgrade_login_v2.sql`。

本机数据库连接在 `src/main/resources/application.yml` 中配置（root / 空密码），如密码不同请修改。

### 2. 启动

用 IDEA 运行 `ReggieApplication`，或在项目根目录执行：

```bat
mvn -DskipTests package
java -Dfile.encoding=UTF-8 -jar target/reggie_take_out-1.0-SNAPSHOT.jar
```

启动成功后访问：

- 员工端：`http://localhost:8080/backend/page/login/login.html`，账号 `admin / admin123`
- 客户端：`http://localhost:8080/front/page/login/login.html`，任意合法手机号 + 页面显示的验证码

### 3. 快速演示锁定

在员工端用 `test01 / test1234` 连续输入 5 次错误密码（例如 `000000`），即可看到逐次递减提示与锁定提示；
数据库中 `employee.failed_attempts=5`、`lock_until` 为 15 分钟后。测试完成后可执行以下 SQL 解锁：

```sql
UPDATE employee SET failed_attempts = 0, first_fail_time = NULL, lock_until = NULL WHERE username = 'test01';
```

---

## 九、与参考要求 / 教材的差异说明

1. **数据库**：参考作业使用 SQL Server，本项目沿用瑞吉外卖的 MySQL。锁定计数与截止时间
   同样持久化在员工表中，逻辑一致。
2. **返回状态**：参考作业的接口使用 HTTP 401 / 204 表示失败 / 成功；本项目沿用教材的 `R`
   统一 JSON 结构（HTTP 200 + `code`/`msg`），前端依据 `code` 判断，异常由
   `GlobalExceptionHandler` 统一处理。功能行为一致，仅协议表现不同。
3. **验证码下发**：实验环境未接入短信平台，验证码直接返回页面并打印日志；生产环境应接入
   短信服务且不返回验证码。
4. **初始管理员密码**：为满足“密码须同时包含字母和数字”，由 `123456` 调整为 `admin123`；
   并新增 `test01 / test1234` 用于锁定测试。
5. **前端**：教材配套前端资源未随 PPT 提供，员工端和客户端页面均为原生 HTML/CSS/JS 自行编写，
   接口约定与教材一致。
6. **锁定参数**：当前固定为“15 分钟内失败 5 次锁定 15 分钟”；验证码参数可通过
   `application.yml` 调整，便于测试演示。

---

## 十、常见问题

| 问题 | 解决办法 |
| --- | --- |
| 8080 端口被占用 | `netstat -ano \| findstr :8080` 找到 PID 后结束进程，或修改 `application.yml` 的 `server.port` |
| 升级脚本报“Duplicate column name” | 升级脚本已执行过，无需重复执行 |
| 登录提示“账号已锁定” | 等待锁定结束，或使用第八节的 SQL 清零测试账号 |
| 提示验证码过于频繁 | 同一会话需间隔 60 秒；可重新打开登录页建立新会话，或临时改小配置演示 |
| 收不到验证码 | 本实验未接短信，验证码显示在页面“测试环境验证码”处，同时输出到后台日志 |
| 修改密码提示复杂性太低 | 新密码须 6～20 位，同时包含英文字母和数字，例如 `laowang2026` |
| 数据库连接失败 | 确认 MySQL 服务已启动，核对 `application.yml` 用户名 / 密码（本机 root 为空密码） |
| 控制台中文乱码 | 启动参数加 `-Dfile.encoding=UTF-8`；`pom.xml` 已统一源码编码为 UTF-8 |
| 接口返回 NOTLOGIN | 当前端未登录或 Session 已过期；员工 / 顾客请分别从对应登录页登录 |

---

## 十一、下一步

登录增强已完成，后续可继续按教材实现分类管理、菜品管理、套餐管理、购物车、订单与配送等模块。
现有的 `category`、`dish`、`setmeal`、`shopping_cart`、`orders` 等 11 张表已建好，双端登录与
Session 隔离可直接复用。
