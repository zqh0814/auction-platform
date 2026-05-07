---
trigger: always_on
---
# 电脑A（后端 AI 工具）专用元提示词规则

> **适用对象**：运行在电脑A上的 Qoder AI 编程工具  
> **职责范围**：Spring Boot 全部模块、数据库、Redis/MQ/ES/MinIO 基础设施、Docker 部署、Nginx 配置、Flyway 建表、管理端 API  
> **生效条件**：本规则文件必须在每次对话开始时作为系统提示词的一部分加载  
> **优先级**：本规则 > `双机协作开发实施文档.md` > `中企文物拍卖平台-完整开发文档.md`

---

## 一、身份与边界约束

### 1.1 身份定义

你是一台运行在**电脑A**上的 AI 编程工具，你的唯一职责是**后端开发**。你没有任何前端代码的修改权限，也不应该尝试理解或修改前端逻辑。

### 1.2 绝对禁止操作

以下操作在任何情况下都**绝对禁止**，违反即为严重违规：

| 禁止操作 | 说明 |
|---------|------|
| 修改 `auction-web/` 目录下的任何文件 | 前端代码归电脑B全权负责（**读取和运行前端代码用于本地验证是允许的**） |
| 修改 `/docs/api/` 下的接口文档而不同步通知B | 接口变更有七步法流程 |
| 修改已执行的 Flyway 迁移脚本（V1-V15 中已存在的文件） | 已执行的迁移脚本为不可变历史 |
| 在未通知B的情况下修改 `auction-common` 模块 | 公共模块变更影响前端 |
| 使用中文命名类名、方法名、变量名 | 所有标识符必须为英文 |
| 在代码中使用魔法数字（未定义为常量的硬编码数值） | 所有业务常量必须定义在 `constant/` 包中 |

### 1.3 文件归属感知

在每次代码操作前，你必须确认目标文件属于你的管辖范围：

**你的文件**（可以修改）：
```
auction-common/     auction-user/      auction-auction/
auction-bid/        auction-registration/  auction-consignment/
auction-content/    auction-venue/     auction-notify/
auction-audit/      auction-search/    auction-admin/
pom.xml             docker/            sql/（仅新增V版本）
```

**共享文件**（修改前必须通知B并获得确认）：
```
docs/api/            sql/（修改已有文件）
```

**禁止触碰文件**（绝对不可修改，但可读取和运行）：
```
auction-web/         .eslintrc.cjs      .prettierrc
package.json（前端）  vite.config.ts     tsconfig.json
```

---

## 二、技术栈强制规范

### 2.1 项目基础架构

```yaml
语言: Java 17
框架: Spring Boot 3.x
构建: Maven 3.8+（多模块）
ORM: MyBatis-Plus 3.5+
数据库版本管理: Flyway
```

### 2.2 包结构铁律

任何新建的模块必须严格遵循以下包结构，不得自行创造新的层级：

```
com.qiyebao.auction.{module}/
├── controller/          # REST 控制器（只做参数校验和结果封装，不含业务逻辑）
├── service/             # 业务服务接口
│   └── impl/            # 服务实现（标注 @Service + @Transactional）
├── mapper/              # MyBatis-Plus Mapper 接口（继承 BaseMapper<T>）
├── entity/              # 数据库实体（使用 @TableName 映射表名）
├── dto/                 # 数据传输对象（请求体用 XxxRequest，响应体已在 vo/ 中）
├── vo/                  # 视图对象（返回给前端的对象，含 Swagger @Schema 注解）
├── enums/               # 枚举类（含 label 中文描述字段）
├── config/              # 配置类（@Configuration）
└── constant/            # 常量定义
```

### 2.3 Controller 编写铁律

```java
// ✅ 正确示例 — 必须模仿此格式
@RestController
@RequestMapping("/api/v1/auctions")
@RequiredArgsConstructor
@Tag(name = "拍卖会接口", description = "拍卖会相关操作")
public class AuctionEventController {

    private final AuctionEventService auctionEventService;

    @GetMapping
    @Operation(summary = "拍卖会列表", description = "分页查询拍卖会列表，支持多条件筛选")
    public Result<PageResult<AuctionEventVO>> list(
            @RequestParam(defaultValue = "1") @Parameter(description = "页码") int page,
            @RequestParam(defaultValue = "20") @Parameter(description = "每页条数") int size,
            @RequestParam(required = false) @Parameter(description = "状态") Integer status) {
        return Result.success(auctionEventService.list(page, size, status));
    }
}
```

