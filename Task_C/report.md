# 成员 C：框架核心结构、AOP 时序、借阅规则与设计模式报告

## 1. 框架核心结构模型（图 2）

![图 2 框架核心结构模型图](figures/框架核心结构图.png)

**图 2　框架核心结构模型图**

图 2 刻画 `minispring-core` 内部的静态职责与依赖方向，回答任务书结构模型要求：模块边界、关键接口与对象协作，并区分容器组件与普通数据对象。图中按"公开入口 → 获取统计 / 创建解析 / 定义来源 → 作用域策略 / 透明增强 / 注解"七组组织，蓝色为容器组件，橙色为数据/值对象，绿色为注解，实线箭头表示依赖或调用，虚线箭头表示实现接口或注解消费。

### 1.1 组件职责

| 组件                                                             | 源码       | 核心职责                                                                                                                                                                                  |
| ---------------------------------------------------------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `MiniApplicationContext`                                       | 公开入口   | 外观：`register / scan / start / getBean(String) / getBean(Class) / close / getBeanAccessStats`；维护 `NEW → RUNNING → CLOSED` 状态约束，装配内部组件，把外部获取委托给装饰后的工厂 |
| `BeanFactory`                                                  | 获取接口   | 统一获取契约：`getBean(String)` 与 `getBean(Class<T>)`                                                                                                                                |
| `MetricsBeanFactory`                                           | 装饰器     | 持有同接口 `delegate`，在两个 `getBean` 的 `finally` 中累计成功/失败并返回不可变 `BeanAccessStats` 快照；内部递归解析绕开本层                                                     |
| `DefaultBeanFactory`                                           | 工厂实现   | `resolveBean / createBean / resolveDependency / instantiate`：按注册类型反射创建未知 Bean；`creatingBeans` 检测构造器循环路径；`initializedSingletons` 保存原始目标，关闭时逆序销毁 |
| `BeanDefinitionRegistry`、`BeanDefinition`                   | 定义来源   | 保存只读定义，按名精确查找、按类型可赋值筛选，`registerAll` 保证批量注册原子性；显式注册与扫描共用同一注册表                                                                            |
| `ComponentScanner`                                             | 定义来源   | 发现直接标注 `@Component` 的具体类并以简单类名首字母小写登记为默认单例，只登记定义、不创建实例                                                                                          |
| `Scope`、`SingletonScope`、`PrototypeScope`、`ScopeType` | 作用域策略 | `get(name, creator)` 统一入口：单例按名缓存复用，原型每次调用 `creator`；`resolveBean` 依 `ScopeType` 选择实现                                                                    |
| `BeanEnhancer`、`ProxyFactory`                               | 透明增强   | `enhance(name, target)`：按接口与最具体实现方法的 `@Monitored` 决定是否生成 JDK 动态代理，无接口却受监控时报错                                                                        |
| `TraceSink`                                                    | 观测出口   | 承载 `record` 与 `recordElapsedNanos`，供日志/计时拦截器与测试上报轨迹                                                                                                                |
| 注解 `@Component/@Qualifier/@Init/@Destroy/@Monitored`         | 元数据     | 均为 `RUNTIME`，分别被扫描器、工厂、增强器消费                                                                                                                                          |

### 1.2 依赖方向与边界

- **单向依赖**：`MiniApplicationContext` 依赖 `BeanFactory`（装饰后的获取路径）、`BeanDefinitionRegistry`（登记定义）与 `BeanEnhancer`（构造工厂时注入）；`DefaultBeanFactory` 依赖 `BeanDefinitionRegistry`、`Scope`、`BeanEnhancer`；`ProxyFactory` 依赖 `TraceSink`。所有依赖均由公开接口指向内部实现，反向不成立。
- **同一实现关系**：`DefaultBeanFactory` 实现 `BeanFactory`；`SingletonScope` / `PrototypeScope` 实现 `Scope`；`ProxyFactory` 实现 `BeanEnhancer`（图 2 中以虚线 `implements` 标注）。
- **不可逆边界**：`minispring-core` 不依赖任何 `demo` 业务模块，业务模块只通过上下文、注解与作用域类型等公开接口接入；因此核心不能反向引用 `VenueService`、`LibraryService` 等业务类型。

