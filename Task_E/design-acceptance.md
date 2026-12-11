# MiniSpring 设计模式验收记录（P01–P11）

## 1. 验收范围与结论

依据 [task.md](../task.md) 和 [接口与规范.md](../分工和接口文档/接口与规范.md) 的十一处设计模式验收条款。对照生产源码中的职责、接口和实际运行行为，同时复核 [测试验收记录](acceptance.md) 和 [78 次实际执行结果](evidence/test-results.csv)。

当前生产源码基于提交 `f0a490fdc74fd1175b2ea62b61baafca1a72fdfc`，X05、X09、X10 已作测试修订。最近一次全量测试于 2026-12-11 15:03:53（北京时间）结束，78 次均通过。

**结论：P01–P11 的源码结构和可观察行为均符合要求（11/11）。** 下文给出报告主笔可据以撰写的取舍说明。由于最终 Word 设计报告尚未提交到当前项目目录，不能提前签收报告内的模式说明、图表一致性及成员复核；正式 P 项签收需在统稿后完成。

## 2. 十一处模式应用矩阵

每一项分别核对解决的问题、实现设计、执行证据和替代方案，并标明收益与代价。源码位置可按相对路径打开。

| 编号 | 模式或思想 | 主笔 | 解决的问题与实际实现 | 可观察证据（见测试验收记录） | 替代方案、收益与代价 | 源码及行为核查 |
| --- | --- | --- | --- | --- | --- | --- |
| P01 | 工厂思想 | B | 应用不应在各处手工构造对象及递归装配依赖。DefaultBeanFactory 读取 BeanDefinition，resolveBean、createBean、resolveDependency 与 instantiate 通过注册类型、构造器和反射实现通用创建。 | T01 按名称和接口取同一 Bean；T04 复用正确注入的依赖；T05–T07 异常装配行为。 | 可直接 new 业务对象；工厂让未知的注册类型共用创建逻辑，但增加反射、异常处理和生命周期管理的复杂度。不把通用反射工厂硬称为 GoF 工厂方法。 | 通过 |
| P02 | 作用域策略 | B | 统一 Scope.get(name, creator) 接口，将缓存复用与每次创建隔离。SingletonScope 使用按名缓存，PrototypeScope 每次调用 creator；DefaultBeanFactory.resolveBean 按 ScopeType 选择。 | T02 相同引用且只构造、初始化一次；T03 不同引用且分别初始化；X09 容器隔离、销毁边界。 | 可将每种作用域逻辑写进工厂分支；分离策略使缓存与创建行为更集中、可独立测试，但多了接口与对象，新增作用域仍需修改 ScopeType 和工厂选择逻辑。 | 通过 |
| P03 | 外观 | A | 业务不需要掌握注册表、BeanFactory、统计与代理等内部对象，MiniApplicationContext 统一 register、scan、start、getBean、close 等入口，并负责内部装配及状态约束。 | T01 统一获取；T14 真实 VenueAssembly 装配；T12–T13 外部获取统计与递归边界。 | 可由业务直接调用注册表、工厂和代理工厂；外观隐藏内部细节，减少调用方依赖，但需维护统一入口与内部组件的协调。 | 通过 |
| P04 | 代理 | C | 业务监控与目标行为解耦。ProxyFactory.enhance 根据接口及实现方法的 @Monitored 建立 JDK 代理，调用处理器选择真实方法并交给拦截器链。 | T09 顺序、调用次数及耗时；T11 注入接口后仍走代理；X05 无接口报错；X10 自调用不额外增强。 | 可在每个业务方法内手写日志、计时；代理集中增强且不改业务接口，但需要接口、反射，受自调用及具体类型获取限制。 | 通过 |
| P05 | 责任链 | C | 日志、计时具有独立职责，MethodInterceptor.invoke 和 MethodInvocation.proceed 组成可推进链；MonitoringMethodInvocation 的 index 依次选择拦截器，最后调用目标。LoggingInterceptor、TimingInterceptor 用 finally 记录结束。 | T09 轨迹 log-enter、timer-start、target、timer-end、log-exit；T10 异常原样传播且两层退出。 | 可在代理中将两种监控硬编码为一段逻辑；责任链使各拦截器独立并有明确定序，但增加调用上下文及链传递复杂性，需防止顺序或 proceed 用法错误。 | 通过 |
| P06 | 装饰器 | A | MetricsBeanFactory 实现 BeanFactory，持有同接口 delegate，在 getBean 两个重载的 finally 中累计 success/failure；Context 外部访问经装饰器，工厂递归调用绕开装饰器。 | T12 统计 (2,2,0) → (3,2,1)，旧快照不变、异常仍传播；T13 内部递归只计一次，且代理与作用域语义保留。 | 可在 DefaultBeanFactory 直接加计数；装饰器保持工厂职责单一并可独立包装，但多一层委托，需明确外部与内部统计边界。 | 通过 |
| P07 | 借期策略 | C | 将按读者类型确定借期的变化隔离为 BorrowPolicy.loanDays，StudentPolicy 返回 14，TeacherPolicy 返回 30；DefaultBorrowPolicyRouter.route 每次按 ReaderType 选择。 | B01 两个真实策略及路由；T15 用同一流程按本次请求选择借期，拒绝时不调用路由。 | 可在 LibraryService 用条件表达式直接写死 14/30；策略易测试与扩充，主流程不依赖借期常量，但新增身份仍需修改枚举、路由及装配。 | 通过 |
| P08 | 状态 | C | 图书操作是否合法取决于当前状态。Book 持有 BookState，requireBorrowable、borrow、giveBack 委托 AvailableState、BorrowedState 或 MaintenanceState，合法行为调用 transitionTo。 | B02 三种借阅状态；B05 合法归还及非法状态拒绝；L03–L05 真实装配。 | 可在 Book 的每个方法中写状态 switch；状态对象集中每种状态行为，但增加多个类及状态切换关系，新增状态仍需扩展 stateOf 和枚举。 | 通过 |
| P09 | 模板方法 | D | 借阅步骤固定而成功后的扩展操作可变。AbstractBorrowWorkflow.executeBorrow 是 final，先校验、取书、检查状态，再路由借期、借出、保存记录及调用 afterBorrow；LibraryService 实现 afterBorrow 发布事件。 | B03 状态与记录；B06 成功同步通知；T15/B04 状态先于策略检查，失败不进入后续步骤。 | 可将所有步骤都写进 LibraryService；模板方法复用顺序并控制扩展点，但引入继承耦合，改变主流程需修改模板，实现子类只适合明确预留的变化。 | 通过 |
| P10 | 观察者 | D | 借阅成功后的审计和通知不应硬编码在主流程。SynchronousBorrowEventPublisher 持有 BorrowListener 集合，publish 同步调用 onBorrowSucceeded；LibraryAssembly 注册 AuditListener、NoticeListener。 | T16 成功各一次、失败不新增；B06 同步执行；X12 通知异常传播且已完成的状态/记录/审计保持。 | 可在 LibraryService 直接调用审计和通知服务；观察者降低发布方对监听器的依赖、方便增加监听器，但同步调用会带来顺序及异常传播问题，本项目无异步或回滚。 | 通过 |
| P11 | 适配器 | D | 第三方模拟 LegacySmsClient.pushText(phone, text) 返回 boolean，与统一 NoticeSender.send(recipient, message) 的 void 签名不同。SmsNoticeAdapter 组合客户端，转发参数并将 false 转为 NoticeSendException。 | T17 真实成功及 mock false；L07 真实短信装配；L08 接口保持不变及失败映射；X12 借阅失败边界。 | 可让通知监听器直接调用 LegacySmsClient 或改动第三方 API；适配器保持统一通知契约并隔离渠道差异，但增加包装类、转换及测试，需要保证失败语义明确。 | 通过 |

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