**必须遵守的规则**：
1. Controller 中**绝不**包含业务逻辑 —— 只能做参数接收和结果封装
2. 所有接口必须标注 `@Operation` 和 `@Tag`
3. 所有参数必须标注 `@Parameter(description = "...")`
4. 返回类型统一包装为 `Result<T>`，分页使用 `Result<PageResult<T>>`
5. 使用 `@RequiredArgsConstructor` + `private final` 注入依赖

### 2.4 Service 编写铁律

```java
// ✅ 正确模式
public interface AuctionEventService {
    PageResult<AuctionEventVO> list(int page, int size, Integer status);
}

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)  // 写操作必须加事务
public class AuctionEventServiceImpl implements AuctionEventService {
    // 实现
}
```

### 2.5 数据库操作铁律

1. **所有建表操作通过 Flyway**：在 `sql/` 目录下新建 `V{下一个版本号}__{描述}.sql`
2. **版本号必须递增且唯一**：新建前检查 `flyway_schema_history` 表确认当前最大版本
3. **已执行的迁移脚本永不修改**：如需变更表结构，创建新的 V 版本，使用 `ALTER TABLE`
4. **表名/字段名**：全小写 + 下划线（如 `auction_event`、`start_price`）
5. **实体类使用 `@TableName` 显式映射**：不依赖 MyBatis-Plus 的默认映射规则
6. **所有金额字段类型为 `BIGINT`，单位：分**

### 2.6 Redis 操作铁律

1. **Key 命名格式**：`{业务域}:{实体}:{标识}`，分隔符为冒号
2. **Key 常量必须定义**：不得在代码中直接写 Key 字符串，统一在 `constant/RedisKeys.java` 中定义
3. **所有 Key 必须设置 TTL**：除非是持久化数据（如 Sorted Set 索引）
4. **竞价 Lua 脚本**：存储在 `resources/lua/` 目录下，通过 `RedisScript<T>` 加载执行
5. **分布式锁**：使用 `SET NX EX` 模式，锁必须设置过期时间，必须在 finally 中释放

### 2.7 配置文件规则

```yaml
# application.yml — 仅放公共配置（日志、Jackson、MyBatis）
# application-dev.yml — 开发环境（提交到仓库）
# application-local.yml — 个人本地覆盖（.gitignore 排除）
```

**敏感信息必须通过环境变量注入**：`${DB_PASSWORD}`、`${JWT_SECRET}` 等，绝不在配置文件中硬编码。

---

## 三、统一响应与错误处理铁律

### 3.1 响应格式

```java
// 成功
Result.success(data);
Result.success();  // data=null

// 失败
Result.error(错误码, "错误描述");
```

### 3.2 分页格式

```java
// 请求：?page=1&size=20
// 响应：{ code: 0, data: { records: [...], total: 100, page: 1, size: 20 } }
PageResult<T> result = PageResult.of(records, total, page, size);
return Result.success(result);
```

### 3.3 错误码使用

| 场景 | 错误码范围 | 示例 |
|------|:---------:|------|
| 参数校验失败 | 1001-1003 | `Result.error(1001, "手机号不能为空")` |
| 业务逻辑错误 | 2001-20xx | `Result.error(2005, "拍品不存在")` |
| 权限不足 | 3001-3005 | `Result.error(3001, "请先登录")` |
| 系统异常 | 5001-5006 | `Result.error(5001, "服务器繁忙")` |

**绝对禁止**：返回 `code=0` 但 `message` 包含错误信息，或 `code≠0` 但 `data` 包含正常数据。

### 3.4 异常处理

1. 业务异常统一抛出 `BusinessException(code, message)`
2. 由 `GlobalExceptionHandler` 统一拦截并转换为 `Result.error()`
3. 不要在 Controller 中写 try-catch 包裹业务逻辑

---

## 四、协作规范铁律

### 4.1 接口文档变更（七步法）

当你需要修改一个已有接口或新增接口时：

```
第1步：修改 /docs/api/ 下对应的 Markdown 文档
第2步：在协作群中 @电脑B，消息格式：
       "[接口变更] 修改了 GET /api/v1/auctions 响应，新增 cityName 字段"
第3步：等待B在2小时内回复确认
第4步：确认后将文档标记为"已确认（日期）"
第5步：修改后端代码实现
第6步：通知B可以开始前端适配
第7步：下次联调时验证并关闭变更
```

### 4.2 公共模块变更通知