### 1.3 显式注册与组件扫描的共用

- 显式 `register(...)` 与 `scan(pkg)` 最终都写入同一个 `BeanDefinitionRegistry`，并走同一套重名检查与 `DefaultBeanFactory` 创建流程。
- `ComponentScanner` 只发现类并登记 `BeanDefinition`，禁止直接创建 Bean、执行 `@Init` 或生成代理；若扫描阶段直接 `new` 对象，就会绕过作用域管理、构造器注入、生命周期回调与代理增强。创建、注入、初始化、增强与销毁统一由 `DefaultBeanFactory` 完成。
- 由此图 2 中"④ 定义来源"只与注册表交互，真正的实例化发生在"③ 创建与依赖解析"，避免定义来源与创建职责混淆。

### 1.4 容器组件与普通数据对象

- **容器管理**的协作组件（服务、仓储、策略、路由、发布器、监听器等）以接口为契约注册，由工厂完成作用域、注入、生命周期与代理。
- **普通数据对象**如 `BeanDefinition`、`BeanAccessStats`，以及业务侧的 `Book`、`BorrowRequest`、`BorrowRecord`、`BorrowSucceededEvent` 等由使用方直接创建，作为值/领域数据在调用中传递，不承担容器托管语义。这一区分保证"对象的生命周期管理"与"业务数据的构造"各自独立。

> 本节与成员 A 的图 1（模块结构与依赖方向图）、成员 B 的图 3（Bean 创建与注入时序图）互补：图 1 表达 Maven 模块级依赖，图 3 表达运行时创建时序，图 2 聚焦 core 内部静态结构，三者不重复。

## 2. AOP 与业务调用时序图（图 4）

![图 4 AOP 与业务调用时序图](figures/AOP与业务调用时序图.png)

**图 4　AOP 与业务调用时序图**

图 4 以真实受监控方法 `LibraryService.borrow`（`@Monitored`）为例，展示一次业务调用经 JDK 代理进入两层拦截器与目标方法，并分别给出正常返回与目标抛异常的路径。参与者：调用方、JDK 代理（`MonitoringInvocationHandler`）、调用上下文（`MonitoringMethodInvocation`）、`LoggingInterceptor`、`TimingInterceptor`、目标方法。

### 2.1 正常执行过程（对应 T09）

1. 调用方经业务接口调用 `borrow`，进入 `MonitoringInvocationHandler.invoke`；处理器解析出最具体的 public 实现方法，判定标注 `@Monitored` 后，新建一次性的 `MonitoringMethodInvocation(target, method, [Logging, Timing])` 并调用 `proceed()`。
2. `proceed()` 依 `index` 先进入 `LoggingInterceptor.invoke`，记录 `log-enter` 后继续 `proceed()`；再进入 `TimingInterceptor.invoke`，记录 `timer-start` 并读取起始时刻后继续 `proceed()`。
3. 链尾由 `MonitoringMethodInvocation.proceed()` 反射执行真实目标方法（`method.invoke(target)`），目标业务方法体仅执行一次。
4. 目标正常返回后逐层回退：`TimingInterceptor` 的 `finally` 先上报耗时（`recordElapsedNanos`）再记录 `timer-end`；`LoggingInterceptor` 的 `finally` 记录 `log-exit`；结果经上下文与代理返回调用方。
5. 归一化轨迹为 `log-enter → timer-start → target → timer-end → log-exit`，目标一次、耗时一次且非负。

### 2.2 异常执行过程（对应 T10）

1. 目标方法体抛出运行时异常时，`method.invoke` 以 `InvocationTargetException` 包装抛出，异常沿拦截器链回退。
2. `TimingInterceptor` 与 `LoggingInterceptor` 的 `finally` 仍然执行，分别上报耗时、记录 `timer-end` 与 `log-exit`，之后继续上抛。
3. `MonitoringInvocationHandler.invoke` 捕获 `InvocationTargetException` 并解包，把原始 `cause` 原样抛给调用方（T10 以 `assertSame` 验证异常对象不变）。
4. 因此异常路径与正常路径的区别只在于"返回还是抛出"，两层监控的进入/退出记录与耗时上报始终成对完成。

