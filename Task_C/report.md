# 框架核心结构、方法监控与图书借阅规则

彭天良（2024302111344）

## 1. 框架核心结构

![图 2 框架核心结构模型图](figures/框架核心结构图.png)

**图 2　框架核心结构图**

场地服务需要在两种通知实现中选定邮件，图书服务则要根据启动参数切换渠道。两个应用都通过 `MiniApplicationContext` 登记组件。容器根据定义选择实现并创建对象，服务只在构造器中声明所需的接口。

| 环节 | 主要对象 | 处理结果 |
| --- | --- | --- |
| 登记 | `ComponentScanner`、`BeanDefinitionRegistry` | 显式注册和扫描共用注册表，按名称保存定义并检查重名 |
| 查找 | `MetricsBeanFactory`、`DefaultBeanFactory` | 外层统计调用方的请求，工厂在内部递归解析依赖 |
| 复用 | `SingletonScope`、`PrototypeScope` | 单例按名称缓存对外引用，原型每次重新创建 |
| 增强 | `BeanEnhancer`、`ProxyFactory` | 工厂在初始化后请求增强，得到目标对象或接口代理 |
| 观测 | `TraceSink` | 接收日志事件与耗时，测试可逐项核对调用顺序 |

扫描器跳过没有公开构造器的组件。对于已登记的定义，工厂在创建时还要确认公开构造器恰好有一个。两项检查分别回答一个类能否成为扫描候选，以及工厂能否唯一确定注入入口。

容器管理借阅服务、仓储和借期策略等协作对象。`Book` 表示馆藏中的一本书，`BorrowRequest` 和 `BorrowRecord` 分别描述一次请求及其结果。它们随业务数据产生，生命周期由仓储或调用方管理。

## 2. 代理与业务调用

![图 4 AOP 与业务调用时序图](figures/AOP与业务调用时序图.png)

**图 4　AOP 与业务调用时序图**

### 2.1 哪些调用进入拦截器

[ProxyFactory.enhance](../minispring-core/src/main/java/edu/minispring/core/internal/ProxyFactory.java) 收集目标类及其父类实现的接口，按方法名和参数类型在目标类上查找对应的公开方法。若方法由类或父类实现，且当前生效的实现方法标有 `@Monitored`，经接口发起的调用才会进入拦截器。接口默认方法上的注解单独存在时不生效。子类覆写方法后，以覆写方法上的注解为准。

目标没有业务接口却声明了受监控的公开方法时，工厂抛出 `BeanCreationException`。目标有接口但没有可通过接口调用的受监控方法时，工厂返回原对象。

### 2.2 正常返回与异常退出

每次受监控的调用都有独立的 `MonitoringMethodInvocation`。`proceed()` 将初值为 −1 的索引加一，依次进入日志和计时拦截器。到达链尾后才反射调用目标方法。若实现类只有包级可见性，公开方法也可能无法从框架所在的包直接访问。调用前先用 `canAccess(target)` 检查权限，必要时用 `trySetAccessible()` 尝试开放访问。

正常返回时，调用方得到目标方法的返回值。T09 检查目标只执行一次，日志入口在计时开始之前，计时结束在日志退出之前。计时拦截器先调用 `recordElapsedNanos` 上报耗时，再记录 `timer-end`。

目标方法抛出异常时，两个拦截器仍在 `finally` 中依次完成计时和日志记录。代理处理器取出 `InvocationTargetException` 的原始异常并重新抛出。T10 用 `assertSame` 比较调用方收到的异常和目标抛出的异常，防止代理用同类型的新异常替换原对象。

## 3. 图书状态与借期

### 3.1 图书状态转换

`Book` 在构造时检查书号和初始状态，拒绝空白或缺失的书号以及缺失的状态。`requireBorrowable()` 只检查借阅资格。`borrow()` 和 `giveBack()` 由当前状态对象决定能否转换，包内方法 `transitionTo` 负责更换状态对象。

| 当前状态 | 检查借阅资格 | 借出后的状态 | 归还后的状态 |
| --- | --- | --- | --- |
| `AVAILABLE` | 通过 | `BORROWED` | 拒绝 |
| `BORROWED` | 拒绝 | 拒绝 | `AVAILABLE` |
| `MAINTENANCE` | 拒绝 | 拒绝 | 拒绝 |

表中每次拒绝都会抛出 `BookStateException`，图书保留原状态。B02、B05 分别检查借出和归还，L03 至 L05 在真实仓储中检查重复借阅、维修中拒借及归还后再借。

### 3.2 读者身份与借期

