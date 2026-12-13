# 成员 D · 图书模块设计与验收

## 需求与计算模型

`LibraryOperations.borrow(BorrowRequest)` 接收借阅者标识、身份和图书编号，返回包含借阅者标识、图书编号和借期的 `BorrowRecord`。`returnBook(String)` 通过图书编号归还，成功时无返回值。仓储按图书编号保存图书对象，借阅记录按保存顺序追加，归还时保留已有记录。

| 输入与当前状态 | 计算结果 | 状态与副作用 |
| --- | --- | --- |
| 学生借阅 `AVAILABLE` 图书 | 14 天 | 转为 `BORROWED`，追加一条记录，发布一次成功事件 |
| 教师借阅 `AVAILABLE` 图书 | 30 天 | 转为 `BORROWED`，追加一条记录，发布一次成功事件 |
| 借阅 `BORROWED` 或 `MAINTENANCE` 图书 | `BookStateException` | 在路由借期策略前拒绝。状态、记录、审计和通知计数均保持原样 |
| 借阅请求或身份为 null，借阅者标识或图书编号缺失或全空白 | `IllegalArgumentException` | 在查书前拒绝 |
| 归还时图书编号缺失或全空白 | `IllegalArgumentException` | 在查书前拒绝 |
| 有效编号找不到图书 | `BookNotFoundException` | 结束操作，无状态转换或成功事件 |
| 归还 `BORROWED` 图书 | 归还成功 | 转为 `AVAILABLE`，可再次借阅。记录、审计和通知计数保持原样 |
| 归还 `AVAILABLE` 或 `MAINTENANCE` 图书 | `BookStateException` | 保持原状态 |
| 借出及存档后，短信客户端返回 `false` | `NoticeSendException` | 调用方收到异常，保留 `BORROWED`、一条记录和一次审计 |

借阅流程通过 `Book` 和 `BorrowPolicyRouter` 使用成员 C 的状态与借期规则。B03 由 `LibraryServiceTest.borrowsForStudentAndTeacher` 核对借期、状态和记录。B04 由 `rejectsUnavailableBooksBeforeRouting` 核对两种拒绝状态及副作用。X12 由 `preservesBorrowWhenSmsFails` 核对短信失败时已经生效的借阅和审计。

## 对象协作与执行路径

`LibraryAssembly.createContext` 显式注册图书仓储、记录存储、策略及路由、事件发布器、监听器、通知实现和图书服务为 singleton。启动后先取得并登记 `AuditListener`，再登记 `NoticeListener`。装配返回空图书仓储，由调用方加入图书。演示使用 `BK-001`，从容器按 `LibraryOperations` 获取服务。

经业务接口调用标注 `@Monitored` 的 `LibraryService.borrow` 后，`AbstractBorrowWorkflow.executeBorrow` 依次校验请求、查书、检查状态、路由并计算借期、借出图书和保存记录。保存完成后，`LibraryService.afterBorrow` 将成功事件交给 `SynchronousBorrowEventPublisher`。发布器按登记顺序在当前调用栈执行监听器。审计保存事件，通知监听器将 `借阅成功:<bookId>:<loanDays>` 发送给借阅者。归还走 `LibraryService.returnBook`，查书后调用 `Book.giveBack()`。

状态检查异常直接结束借阅。短信发送失败发生在保存和审计之后，发布器把异常传回调用者，停止本次后续监听器。两条路径可分别通过记录数、审计次数和传播给调用方的异常区分。

## 设计模式与业务决策