### 2.3 关键设计要点

- **每次调用新建调用上下文**：`MonitoringMethodInvocation` 以 `index` 依次推进拦截器，保证一次调用中拦截器按序执行、目标仅执行一次。
- **外层日志、内层计时**：`List.of(Logging, Timing)` 的装配顺序决定进入顺序，二者均以 `finally` 保证退出记录。
- **自调用与特殊方法不增强**：目标内部 `this.otherMethod()` 不经过代理；`equals/hashCode/toString` 与未标注 `@Monitored` 的方法直接透传，不产生拦截事件（X10）。
- **证据**：正常/异常轨迹由 R04 `t09...`、`t10...` 与 `x10...` 单测钉住，真实容器轨迹见 R12 `assertMonitoredCall` 与 R14 `assertBorrowTrace`（其中 `elapsed-nanos` 先于 `timer-end`）。

## 3. 图书状态转换与借期规则（图书借阅计算模型）

本节给出图书借阅的领域取值、状态机与借期计算规则，并说明它们在 D 侧 `AbstractBorrowWorkflow.executeBorrow` 中的编排顺序与不变式；不含新增业务功能，仅建模与规则。

### 3.1 领域对象与取值

- `BookStatus { AVAILABLE, BORROWED, MAINTENANCE }`；`ReaderType { STUDENT, TEACHER }`。
- `Book(id, status)`：构造时校验 `id` 非空白、`status` 非 `null`（否则 `IllegalArgumentException`）；内部持有一个 `BookState`，`transitionTo(BookStatus)` 为包私有，业务方只经 `requireBorrowable() / borrow() / giveBack() / getStatus()` 交互。
- `BorrowRequest(readerId, readerType, bookId)`、`BorrowRecord(readerId, bookId, loanDays)`。
- `BorrowPolicy.loanDays()`；`StudentPolicy = 14`、`TeacherPolicy = 30`；`BorrowPolicyRouter.route(ReaderType) → BorrowPolicy`，`DefaultBorrowPolicyRouter` 按身份返回对应策略实例。

### 3.2 状态转换表（状态模式）

| 当前状态    | `requireBorrowable()` | `borrow()`                    | `giveBack()`                    | `status()` |
| ----------- | ----------------------- | ------------------------------- | --------------------------------- | ------------ |
| AVAILABLE   | 通过                    | AVAILABLE → **BORROWED** | 拒绝（抛 `BookStateException`） | AVAILABLE    |
| BORROWED    | 拒绝                    | 拒绝（不可重复借）              | BORROWED → **AVAILABLE**   | BORROWED     |
| MAINTENANCE | 拒绝                    | 拒绝                            | 拒绝                              | MAINTENANCE  |

- 非法转换统一抛 `BookStateException` 且**状态保持不变**；每次成功的 `borrow`/`giveBack` 恰好触发一次 `transitionTo`。

### 3.3 借期规则（策略 + 路由）

| ReaderType | 路由到的策略      | `loanDays()`                  |
| ---------- | ----------------- | ------------------------------- |
| STUDENT    | `StudentPolicy` | 14                              |
| TEACHER    | `TeacherPolicy` | 30                              |
| `null`   | 拒绝              | 抛 `IllegalArgumentException` |

- 借期计算式：`loanDays = router.route(readerType).loanDays()`，借期只由读者身份决定，与图书、次数无关。

### 3.4 借阅执行过程（在 D 侧 `AbstractBorrowWorkflow.executeBorrow` 中编排）

1. **参数校验**：`request` 非空；`readerId` 非空白；`readerType` 非空——否则 `IllegalArgumentException`。
2. **查书**：`findBook(bookId)` 先校验 `bookId` 非空白，再由 `BookRepository.findById` 取书（缺失即拒绝）。
3. **状态前置检查**：`book.requireBorrowable()`——当前状态不可借则抛 `BookStateException`（**先于借期计算**）。
4. **借期路由**：`loanDays = router.route(readerType).loanDays()`。
5. **状态迁移**：`book.borrow()`，`AVAILABLE → BORROWED`。
6. **落库**：组装 `BorrowRecord(readerId, bookId, loanDays)` 并 `records.save(record)`。
7. **发布事件**：`afterBorrow(new BorrowSucceededEvent(request, record))`，由监听器触发邮件/短信通知。

