# MiniSpring

MiniSpring 是《软件开发框架与设计模式实践》的课程项目。项目用 Java 实现了一个轻量级 IoC/AOP 容器，并用场地登记和图书借阅两个内存应用验证依赖注入、代理和业务流程。

## 主要实现

| 模块 | 功能 |
| --- | --- |
| `minispring-core` | 支持显式注册和 `@Component` 目录扫描，按名称或接口查找 Bean；首次获取时进行构造器注入，支持 `@Qualifier`、单例与原型作用域、`@Init` 和 `@Destroy`。能报告循环依赖，并统计外部获取的成功与失败次数。 |
| `minispring-core`（AOP） | 通过 JDK 接口代理增强 `@Monitored` 方法。日志和计时拦截器按顺序执行；目标抛出运行时异常时仍记录耗时和退出事件，并原样传播异常。 |
| `demo-venue` | 登记场地、保存内存记录、返回回执，并把回执内容通过模拟邮件发送给申请人。`VenueDemo` 是演示入口。 |
| `demo-library` | 支持借书和归还。学生借期 14 天、教师 30 天；图书状态决定能否借还。成功借阅保存记录并触发审计和通知，可切换模拟邮件或短信。`LibraryDemo` 是演示入口。 |
| `minispring-tests` | 使用真实容器和业务装配测试依赖注入、扫描、代理、场地登记和图书借阅。 |

项目使用内存仓储和模拟通知，不需要数据库、外部邮件或短信服务。两套业务演示用显式注册装配，组件扫描作为课程选做功能单独验证。

## 项目结构

```text
MiniSpring/
├── pom.xml                # Maven 父工程与统一依赖版本
├── minispring-core/       # IoC、AOP 框架
├── demo-venue/            # 场地登记应用
├── demo-library/          # 图书借阅应用
└── minispring-tests/      # 基线契约与跨模块集成测试
```

两个 demo 均依赖 `minispring-core` 的公开 API，互不依赖；核心不依赖业务模块或现成的 IoC/AOP 框架。`minispring-tests` 通过 test 作用域依赖以上三个模块。

## 构建与测试

环境要求为 **JDK 21、Maven 3.9.x**。配置 `JAVA_HOME` 指向 JDK 21，并确保 Java 和 Maven 命令可从终端访问。从仓库根目录执行：

```shell
java -version
mvn -version
mvn clean verify
```

首次构建需要访问 Maven 仓库以下载依赖；已有完整本地缓存时也可以使用 `mvn -o clean verify` 离线构建。无需手动部署其他服务。

JDK 21 全量验收执行 **83 次 JUnit 5 测试**，全部通过，失败、错误、跳过均为 **0**。

| 模块 | 通过数 | 验证重点 |
| --- | ---: | --- |
| `minispring-core` | 37 | 注册与扫描、构造器注入、作用域、生命周期、代理与访问统计 |
| `demo-venue` | 2 | 登记、回执及通知失败后的记录保留 |
| `demo-library` | 21 | 图书状态、借期策略、借阅流程及短信适配 |
| `minispring-tests` | 23 | 3 项基线契约检查 + 20 项集成用例，覆盖真实装配和两种通知渠道 |
| **合计** | **83** | **0 失败、0 错误、0 跳过** |

单元测试位于各业务模块及核心模块的 `src/test/java/`，集成测试集中在 `minispring-tests/src/test/java/`，均由 Maven Surefire 执行。各模块的详细结果位于 `target/surefire-reports/`，其中 TXT 为测试类执行摘要，XML 可定位具体测试方法及结果。

Mockito 的 JVM 类数据共享警告，以及纯测试模块的空 JAR 警告，均不影响本项目的全量测试结果。本次全量回归的构建状态、执行次数和逐方法结果见[测试验收记录](Task_E/acceptance.md)和[测试执行清单](Task_E/evidence/test-results.csv)。

## 运行业务演示

先完成上面的 `mvn clean verify`，再在项目根目录运行以下命令。演示使用编译输出目录，不需要额外安装模块或引入运行时第三方依赖。

### Windows（PowerShell）