| 编号及设计 | 实际职责与执行证据 | 直接替代方案与取舍 |
| --- | --- | --- |
| P09 模板方法 | `executeBorrow` 固定借阅步骤及保存时机。`LibraryService` 覆写 `afterBorrow` 发布事件。B03、B06 核对状态、记录和事件。 | 单一服务方法更容易顺序阅读。模板把发布步骤设为扩展点，代价是需要在基类和子类之间追踪调用。 |
| P10 观察者 | `SynchronousBorrowEventPublisher.publish` 执行独立的审计和通知监听器。T16 验证它们各执行一次，X12 验证审计和通知的先后。 | 服务直接调用两者更容易看出顺序，但每次调整借阅后的响应都需要改服务。采用观察者后，登记顺序和异常传播需要单独验证。 |
| P11 适配器 | `SmsNoticeAdapter.send` 将收件人和消息原样交给 `LegacySmsClient.pushText`，把 `false` 映射为通知异常。T17、L08 验证参数、调用次数和失败映射。 | 监听器可以直接调用旧客户端，但会同时承担渠道选择和第三方返回值处理。适配器增加一层调用，把这些差异放在通知边界。 |

**业务决策。** 在 `LibraryAssembly` 中选择渠道。邮件配置把 `EmailNoticeSender` 注册为 `noticeSender`。短信配置把 `SmsNoticeAdapter` 注册为 `noticeSender`，并额外注册旧客户端。两个独立容器复用同一个借阅流程和通知监听器。添加渠道所需的生产改动集中在发送器实现和装配，代价是每种渠道需要一套装配验证。

## 验收与交接

| 测试类 | 用例编号 |
| --- | --- |
| `LibraryServiceTest` | T15、T16、B03、B04、B06、X12、X15 |
| `SmsNoticeAdapterTest` | T17、L08 |

集成用例 T18、B07、L01–L07 由 E 在容器、代理、图书状态和借期策略合入后运行。本人单测使用测试替身核对业务流程，E 用真实组件复核端到端行为。

联测从 `LibraryAssembly.createContext(channel, traceSink)` 取得容器，通过 `ctx.getBean(BookRepository.class).save(new Book(id, status))` 加入夹具。调用 `LibraryOperations` 后，从 `BorrowRecordStore.findAll()`、`AuditListener.getEvents()` 读取记录和审计快照，并按渠道通过 `EmailNoticeSender.getDeliveries()` 或 `LegacySmsClient.getDeliveries()` 核对发送参数。

成员 E 在 `demo-library/pom.xml` 的依赖清单中增加以下测试依赖。版本由父 POM 管理。

```xml
<dependency>
  <groupId>org.mockito</groupId>
  <artifactId>mockito-core</artifactId>
  <scope>test</scope>
</dependency>
```

从 Maven 根目录执行本人单测。

```powershell
mvn -pl demo-library -am "-Dtest=LibraryServiceTest,SmsNoticeAdapterTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

2026 年 12 月 4 日使用 Temurin JDK 21.0.13.1+2、Maven 3.10.0、JUnit 5.11.4 和 Mockito 5.14.2 验证。隔离副本使用上面的模块依赖声明，以 Maven 离线模式运行。受当前 Windows 沙箱的动态加载限制，通过 Surefire 的 `argLine` 以 `-javaagent` 方式加载 Mockito。

| 命令 | 实际执行结果 |
| --- | --- |
| 上述成员 D 单测命令 | `LibraryServiceTest` 7 项，`SmsNoticeAdapterTest` 2 项。共 9 项通过，失败、错误、跳过均为 0。 |
| `mvn clean verify` | 成员 D 单测 9 项，加上 `BaselineContractTest` 4 项。共 13 项通过，失败、错误、跳过均为 0。 |

本地验证日志位于 `target/member-d-verification/snapshot-20261204115904142/`，文件名为 `focused.log` 和 `verify.log`。

## 贡献记录与设计体会

成员 D 的交付包含借还用例、内存仓储、同步事件、审计和通知、短信适配、图书装配、两组单测及本报告。小组统稿时按实际完成情况填写贡献率。

这部分实现把图书状态拒绝和通知失败放在不同的执行节点。测试要核对异常发生时业务已经走到哪一步，否则只检查异常类型会漏掉提前发送、重复记录或错误回滚。使用 Coding Agent 辅助实现与核对，验证时以共享接口、实际调用顺序和 JUnit 断言为依据。