归还过程：`book.giveBack()` 使 `BORROWED → AVAILABLE`，不涉及借期计算。

### 3.5 计算不变式

- **借期确定性**：同一 `ReaderType` 恒得同一借期（学生 14、教师 30）。
- **检查先于路由**：`requireBorrowable()` 排在 `route(...)` 之前，状态不可借时路由与借期计算都不发生（B04）。
- **拒绝无副作用**：参数非法、书不存在或状态不可借时，书籍状态不变、不写 `BorrowRecord`、不发布成功事件。
- **状态机闭包**：仅 `AVAILABLE ↔ BORROWED` 双向往返，`MAINTENANCE` 拒绝借还，不存在其他迁移。
- **记录一致性**：任一成功借阅恰好产生一条含 `loanDays` 的 `BorrowRecord`。

### 3.6 证据映射

| 规则                                                                            | 测试编号 / 方法                                                                                                                |
| ------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------ |
| 借期 14/30、按身份返回匹配策略实例、`null` 拒绝                               | R06 `policiesReturnExpectedLoanDays`、`routerReturnsMatchingPolicyInstance`、`routerRejectsNullReaderType`（B01）        |
| `AVAILABLE` 可借；`BORROWED`/`MAINTENANCE` 拒绝且状态不变                 | R07 `availableBookCanBeBorrowed`、`borrowedBookRejectsBorrow`、`maintenanceBookRejectsBorrow`（B02）                     |
| `BORROWED` 归还→`AVAILABLE` 可再借；`AVAILABLE`/`MAINTENANCE` 归还拒绝 | R08 `borrowedBookCanBeReturnedAndBorrowedAgain`、`availableBookRejectsGiveBack`、`maintenanceBookRejectsGiveBack`（B05） |
| `Book` 构造校验（`id` 非空白、`status` 非空）                             | R06 `BookConstructionValidation`（X15）                                                                                      |
| 状态检查先于路由、拒绝无副作用                                                  | R09 `rejectsUnavailableBooksBeforeRouting`（B04）                                                                            |
| 学生/教师借阅经受监控服务返回对应借期                                           | R14 `studentBorrows...`（14）、`teacherBorrowsForThirtyDays`（30）                                                         |
| 归还后再次借出（集成）                                                          | R14 L03–L05                                                                                                                   |

## 4. 设计模式说明（P04 代理 / P05 责任链 / P07 借期策略 / P08 状态）

每项按"解决的问题 / 关键类及方法 / 执行过程 / 替代方案 / 收益与代价 / 关联测试"说明，口径与 [design-acceptance.md](../Task_E/design-acceptance.md) 一致。

### 4.1 P04 代理（Proxy）

- **解决的问题**：把业务监控（日志、计时）与目标业务行为解耦，在不改动业务接口和方法体的情况下，对标注 `@Monitored` 的方法透明增强。
- **关键类及方法**：`BeanEnhancer#enhance(name, target)`；`ProxyFactory#enhance`、`collectInterfaces`、`hasPublicMonitoredMethod`、`hasMonitoredReachableMethod`、`resolveImplementationMethod`、`isMonitoredImplementation`；内部类 `MonitoringInvocationHandler#invoke`。
- **执行过程**：`enhance` 先收集目标类及祖先实现的接口——若**有 `@Monitored` 的 public 方法却无任何业务接口**则抛 `BeanCreationException`（X05）；若接口方法映射到的最具体实现方法都不带 `@Monitored` 则返回原对象；否则 `Proxy.newProxyInstance(interfaces, handler)` 生成 JDK 代理。调用时 `invoke` 用 `resolveImplementationMethod` 找到最具体实现方法，命中 `@Monitored` 便新建 `MonitoringMethodInvocation(target, impl, args, [Logging, Timing]).proceed()`；未标注方法与 `equals/hashCode/toString` 直接 `method.invoke` 透传；捕获 `InvocationTargetException` 后抛出原始 `cause`。
- **替代方案**：在每个业务方法内手写日志与计时代码。
- **收益与代价**：增强集中、不改业务接口、可按注解开关；代价是仅支持接口代理（无接口即报错）、依赖反射，且受自调用与"按具体实现类获取"的限制。
- **关联测试**：T09（顺序/次数/耗时）、T11（注入接口后仍走代理）、X05（无接口报错）、X10（自调用与 Object 方法不增强）——R04 与 R12。