```powershell
# 场地登记
java -cp "minispring-core/target/classes;demo-venue/target/classes" edu.minispring.venue.VenueDemo

# 图书借阅：模拟邮件通知
java -cp "minispring-core/target/classes;demo-library/target/classes" edu.minispring.library.LibraryDemo EMAIL

# 图书借阅：模拟短信通知
java -cp "minispring-core/target/classes;demo-library/target/classes" edu.minispring.library.LibraryDemo SMS
```

### Linux / macOS

```bash
# 场地登记
java -cp "minispring-core/target/classes:demo-venue/target/classes" edu.minispring.venue.VenueDemo

# 图书借阅：模拟邮件通知
java -cp "minispring-core/target/classes:demo-library/target/classes" edu.minispring.library.LibraryDemo EMAIL

# 图书借阅：模拟短信通知
java -cp "minispring-core/target/classes:demo-library/target/classes" edu.minispring.library.LibraryDemo SMS
```

Windows 类路径使用分号 `;` 分隔（CMD 中也可直接执行上述 java 命令），Linux/macOS 使用冒号 `:` 分隔。`LibraryDemo` 不传参数时默认使用 EMAIL，显式参数应为大写的 `EMAIL` 或 `SMS`。

### 预期结果

场地登记演示将活动 `A-801` 登记到“教学楼 201”，并模拟向负责人小林发送邮件。业务输出如下（另有 AOP 日志）：

```text
场地已登记:A-801:教学楼 201
1
```

图书借阅演示中，学生 `reader-01` 借阅 `BK-001` 图书，借期为 14 天。邮件渠道输出：

```text
借阅记录：BorrowRecord[readerId=reader-01, bookId=BK-001, loanDays=14]
图书状态：BORROWED
EMAIL 通知记录：[Delivery[recipient=reader-01, message=借阅成功:BK-001:14]]
```

使用 SMS 参数时，借阅结果和图书状态不变，通知记录的渠道标识变为 `SMS`，实际由 `SmsNoticeAdapter` 转发到模拟短信客户端。

两套演示的受监控业务调用都会输出 `log-enter → timer-start → elapsedNanos=… → timer-end → log-exit` 对应的日志，具体时间和耗时因运行环境而异。教师借期、拒绝非法借阅、归还、代理异常路径和通知失败等场景由自动化测试验证。

## 实现范围与限制

- **容器：**单线程使用；Bean 采用显式注册或编译目录扫描，懒加载，只支持构造器注入、按名称及类型查找、singleton 和 prototype。未实现字段/Setter 注入、集合或配置值注入及循环依赖自动解决。
- **生命周期：**支持自定义 `@Init`、`@Destroy` 回调；容器关闭时按成功初始化的逆序销毁 singleton，不自动销毁 prototype。
- **组件扫描：**支持普通编译目录内的 `@Component` 具体类及子包；不支持 JAR、模块路径、组合注解或自定义类加载器扫描。扫描与显式注册共用工厂和注册表。
- **AOP：**仅使用 JDK 接口代理，增强标注 `@Monitored` 的公开实现方法，支持日志和耗时拦截。不支持类代理、目标对象内部自调用增强、事务或复杂切点；获取增强 Bean 应使用业务接口。
- **统计：**仅统计 Context 的外部 `getBean` 请求，内部递归装配不重复计数。
- **业务：**只使用内存数据与模拟通知；无持久化、并发控制、真实网关、审批与场地冲突处理、登录或网络界面。短信发送失败抛出异常，不回滚已保存的借阅记录与状态。
- **课程选做：**实现选做 B（组件扫描），不实现选做 A（内存命令队列）。

## 小组分工

| 成员 | 负责内容 |
| --- | --- |
| A | 容器入口、Bean 注册与扫描、访问统计、场地容器装配。 |
| B | Bean 工厂、构造器注入、作用域与生命周期；场地登记业务和通知。 |
| C | JDK 代理、日志与计时拦截器；图书状态和借期策略。 |
| D | 图书借还流程、仓储、事件与监听器、邮件与短信通知及图书应用装配。 |
| E | Maven 构建配置、跨模块集成测试、全量验收与提交材料总审。 |

## 项目文档

- [课程任务说明](task.md)
- [接口与验收规范](分工和接口文档/接口与规范.md)
- [成员分工](分工和接口文档/分工.md)
- [并行开发说明](开发说明/并行开发说明.md)
- [测试验收记录](Task_E/acceptance.md)
- [设计模式验收记录](Task_E/design-acceptance.md)