| 读者类型 | 路由到的策略 | 借期（天）或异常 |
| --- | --- | --- |
| STUDENT | `StudentPolicy` | 14 |
| TEACHER | `TeacherPolicy` | 30 |
| `null` | 拒绝 | 抛 `IllegalArgumentException` |

`DefaultBorrowPolicyRouter.route` 根据读者身份返回策略实例，策略的 `loanDays()` 给出借期。B01 同时检查路由返回的对象和策略给出的天数，L01、L02 再核对学生和教师最终得到的记录。

`AbstractBorrowWorkflow.executeBorrow` 先检查图书状态，再选择策略。B04 用模拟路由验证拒借时没有调用 `route`。因此，即使教师享有 30 天借期，也不能借走一本尚未归还的书。B03、B06 检查成功事件中的记录与仓储保存的记录是同一对象，B07 检查受监控的借阅调用。非法参数和缺失图书由 X15 覆盖。

## 4. 设计模式与取舍

### P04 代理模式

把日志写进每个业务方法，需要分别处理正常返回和异常退出。JDK 代理在接口入口统一判断监控条件，场地登记和图书借阅可以复用同一套处理逻辑。相应的限制是调用必须经过代理，目标对象内部的直接调用不会再次触发监控（X10）。

### P05 责任链模式

`LoggingInterceptor` 与 `TimingInterceptor` 分别处理日志和计时，通过 `proceed()` 继续调用。若把两项处理写在同一个代理方法中，少了一层调用，但每次调整日志和计时的嵌套顺序都要改动这段方法。拆开后，两个拦截器都要正确调用下一环，并在异常时执行退出逻辑（T09、T10）。

### P07 策略模式

直接在借阅服务里按身份返回天数只需一个条件分支。把规则交给 `StudentPolicy` 和 `TeacherPolicy` 后，调整学生借期只需修改学生策略。新增读者类型仍需扩展类型定义、路由和装配配置（B01）。

### P08 状态模式

`AvailableState`、`BorrowedState` 和 `MaintenanceState` 分别定义同一状态下的借还行为，避免在借出和归还两个方法中重复判断状态。代价是完整的转换关系分散在三个类中。表中的每一行对应一个状态类，B02、B05 同时检查允许的转换和拒绝后的状态。

借期策略由本次请求的读者身份决定。图书状态则保存在同一本 `Book` 中，前一次操作的结果直接影响下一次操作。学生归还图书后，教师能否借出取决于归还后的状态，借多久才取决于教师策略。

## 5. 代理边界复核

### 5.1 X10 自调用

`SelfCallingOperations` 同时公开 `helper` 和 `greet`。直接调用 `proxy.helper` 时，测试记录到 `log-enter → timer-start → helper-target → timer-end → log-exit`。这一步确认了 `helper` 本身具备增强条件。

调用 `proxy.greet` 时，目标内部的 `this.helper` 仍留下 `helper-target`，但整次调用只上报一次耗时。连续调用两次 `greet` 得到两组完整记录。未标注的 `plain` 和 `toString`、`hashCode`、`equals` 均未增加监控事件或计时次数。

### 5.2 X05 无接口的受监控对象

测试在同一个容器内登记 `NoInterfaceMonitoredBean` 和正常的问候服务。按名称 `invalidMonitored` 获取时，异常信息包含名称和实现类全名。改用类型查找仍抛出 `BeanCreationException`。随后调用 `Greeting.greet()` 得到 `hello`，说明前一次创建失败没有妨碍其他服务的使用。

## 6. 个人总结

### 实现与体会

我负责方法代理、两个拦截器、图书状态与借期策略，编写了 `ProxyFactoryTest` 和 `BookAndBorrowPolicyTest`，并绘制图 2 和图 4。复核 X10 时，我发现仅凭一次计时很难判断自调用是否绕过了代理。如果 `helper` 本身就不能被代理拦截，测试也会得到同样的次数。把它公开到业务接口后，我能对照同一个方法从两个入口执行时的记录。

图书状态测试也需要对照操作前后的结果。我在断言重复借阅抛出异常后，继续检查原书是否仍处于已借出状态。这样才能发现先改状态再抛异常的错误。

### AI 使用与核对

我用 AI 梳理代理和拦截器的分工，起草状态类、代理代码和测试，并辅助绘图和整理报告。我对照[接口与规范](../分工和接口文档/接口与规范.md)检查了方法签名和异常处理，将创建代理和实际调用时的注解判断统一到 `isMonitoredImplementation`，再用 `RecordingTraceSink` 核对事件顺序、耗时次数和自调用结果。

我还参照[设计模式核查记录](../Task_E/design-acceptance.md)逐项检查了四种模式的实现。在提交 `f35fc03` 上执行 `mvn -o -B clean verify`，83 次测试均通过。