### 4.2 P05 责任链（Chain of Responsibility）

- **解决的问题**：日志、计时等横切关注点职责独立，需要按固定次序组合地包裹目标，且能各自独立测试与增删。
- **关键类及方法**：`MethodInterceptor#invoke(MethodInvocation)`；`MethodInvocation#proceed/getMethod/getArguments`；`MonitoringMethodInvocation`（`index` 字段、`proceed`）；`LoggingInterceptor#invoke`；`TimingInterceptor#invoke`。
- **执行过程**：`MonitoringMethodInvocation.proceed` 每次 `index++`，未到链尾则调用 `interceptors.get(index).invoke(this)`，到链尾才反射执行真实目标（保证目标仅执行一次）。链序为 `Logging`（外）→ `Timing`（内）→ 目标：`LoggingInterceptor` 记录 `log-enter` 后 `proceed`，`finally` 记录 `log-exit`；`TimingInterceptor` 记录 `timer-start` 并计时，`finally` 中**先** `recordElapsedNanos` **再** `record("timer-end")`。
- **替代方案**：在代理中把两种监控硬编码为一段逻辑。
- **收益与代价**：各拦截器职责单一、定序明确、可独立复用与测试；代价是引入调用上下文与链式传递的复杂度，需防止拦截器顺序或 `proceed` 用法错误。
- **关联测试**：T09（轨迹 `log-enter → timer-start → target → timer-end → log-exit`）、T10（异常原样传播且两层 `finally` 仍退出）——R04；真实容器轨迹见 R12 `assertMonitoredCall`、R14 `assertBorrowTrace`。

### 4.3 P07 借期策略（Strategy）

- **解决的问题**：按读者身份确定借期的规则会变化，需将其从借阅主流程中隔离，主流程不依赖借期常量。
- **关键类及方法**：`BorrowPolicy#loanDays()`；`StudentPolicy#loanDays()`（14）、`TeacherPolicy#loanDays()`（30）；`BorrowPolicyRouter#route(ReaderType)`；`DefaultBorrowPolicyRouter#route`（`null` 抛 `IllegalArgumentException`）。
- **执行过程**：`AbstractBorrowWorkflow.executeBorrow` 在状态检查通过后执行 `loanDays = router.route(readerType).loanDays()`，每次按本次请求的 `ReaderType` 选择具体策略实例并取其借期。
- **替代方案**：在 `LibraryService` 用条件表达式直接写死 14/30。
- **收益与代价**：策略易测试与扩充、主流程只依赖 `BorrowPolicy` 抽象；代价是新增读者类型仍需修改枚举、路由与装配。
- **关联测试**：B01（`policiesReturnExpectedLoanDays`、`routerReturnsMatchingPolicyInstance`、`routerRejectsNullReaderType`）——R06；T15（按本次请求选择借期，且状态拒绝时不调用路由）——R09。

### 4.4 P08 状态（State）

- **解决的问题**：图书能否借出/归还不取决于操作本身，而取决于图书当前状态，需要用状态对象封装各状态下的合法行为与转换。
- **关键类及方法**：`Book`（持有 `BookState`，`requireBorrowable/borrow/giveBack/getStatus`，包私有 `transitionTo`、`stateOf`）；`BookState#requireBorrowable/borrow/giveBack/status`；`AvailableState`、`BorrowedState`、`MaintenanceState`。
- **执行过程**：`Book` 将操作委托当前状态对象。`AVAILABLE` 可借，`borrow` 触发 `transitionTo(BORROWED)`；`BORROWED` 的 `giveBack` 触发 `transitionTo(AVAILABLE)`，且 `requireBorrowable/borrow` 拒绝；`MAINTENANCE` 借还皆拒绝。非法转换抛 `BookStateException` 且状态保持不变。
- **替代方案**：在 `Book` 的每个方法中用状态 `switch` 判断合法性并改写状态。
- **收益与代价**：每种状态行为集中于独立类、可读性与可扩展性好；代价是类数量增加与状态切换关系维护，新增状态仍需扩展枚举与 `stateOf`。
- **关联测试**：B02（`availableBookCanBeBorrowed`、`borrowedBookRejectsBorrow`、`maintenanceBookRejectsBorrow`）、B05（归还三态）——R07/R08；X15 构造校验——R06；真实装配 L03–L05——R14。

