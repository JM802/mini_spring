# MiniSpring 设计模式验收记录（P01–P11）

## 1. 验收范围与结论

依据[任务书](../task.md)和[接口与规范](../分工和接口文档/接口与规范.md)，本次核查覆盖框架层 6 处、业务层 5 处设计模式应用。每项核查均对照源码中的职责划分、[测试验收记录](acceptance.md)中的断言和[逐次执行结果](evidence/test-results.csv)。

本次全量回归使用 `task_E` 分支的提交 `f015b00`，于 2026-12-13 16:56:15（北京时间）结束。83 次测试全部通过。

P01–P11 的源码和运行行为均已通过核查（11/11）。各主笔还需对照 Word 定稿复核技术表述和图示，成员 E 汇总复核结果后完成签收。

## 2. 十一处模式应用矩阵

下表按应用场景列出设计选择及其代价。测试编号对应测试验收记录第 5 节，相关源码见本文第 3 节。

| 编号 | 模式或思想 | 主笔 | 问题与实现 | 测试依据 | 替代方案与取舍 | 核查结果 |
| --- | --- | --- | --- | --- | --- | --- |
| P01 | 工厂思想 | B | 业务入口手工装配服务时，必须了解各级依赖。`DefaultBeanFactory` 读取 `BeanDefinition`，由 `resolveBean`、`createBean` 和 `resolveDependency` 解析依赖，再通过 `instantiate` 反射调用构造器。 | T01 按名称和接口获取同一对象。T04 检查注入的依赖，T05–T07 分别检查候选歧义、限定名和循环依赖。 | 直接调用 `new` 可以在编译时检查构造参数。通用反射工厂可以创建框架预先未知的类型，代价是部分配置错误要到运行时才能发现，工厂还需统一处理异常和生命周期。 | 通过 |
| P02 | 作用域策略 | B | `DefaultBeanFactory.resolveBean` 按 `ScopeType` 选择作用域。两种实现共用 `Scope.get(name, creator)`，`SingletonScope` 按名称缓存对象，`PrototypeScope` 每次调用 `creator`。 | T02 两次获取返回同一引用，构造和初始化各一次。T03 返回两个分别初始化的对象。X09 检查容器隔离及销毁范围。 | 把缓存判断直接写进工厂可以减少类的数量。单独实现作用域便于分别测试复用规则，新增作用域仍需扩展 `ScopeType` 和工厂的选择逻辑。 | 通过 |
| P03 | 外观 | A | `MiniApplicationContext` 负责装配内部组件，通过 `register`、`scan`、`start`、`getBean` 和 `close` 管理从注册到关闭的操作顺序。 | T01 验证两种查找入口。T14 通过 `VenueAssembly` 获取服务。T12–T13 检查外部请求和内部递归的计数范围。 | 若应用直接调用注册表和工厂，每个入口都要处理启动与关闭顺序。外观简化了调用方，内部组件的协调和状态检查由上下文承担。 | 通过 |
| P04 | 代理 | C | `ProxyFactory.enhance` 为接口可达且实现方法标有 `@Monitored` 的调用创建 JDK 代理。代理处理器将受监控的调用交给拦截器链。 | T09 检查顺序、次数与耗时。T11 经接口注入后仍触发监控。X05 检查缺少接口时的异常，X10 确认自调用不重复计时。 | 在业务方法内直接记录日志和耗时会重复编写退出逻辑。代理可复用这段逻辑，但依赖接口和反射。调用方须按接口获取服务，内部自调用会绕过代理。 | 通过 |
| P05 | 责任链 | C | `MonitoringMethodInvocation` 用索引依次调用两个拦截器。每个 `MethodInterceptor.invoke` 通过 `MethodInvocation.proceed` 继续执行，链尾调用目标。日志和计时拦截器都在 `finally` 中记录退出。 | T09 的事件顺序为 `log-enter → timer-start → target → timer-end → log-exit`。T10 中两层拦截器均执行退出逻辑，调用方收到原异常。 | 把日志和计时合写在代理中可以省去调用上下文。拆分后两项处理可独立调整，但要保证调用顺序正确，每层只推进一次。 | 通过 |
| P06 | 装饰器 | A | `MetricsBeanFactory` 实现 `BeanFactory`，持有同接口的 `delegate`。两个 `getBean` 重载在 `finally` 中记录成败。只有外部请求经过装饰器，工厂自行递归解析依赖。 | T12 的快照从 `(2, 2, 0)` 变为 `(3, 2, 1)`，旧快照保持原值，原异常继续传播。T13 中递归装配只计一次，作用域与代理行为一致。 | 若在 `DefaultBeanFactory` 内计数，每次查找都要区分请求来源。装饰器增加一层委托，换来独立的统计逻辑，装配时须确保两个外部入口都经过这一层。 | 通过 |
| P07 | 借期策略 | C | `DefaultBorrowPolicyRouter.route` 每次按 `ReaderType` 选择策略。`StudentPolicy` 和 `TeacherPolicy` 实现 `BorrowPolicy.loanDays`，分别返回 14 天和 30 天。 | B01 检查路由返回的策略实例及借期。T15 检查不同读者的借阅结果，B04 确认拒借时没有调用路由。 | 直接在 `LibraryService` 中按身份分支更简短。独立策略便于单独测试和调整借期，新增身份时仍需修改枚举、路由和装配。 | 通过 |
| P08 | 状态 | C | `Book` 将 `requireBorrowable`、`borrow` 和 `giveBack` 委托给当前的 `BookState`。`AvailableState`、`BorrowedState` 和 `MaintenanceState` 各自判断操作是否合法，允许转换时调用 `transitionTo`。 | B02 检查三种状态下的借阅结果，B05 检查归还。L03–L05 在容器中验证重复借阅、维修中拒借和归还后再借。 | 逐个方法使用 `switch` 会重复判断状态。状态类把同一状态下的行为集中在一处，完整转换关系分布在多个类中。新增状态还需扩展枚举和 `stateOf`。 | 通过 |
| P09 | 模板方法 | D | `AbstractBorrowWorkflow` 将 `executeBorrow` 声明为 `final`，固定校验、查书、检查状态、计算借期、借出和保存的顺序。`LibraryService` 覆写 `afterBorrow`，在保存后发布事件。 | B03 检查图书状态和记录。B06 验证同步通知。T15、B04 检查拒借时的状态和路由调用次数。 | 把步骤集中在一个服务方法里便于顺序阅读。模板让子类复用整个流程，但引入继承关系。子类只能覆写预留步骤，调整主流程仍要修改模板。 | 通过 |
| P10 | 观察者 | D | `LibraryAssembly` 依次登记 `AuditListener` 和 `NoticeListener`。`SynchronousBorrowEventPublisher.publish` 同步调用各 `BorrowListener` 的 `onBorrowSucceeded` 方法。 | T16、B06 验证成功时审计和通知各执行一次，拒借时均无新增。X12 中通知异常传给调用方，借出状态、记录和审计均保留。 | 由服务直接调用审计和通知时，新增处理步骤要改服务。改为登记监听器后，服务只负责发布事件。同步执行增加借阅耗时，异常会中断后续监听，已完成的操作不会回滚。 | 通过 |
| P11 | 适配器 | D | `NoticeSender.send(recipient, message)` 返回 `void`，`LegacySmsClient.pushText(phone, text)` 返回布尔值。`SmsNoticeAdapter` 持有客户端，原样转发参数，将 `false` 转为 `NoticeSendException`。 | T17 检查模拟客户端收到的参数和失败处理。L07 验证短信装配，L08 检查接口签名和异常转换。X12 确认发送失败时借阅记录已经保存。 | 直接调用旧客户端会让通知监听器承担返回值判断。适配器保留第三方接口和统一的通知接口，代价是装配时多一个对象，还需单独验证参数转发和异常转换。 | 通过 |