## 4. 需要在 Word 报告中准确说明的区别

1. **作用域策略与 GoF 单例/原型**：单例作用域是同一容器、同一 Bean 名称返回同一最终引用，不意味着该 Java 类全局只能创建一个对象；原型作用域是按需重新构造，而不是 GoF Prototype 的克隆机制。X09 验证不同容器同名 singleton 隔离。
2. **代理与装饰器**：ProxyFactory 面向业务接口，为受监控业务方法提供透明拦截；MetricsBeanFactory 面向 BeanFactory 接口，为获取操作增加统计，不替代原工厂行为。二者虽都可组合包装，但目标与边界不同。
3. **策略与状态**：借期策略根据本次读者身份选择算法，并不负责改变图书状态；状态对象根据图书当前状态管理合法操作和状态转换。
4. **模板方法与观察者**：模板规定借阅步骤顺序，afterBorrow 是固定扩展点；观察者决定成功事件具体通知哪些独立监听者。发布是同步的，并非框架级事件总线。
5. **适配器与装配**：增加通知渠道的变化应集中于 NoticeSender 实现及 LibraryAssembly 的选择；核心 IoC/AOP 不依赖具体渠道。本项目渠道有限，扩展枚举和装配仍需调整。

## 5. 主笔复核与正式签收

| 主笔 | 应核对并纳入报告的模式 | 当前状态 |
| --- | --- | --- |
| A | P03、P06 | 代码及测试通过；待核对报告内容 |
| B | P01、P02 | 代码及测试通过；待核对报告内容 |
| C | P04、P05、P07、P08 | 代码及测试通过；待核对报告内容 |
| D | P09、P10、P11 | 代码及测试通过；待核对报告内容 |
| E | 汇总 11 项矩阵、交叉核查测试编号、审核替代设计与收益代价 | 本记录已完成；待最终 Word 中的章节和页码复核 |

当前未发现需要修改生产源码的设计模式缺项。正式报告签收时逐项补实际章节、页码，确认技术表述和四张图与当前版本一致，再进入 D01–D09 最终验收。不得将本记录代替必须提交的 Word 设计报告。