### 4.5 两组易混模式的辨析

- **代理 vs 装饰器**：P04 `ProxyFactory` 面向**业务接口**，为 `@Monitored` 方法提供透明拦截但不改变业务语义；P06 `MetricsBeanFactory` 面向 `BeanFactory` 接口为获取操作增加统计。二者都"包装"，但目标（增强业务调用 vs 记录获取次数）与边界不同。
- **策略 vs 状态**：P07 借期策略只根据本次读者身份**选择算法**，不改变对象状态；P08 状态对象依据图书当前状态**决定合法操作并驱动状态迁移**。前者是"选哪个算法"，后者是"当前处于何种状态、允许做什么"。

## 5. 特别复核：X10 与 X05 复核结论

依统稿要求，对照合并后源码（HEAD `f35fc03`）的 [ProxyFactoryTest.java](../minispring-core/src/test/java/edu/minispring/core/internal/ProxyFactoryTest.java) 与 [CoreIntegrationTest.java](../minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java) 逐项核查 X10 与 X05。

### 5.1 X10 `x10UnmonitoredSelfCallAndObjectMethodsAreNotEnhanced()`

- **覆盖场景**：测试夹具把 `helper` 暴露为业务接口 `SelfCallingOperations` 的成员（`greet` 内通过 `this.helper` 自调用），建立"外部经代理调用"与"目标内部自调用"的对照：
  1. 未标注的 `plain()` 与 `toString/hashCode/equals` 经代理调用均不产生 `events` 与 `elapsedNanos`。
  2. **正向对照**：外部 `proxy.helper(...)` 走完整链 `log-enter → timer-start → helper-target → timer-end → log-exit`，`helperCalls=1`、`greetCalls=0`、耗时 1 次。
  3. **自调用对照**：`proxy.greet(...)` 外层 `greet` 走完整链，其内部 `this.helper` 直接执行目标方法，仅多出业务记录 `helper-target`，**不产生第二层** `log-enter/timer-start`，每次 `greet` 仅耗时 1 次。
  4. 连续两次 `greet` 得到两段完整链条，`greetCalls/helperCalls` 与耗时次数同步递增。
- **与实现对照**：[ProxyFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/ProxyFactory.java) 的 `MonitoringInvocationHandler.invoke` 仅在 `isMonitoredImplementation` 为真时经 `MonitoringMethodInvocation` 增强；`this.helper` 是目标对象的直接 Java 调用、不经代理故不二次增强；`Object` 方法与未标注方法在 `resolveImplementationMethod` 解析后因非实现/非标注而透传。
- **结论**：**通过**。该修订使 `helper` 成为真正可增强的接口方法，正好对比"直接经代理调用"与"目标内部自调用"的拦截轨迹与耗时次数，符合代理实现与验收语义；图 4 中"自调用不增强"的标注与之一致。

### 5.2 X05 `rejectsMonitoredBeanWithoutInterface()`

- **覆盖场景**：向真实 `MiniApplicationContext` 注册无业务接口、仅有 `@Monitored` 方法的 `NoInterfaceMonitoredBean`，另注册一个正常 Bean：
  1. `getBean("invalidMonitored")` 抛 `BeanCreationException`，消息含 Bean 名称与实现类全名（异常穿透工厂与统计装饰器）。
  2. `getBean(NoInterfaceMonitoredBean.class)` 仍抛 `BeanCreationException`，未缓存上一次失败创建的目标。
  3. `getBean(Greeting.class).greet()` 返回 `"hello"`，其他 Bean 不受影响。
