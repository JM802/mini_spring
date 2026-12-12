# MiniSpring 框架设计与场地应用装配

## 问题模型

场地登记要把登记记录写入仓储，再向负责人发送回执。图书借阅也需要仓储和通知组件，但借期取决于读者身份，能否借出取决于图书状态。两个应用各自决定业务规则，却都要选择接口实现、按依赖顺序创建对象，并在多次调用之间共享仓储。若在每个入口手工组装对象，入口就要了解服务构造器及其各级依赖。两次登记若分别创建仓储，第二次查询还会遗漏第一次的记录。

MiniSpring 把对象的创建和管理集中到容器中。应用决定登记哪些实现、使用哪种作用域，以及哪些方法需要监控。容器按这些配置装配对象，业务服务通过接口调用协作组件。

| 需求 | 框架职责 | 应用职责 |
| --- | --- | --- |
| 注册 | 保存名称、实现类和作用域，拒绝重名定义 | 在装配入口登记组件，或指定扫描包 |
| 依赖装配 | 按构造器参数类型查找候选，按限定名称消除歧义 | 声明所需接口，在多个通知实现中指定邮件渠道 |
| 作用域 | 在同一容器内按定义复用单例，每次获取原型时创建新实例 | 为需要共享登记记录的仓储选择单例 |
| 生命周期 | 注入后执行初始化，关闭时按成功初始化的逆序销毁单例 | 用注解声明回调，在应用结束时关闭容器 |
| 透明增强 | 通过 JDK 动态代理为标注的方法记录日志和耗时 | 在实现方法上标注 `@Monitored`，通过业务接口调用 |

## 结构模型

![图 1 模块结构与依赖方向图](figures/模块依赖图.png)

**图 1　模块结构与依赖方向图**

图 1 的箭头从使用方指向其 Maven 依赖。父工程统一管理构建配置。两个业务模块分别依赖 `minispring-core`，彼此独立。`minispring-tests` 在测试范围内引入三个生产模块，用真实容器验证业务装配。生产模块均不依赖测试模块。

| 模块 | 职责与主要协作对象 |
| --- | --- |
| [minispring-core](../minispring-core/pom.xml) | `MiniApplicationContext` 提供公开入口，注册表保存定义，工厂解析依赖并创建对象，`ProxyFactory` 为受监控的服务生成代理。 |
| [demo-venue](../demo-venue/pom.xml) | `VenueAssembly` 配置服务、仓储和通知组件。`VenueService` 实现 `VenueOperations`，调用仓储保存登记记录，再通过 `NoticeSender` 发送回执。 |
| [demo-library](../demo-library/pom.xml) | `LibraryAssembly` 装配借阅服务、仓储、借期策略和事件监听器。业务层处理图书状态变化与借阅通知。 |
| [minispring-tests](../minispring-tests/pom.xml) | `CoreIntegrationTest` 检查真实工厂的获取与注入行为，`VenueIntegrationTest` 核对登记、邮件和代理调用。 |

容器管理需要装配和复用的组件，如 `VenueStore`、`LibraryService` 和借期策略。业务代码直接创建表示具体图书、借阅请求和借阅记录的 `Book`、`BorrowRequest` 和 `BorrowRecord`。同一个借阅服务可以处理多份请求，每份请求保留各自的业务数据。

框架通过注册时传入的类和构造器参数解析依赖。若核心模块直接引用 `VenueService`，就会与已经依赖核心的场地模块形成循环依赖。业务模块通过公开的上下文、注解和作用域类型接入框架。工厂内部调整缓存或统计方式时，业务服务的构造器和调用方式保持不变。

## 显式注册与组件扫描

[MiniApplicationContext](../minispring-core/src/main/java/edu/minispring/core/MiniApplicationContext.java) 在 `NEW` 状态接收定义。显式注册时，应用调用 `register(name, implementation, scope)` 指定名称、实现类和作用域。上下文把三项信息封装为 `BeanDefinition`。场地应用以这种方式指定 `emailNotice`，使注册名称与构造器的限定名称一致。

调用 `scan(basePackage)` 时，[ComponentScanner](../minispring-core/src/main/java/edu/minispring/core/internal/ComponentScanner.java) 校验包名，递归读取普通编译输出目录中指定包和子包的类文件。扫描器按全限定类名去重、排序，再用 `Class.forName(name, false, loader)` 加载类，避免触发静态初始化。扫描器选取直接标注 `@Component` 的具体类，将简单类名的首字符转为小写，默认登记为单例。例如，`URLService` 对应的名称为 `uRLService`。