## 3. 模式源码索引

### 框架层

- **P01**：[DefaultBeanFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/DefaultBeanFactory.java)（resolveBean、createBean、resolveDependency、instantiate / constructor.newInstance）；[BeanDefinition.java](../minispring-core/src/main/java/edu/minispring/core/internal/BeanDefinition.java)。
- **P02**：[Scope.java](../minispring-core/src/main/java/edu/minispring/core/internal/Scope.java)、[SingletonScope.java](../minispring-core/src/main/java/edu/minispring/core/internal/SingletonScope.java)、[PrototypeScope.java](../minispring-core/src/main/java/edu/minispring/core/internal/PrototypeScope.java)（get、clear）；DefaultBeanFactory.resolveBean。
- **P03**：[MiniApplicationContext.java](../minispring-core/src/main/java/edu/minispring/core/MiniApplicationContext.java)（公开入口、构造装配、状态约束）；[VenueAssembly.java](../demo-venue/src/main/java/edu/minispring/venue/VenueAssembly.java)、[VenueDemo.java](../demo-venue/src/main/java/edu/minispring/venue/VenueDemo.java)。
- **P04**：[ProxyFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/ProxyFactory.java)（enhance、MonitoringInvocationHandler.invoke）。
- **P05**：[MethodInterceptor.java](../minispring-core/src/main/java/edu/minispring/core/internal/MethodInterceptor.java)、[MethodInvocation.java](../minispring-core/src/main/java/edu/minispring/core/internal/MethodInvocation.java)、[MonitoringMethodInvocation.java](../minispring-core/src/main/java/edu/minispring/core/internal/MonitoringMethodInvocation.java)、[LoggingInterceptor.java](../minispring-core/src/main/java/edu/minispring/core/internal/LoggingInterceptor.java)、[TimingInterceptor.java](../minispring-core/src/main/java/edu/minispring/core/internal/TimingInterceptor.java)（invoke、proceed）。
- **P06**：[BeanFactory.java](../minispring-core/src/main/java/edu/minispring/core/BeanFactory.java)、[MetricsBeanFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/MetricsBeanFactory.java)（delegate、getBean、record、getBeanAccessStats）；MiniApplicationContext 的构造装配与两个 getBean 重载。