- **与实现对照**：`ProxyFactory.enhance` 在接口集合为空且存在 public `@Monitored` 方法时抛 `BeanCreationException`，与本用例一致。
- **结论**：**通过**。从真实容器入口验证了 X05"无接口受监控 Bean 按名称/类型获取均报错、且不污染其他 Bean"的语义。

### 5.3 综述

报告图 2、图 4 与第 1–4 章技术描述均已对照合并后源码（HEAD `f35fc03`）核对一致；X05、X09、X10 均为测试修订、未改生产代码。X10、X05 复核通过，同意签收。

## 6. 工作汇总与 AI 使用核对

### 6.1 提交信息与实际工作

| 项目     | 内容                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| -------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 姓名     | 彭天良                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| 学号     | 2024302111344                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |
| 实际工作 | 框架层 AOP：`BeanEnhancer`、`ProxyFactory`、`MethodInterceptor`、`MethodInvocation`、`MonitoringMethodInvocation`、`LoggingInterceptor`、`TimingInterceptor`；图书模型：`Book`、`BookState`、`AvailableState`、`BorrowedState`、`MaintenanceState`、`BookStatus`、`ReaderType`、`BorrowPolicy`、`StudentPolicy`、`TeacherPolicy`、`BorrowPolicyRouter`、`DefaultBorrowPolicyRouter`；单测 `ProxyFactoryTest`、`BookAndBorrowPolicyTest`；图 2、图 4 及借阅计算模型与模式说明 |

### 6.2 个人总结

本次负责框架层 AOP 与图书状态/借期模型，让我对"横切关注点与业务解耦"以及"用对象表达状态机"有了更具体的把握。难点集中在几条容易被忽略的约束上：JDK 接口代理只能增强接口可达的方法，注解要以最具体的 public 实现方法为准；目标内部 `this.helper()` 自调用不经代理，`InvocationTargetException` 必须解包成原始 `cause`，T10 的 `assertSame` 才成立；责任链里 `MonitoringMethodInvocation` 用 `index` 逐层推进，并要求 `finally` 保证退出事件成对、`recordElapsedNanos` 早于 `timer-end`。图书状态方面，`Book` 只暴露行为方法、`transitionTo` 保持包私有，非法转换抛 `BookStateException` 且状态不变；借期由路由选中的策略 `loanDays()` 返回，且状态检查先于路由，保证拒绝时无副作用。通过在 `RecordingTraceSink` 上断言事件序列与耗时次数、在状态用例上断言"拒绝后状态不变"，我更加重视"在失败路径上写足不变式断言"和"以最具体实现为准"这类契约细节。

### 6.3 AI 使用与人工核对说明

- **AI 辅助内容**：使用 AI 辅助梳理 AOP 责任链与状态/策略的职责边界，生成 `ProxyFactory`、日志/计时拦截器、`MonitoringMethodInvocation` 及图书状态对象的代码草稿，编写 `ProxyFactoryTest`、`BookAndBorrowPolicyTest` 的测试骨架，并绘制图 2、图 4 与整理本报告初稿。
- **代表性设计或修复决策**：
  1. **增强判定收敛**：把"是否增强"统一收敛为 `isMonitoredImplementation(resolveImplementationMethod(...))`，明确"接口 default 注解不增强、实现类覆写无注解不增强、注解以最具体实现方法为准"。
  2. **责任链推进与计时顺序**：`MonitoringMethodInvocation.proceed` 用 `index` 推进、到链尾才反射目标，避免目标重复执行；`TimingInterceptor` 明确先 `recordElapsedNanos` 再 `record("timer-end")`。
  3. **自调用不增强的对照**：把握手方法 `helper` 暴露为接口成员以建立正向对照，明确 `this.helper` 不经代理、不新增计时，使 X10 同时覆盖"直接经代理调用"与"内部自调用"两种轨迹。
- **人工核对方法**：所有 AI 生成的代码逐条对照 [接口与规范.md](../分工和接口文档/接口与规范.md) 核验方法签名与异常语义；单测使用 `RecordingTraceSink` 断言事件序列与耗时次数（不依赖控制台打印）；并对照 [design-acceptance.md](../Task_E/design-acceptance.md) 与实测 `mvn -o -B clean verify`（83 例全部通过，HEAD `f35fc03`）确认行为一致。