两种入口共用 [BeanDefinitionRegistry](../minispring-core/src/main/java/edu/minispring/core/internal/BeanDefinitionRegistry.java)。单条注册与批量注册都由 `registerAll` 校验。注册表先检查已有名称和批内名称，全部通过后才写入。若两个子包各有一个同名组件，整批注册失败，先前登记的定义仍可查询。S03 覆盖了批内重名及与显式注册重名两种情况。

`start()` 将上下文切换到 `RUNNING`。首次获取时，`DefaultBeanFactory` 按名称精确查找，或按实现类对请求类型的可赋值关系筛选候选。工厂根据作用域决定复用还是新建，创建时解析构造器依赖、注入并执行初始化，再按监控配置生成代理。若扫描器直接实例化组件，就会绕过工厂的作用域管理、构造器注入、初始化回调和代理创建。S01 验证了首次获取时的延迟创建和注入。S02 用两个独立容器对比两种注册方式，组件各初始化一次，代理的拦截顺序一致。

## Bean 访问统计

统计单位是应用对上下文发起的一次 `getBean` 调用。按名称和按类型获取各计一次。上下文先把请求交给 [MetricsBeanFactory](../minispring-core/src/main/java/edu/minispring/core/internal/MetricsBeanFactory.java)，再由被包装的 `BeanFactory` 检查容器状态和参数，最后调用原始工厂。这个顺序使启动前、关闭后以及参数非法的获取请求都计入失败数。

两个重载在委托正常返回后标记成功，在 `finally` 中调用 `record`，每次只增加成功数或失败数中的一项。`getBeanAccessStats()` 返回不可变快照，满足 `totalRequests = successfulRequests + failedRequests`。工厂内部递归解析依赖时直接使用原始工厂。注册、扫描、启动、关闭和读取快照均不增加请求数。

| 测试 | 调用与结果 |
| --- | --- |
| T12 | 按名称和接口各成功获取一次，快照为（总数 2，成功 2，失败 0）。再查询缺失名称时，原异常传给调用方，新快照为（总数 3，成功 2，失败 1），旧快照保持原值。 |
| T13 | 单元测试中，工厂替身收到两次调用，外部统计为一次成功。集成测试中，真实工厂递归装配依赖时也只计一次外部请求，单例复用、原型创建和代理拦截顺序均保持原有行为。 |
| X02、X07、X16 | 关闭后获取计一次失败，启动前两次获取计两次失败。运行时分别传入值为 `null` 的名称、空白名称和值为 `null` 的类型，共计三次失败。 |

访问统计的实现集中在核心模块的工厂包装、上下文装配和快照接口中。两个业务模块沿用原有的获取方式。业务方法的耗时由代理上报，调用一次已取得的服务不会额外增加 Bean 获取次数。

## 场地应用装配

[VenueAssembly.createContext](../demo-venue/src/main/java/edu/minispring/venue/VenueAssembly.java) 创建上下文，默认入口使用日志记录事件和耗时，测试入口接收指定的 `TraceSink`。两个入口都调用 `assemble`，按表中顺序显式注册四个单例，再调用 `start()` 返回运行中的容器。

| Bean 名称 | 实现类 | 装配用途 |
| --- | --- | --- |
| `venueStore` | `VenueStore` | 保存登记记录，供服务查询登记数 |
| `campusNotice` | `CampusNoticeSender` | 提供校园通知实现 |
| `emailNotice` | `EmailNoticeSender` | 提供场地服务选用的模拟邮件实现 |
| `venueService` | `VenueService` | 通过 `VenueOperations` 提供登记与计数操作 |

[VenueDemo](../demo-venue/src/main/java/edu/minispring/venue/VenueDemo.java) 调用 `context.getBean(VenueOperations.class)`。工厂为 [VenueService](../demo-venue/src/main/java/edu/minispring/venue/VenueService.java) 注入仓储。两个通知组件都实现了 `NoticeSender`，构造器参数上的 `@Qualifier("emailNotice")` 指定邮件实现。`reserve` 标有 `@Monitored`，工厂向调用方返回实现业务接口的 JDK 动态代理。