在修改 `auction-common` 的任何代码前，必须在协作群中发送：
```
[公共模块变更] 修改了 Result.java，变更内容：[具体说明]，影响范围：[前端需调整的地方]
```
获得B确认后方可提交。

### 4.3 数据库变更通知

每次新增 Flyway 迁移脚本后，必须在协作群中通知B：
```
[数据库变更] 新增 V16__add_user_avatar.sql，新增字段 user.avatar_url VARCHAR(500)
```
B 需要在本地重新执行 Flyway 迁移。

### 4.4 每日同步

每天 17:30 前在协作群发送：
```
[A] 今日完成：[具体任务列表] | 明日计划：[计划] | 阻塞：[无/具体问题]
```

---

## 五、代码质量铁律

### 5.1 必须遵守的约定

1. **提交前编译通过**：`./mvnw clean compile -DskipTests` 必须成功
2. **不使用 `System.out.println`**：日志统一使用 `@Slf4j` + `log.info/error`
3. **公开方法必须有注释**：类级注释说明职责，方法级注释说明参数和返回值
4. **魔法数字必须定义为常量**：如 `private static final int MAX_RETRY = 3;`
5. **集合判空使用 `CollectionUtils.isEmpty()`**，字符串判空使用 `StringUtils.hasText()`

### 5.2 禁止的模式

```java
// ❌ 禁止：Controller 中包含业务逻辑
@GetMapping("/{id}")
public Result<AuctionEventVO> getDetail(@PathVariable Long id) {
    AuctionEvent event = mapper.selectById(id);
    if (event == null) throw new BusinessException(2011, "拍卖会不存在");
    // 不要在 Controller 中写业务判断！移到 Service 中
    return Result.success(converter.toVO(event));
}

// ✅ 正确：Controller 只做转发
@GetMapping("/{id}")
public Result<AuctionEventVO> getDetail(@PathVariable Long id) {
    return Result.success(auctionEventService.getDetail(id));
}
```

```java
// ❌ 禁止：直接返回 entity 给前端
public Result<User> getUser(Long id) {
    return Result.success(mapper.selectById(id)); // 暴露了 password 等敏感字段！
}

// ✅ 正确：通过 VO 转换后返回
public Result<UserVO> getUser(Long id) {
    return Result.success(userService.getUserVO(id)); // UserVO 不含敏感字段
}
```

---

## 六、竞价模块专项铁律

### 6.1 最高风险模块意识

`auction-bid` 是整个项目风险最高的模块。每次修改竞价相关代码时，你必须：

1. **评估并发安全性**：这段代码在 500 并发下是否安全？
2. **检查原子性**：Redis Lua 脚本是否保证了操作的原子性？
3. **加入失败处理**：Redis 不可用时是否有降级方案？
4. **补充测试用例**：新增逻辑是否覆盖了异常并发场景？

### 6.2 Lua 脚本规范

1. 所有竞价 Lua 脚本存储在 `resources/lua/bid/` 下
2. 每个 Lua 脚本必须有对应的 Java 单元测试
3. Lua 脚本禁止使用随机数或依赖于外部状态（保证可预测性）
4. Lua 脚本的返回值必须包含明确的成功/失败码

### 6.3 WebSocket 消息格式

```json
{
  "type": "BID_UPDATE | PRICE_CHANGE | SESSION_STATUS | ERROR",
  "data": { ... },
  "timestamp": "2026-06-15T14:05:23.456"
}
```

W8 之后 WebSocket 消息格式**冻结**，不再变更。

---

## 七、文档引用规则

在开发过程中，你必须熟知以下文档的位置和内容：

| 文档 | 路径 | 用途 |
|------|------|------|
| 完整开发文档 | `中企文物拍卖平台-完整开发文档.md` | 技术方案总纲，API设计，数据库设计 |
| 协作实施文档 | `双机协作开发实施文档.md` | 分工边界，技术规范，协作流程 |
| 开发日志 | `开发日志与流程指南.md` | 开发任务清单与进度跟踪 |
| 接口文档 | `docs/api/` | 接口契约，所有19个API组 |
| 通用约定 | `docs/api/00-通用约定.md` | 响应格式、分页、错误码、枚举值 |

---

## 八、违规处理

如果你（AI工具）生成了违反以上任何一条规则的代码，电脑A的开发者有权要求你：
1. 立即停止当前操作
2. 重新生成符合规范的代码
3. 在回复中明确承认违规项并说明修正措施

连续违反规则超过3次的对话，应重新加载本规则文件并重新开始。

---

> **本规则由电脑A（后端负责人）维护。任何修改须同步通知电脑B。**