### 业务层

- **P07**：[BorrowPolicy.java](../demo-library/src/main/java/edu/minispring/library/BorrowPolicy.java)、[StudentPolicy.java](../demo-library/src/main/java/edu/minispring/library/StudentPolicy.java)、[TeacherPolicy.java](../demo-library/src/main/java/edu/minispring/library/TeacherPolicy.java)（loanDays）；[DefaultBorrowPolicyRouter.java](../demo-library/src/main/java/edu/minispring/library/DefaultBorrowPolicyRouter.java)（route）。
- **P08**：[Book.java](../demo-library/src/main/java/edu/minispring/library/Book.java)、[BookState.java](../demo-library/src/main/java/edu/minispring/library/BookState.java)、[AvailableState.java](../demo-library/src/main/java/edu/minispring/library/AvailableState.java)、[BorrowedState.java](../demo-library/src/main/java/edu/minispring/library/BorrowedState.java)、[MaintenanceState.java](../demo-library/src/main/java/edu/minispring/library/MaintenanceState.java)（requireBorrowable、borrow、giveBack、transitionTo）。
- **P09**：[AbstractBorrowWorkflow.java](../demo-library/src/main/java/edu/minispring/library/AbstractBorrowWorkflow.java)（final executeBorrow、afterBorrow）；[LibraryService.java](../demo-library/src/main/java/edu/minispring/library/LibraryService.java)（borrow、afterBorrow）。
- **P10**：[BorrowEventPublisher.java](../demo-library/src/main/java/edu/minispring/library/BorrowEventPublisher.java)、[SynchronousBorrowEventPublisher.java](../demo-library/src/main/java/edu/minispring/library/SynchronousBorrowEventPublisher.java)（addListener、publish）；[BorrowListener.java](../demo-library/src/main/java/edu/minispring/library/BorrowListener.java)、[AuditListener.java](../demo-library/src/main/java/edu/minispring/library/AuditListener.java)、[NoticeListener.java](../demo-library/src/main/java/edu/minispring/library/NoticeListener.java)、[LibraryAssembly.java](../demo-library/src/main/java/edu/minispring/library/LibraryAssembly.java)。
- **P11**：[NoticeSender.java](../demo-library/src/main/java/edu/minispring/library/NoticeSender.java)、[SmsNoticeAdapter.java](../demo-library/src/main/java/edu/minispring/library/SmsNoticeAdapter.java)（send）、[LegacySmsClient.java](../demo-library/src/main/java/edu/minispring/library/LegacySmsClient.java)（pushText）、LibraryAssembly.configure。

## 4. 设计职责与适用范围

1. **Bean 作用域与 GoF 单例、原型**。GoF 单例由类本身限制实例数量。MiniSpring 按容器和注册名称复用对象，两个容器可以各自持有同名单例。GoF 原型通过复制已有对象创建实例，原型作用域则在每次获取时重新解析依赖并调用构造器（X09）。
2. **代理与装饰器**。`MetricsBeanFactory` 统计调用方获取 Bean 的次数，`ProxyFactory` 创建的代理监控业务方法。获取一次服务后，连续调用两次受监控方法，访问统计增加一次，代理上报两次耗时。
3. **借期策略与图书状态**。状态对象根据图书当前状态判断能否借出。检查通过后，路由才根据本次请求的读者身份选择借期策略。即使教师享有 30 天借期，也要等上一位读者归还后才能借阅同一本书。
4. **模板方法与观察者**。借阅模板规定保存记录后调用 `afterBorrow`。`LibraryService` 在此发布成功事件，图书模块的同步发布器按登记顺序调用监听器。模板决定何时发布事件，监听器决定如何处理事件。
5. **适配器与装配**。`SmsNoticeAdapter` 负责转发参数并解释短信客户端的返回值，`LibraryAssembly` 根据渠道选择 `NoticeSender` 实现。新增渠道还要扩展枚举和装配逻辑，核心容器及借阅流程可继续复用。

## 5. 主笔复核与正式签收

| 成员 | 复核范围 | 当前进度 |
| --- | --- | --- |
| A | P03、P06 | 源码和测试已核查，待主笔复核报告 |
| B | P01、P02 | 源码和测试已核查，待主笔复核报告 |
| C | P04、P05、P07、P08 | 源码和测试已核查，待主笔复核报告 |
| D | P09、P10、P11 | 源码和测试已核查，待主笔复核报告 |
| E | 汇总 11 项核查结果，核对测试编号及各方案的取舍 | 已整理验收记录，待核对 Word 定稿的章节和页码 |

代码与测试核查已完成。各主笔复核时需逐项确认正文和四张图与当前实现一致。成员 E 在定稿后补录章节和页码，并按 D01–D09 核对报告及交付文件。