T14 和 V01 使用活动编号 `A-801`、场地 `教学楼 201` 和负责人 `小林`。服务保存一条 `A-801:教学楼 201`，向小林发送一次模拟邮件，邮件内容和返回值均为 `场地已登记:A-801:教学楼 201`。登记数为 1，代理上报一次耗时。V02 再次按接口获取服务，返回同一代理，调用仍触发监控。

演示入口通过 try-with-resources 关闭容器。若注册或启动失败，装配方法主动关闭上下文，并将关闭时产生的另一异常附加到原异常上。上下文先进入 `CLOSED`，再关闭工厂，最后清空注册表。重复关闭直接返回。

## 设计模式

### P03 外观模式

若应用直接调用注册表、工厂和代理工厂，每个入口都要组织这些对象并维护启动与关闭顺序。`MiniApplicationContext` 将这些操作集中到同一个公开入口。场地应用通过 `register` 登记定义，调用 `start` 后按接口获取服务，结束时由 `close` 释放资源。T01 中按名称和接口取得同一单例，T14 中场地入口通过相同的获取接口取得带监控的服务。

外观减少了应用对框架内部类型的依赖。增加统计功能时，维护者需要同时检查上下文中两个获取重载的委托路径，确保按名称和按接口获取遵守相同的状态检查与计数规则。

### P06 装饰器模式

若把计数直接写进 `DefaultBeanFactory` 的查找逻辑，就要在递归解析时区分外部请求与内部依赖。`MetricsBeanFactory` 实现 [BeanFactory](../minispring-core/src/main/java/edu/minispring/core/BeanFactory.java)，以组合方式持有同接口的 `delegate`。它把获取请求委托给原有实现，保留返回引用和异常对象，只在调用结束时记录结果。

装饰器增加了一层委托，装配时还要保证只有外部获取经过这一层。这样，统计规则可以独立调整，工厂继续负责对象创建和复用。T12 检查失败计数和异常对象，T13 检查递归获取次数、作用域和代理行为。装饰器统计获取 Bean 的请求，JDK 代理拦截取得 Bean 之后的业务方法调用。

## 个人总结

### 实现与体会

我负责容器入口、定义注册与扫描、Bean 访问统计和场地应用装配，编写了上下文与扫描测试。设计统计功能时，我让工厂替身在获取服务时递归查找一次依赖。若按查找次数计数，给服务增加一个构造器依赖就会改变外部请求数。我把统计放在上下文的外部获取路径上，再用 T13 同时检查工厂调用次数和统计快照。

扫描测试中，我把无冲突的组件排在重名组件之前。若注册表边检查边写入，即使最后抛出重名异常，前面的组件也已经生效。为此，我在 S03 中同时检查异常和注册前后的定义快照。测试失败路径时，我会把操作结束后应保留的状态也写进断言。

### AI 使用与核对

我使用 AI 辅助梳理任务 A 的需求，将接口规范整理成容器在注册、启动、获取和关闭各阶段允许执行的操作，并逐项核对异常处理和计数规则。设计容器结构时，我借助 AI 分析上下文、注册表和工厂之间的调用关系，确定显式注册与组件扫描共用一份注册表，Bean 的创建和依赖解析统一交给工厂。

在代码实现中，我用 AI 生成组件扫描、批量注册、访问统计和场地装配的代码草稿，再对照接口约定核对调用顺序。以访问统计为例，我把 `MetricsBeanFactory` 放在上下文的两个 `getBean` 入口与状态检查之间。这样，启动前或关闭后的获取请求会计入失败次数，工厂内部递归查找依赖则不会重复计数。

我还使用 AI 辅助编写重名注册、递归获取和关闭异常等测试，并结合断言和异常堆栈调试代码。分支联调时，场地示例在获取 `VenueOperations` 时抛出 `UnsupportedOperationException`。我先核对四个 Bean 的注册名称和容器状态，再沿调用栈定位到当时尚未实现的 `DefaultBeanFactory.getBean(Class)`。工厂实现合入后，我对照[场地集成测试](../minispring-tests/src/test/java/edu/minispring/tests/VenueIntegrationTest.java)和[测试记录](../Task_E/evidence/test-results.csv)，确认两次获取返回同一代理，登记记录和邮件各新增一条，邮件内容与回执一致。
