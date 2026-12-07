# Task A 实施与验收指南

从 `task_A` 分支的骨架提交 `8eef13a` 开工。本文的 Task A 指成员 A 的容器入口、注册扫描、访问统计和场地装配。组件扫描属于课程选做 B。当前基线只提供共享签名，部分方法仍抛 `UnsupportedOperationException`。共享签名、异常和归属见[接口与规范](../分工和接口文档/接口与规范.md)、[分工](../分工和接口文档/分工.md)、[并行开发说明](../开发说明/并行开发说明.md)和[任务说明](../task.md)。

## 先写测试与验收

在 JDK 21 下用 JUnit 5 编写测试。A 在 `edu.minispring.core` 同包用 `factoryBuilder` 注入记录型 `ManagedBeanFactory`，让替身持有传入的同一个注册表。替身按预设返回对象或抛出预先构造的异常，并记录两种获取和关闭的调用。每个测试使用独立 Context，通过测试名或 `@DisplayName` 关联用例编号。

| 编号 | A 分支可执行断言 |
| --- | --- |
| T01 | 注册实现接口的具体类，启动后按名称和接口分别获取，核对替身所收参数与返回引用。 |
| T12 | 名称和类型获取成功后保存 `(2,2,0)` 快照。再取未注册名称，替身抛预先构造的 `NoSuchBeanException`。断言新快照 `(3,2,1)`、旧快照不变且异常对象相同。 |
| T13 | 替身在获取服务时调用自身的依赖获取方法，记录一次外部请求和一次内部递归。外部统计为 `(1,1,0)`。真实作用域和代理由 E 验证。 |
| S01 | 父包扫描发现子包直接注解的具体类。未注解和抽象类不登记。扫描时构造计数为零。通过定义快照核对名称、实现类、作用域和顺序。 |
| S03 | 原注册冲突与批内冲突分别测试，均抛 `DuplicateBeanException` 且原快照不变。混合冲突中，让无冲突类全限定名排在冲突类之前；批内同名类放在两个子包。 |
| X01 | 第二次同名注册立即失败，原定义保留。 |
| X02 | 关闭后获取抛 `ContextStateException`，失败数加一，关闭后仍可读快照。 |
| X07 | NEW 中两个获取均抛 `ContextStateException`，统计为 `(2,0,2)`，替身无获取调用。启动后 register、scan、start 均抛同类异常，统计不变。启动前后构造计数均为零，首次获取后才增加。 |
| X11 | 反射核对五个注解均为 `RUNTIME`，`Component` 为 `TYPE`，`Qualifier` 为 `PARAMETER` 且提供 `String value()`，`Init`、`Destroy`、`Monitored` 均为 `METHOD`。其余四个注解无属性。 |
| X16 | RUNNING 中分别调用 `getBean((String) null)`、`getBean("  ")` 和 `getBean((Class<?>) null)`，各抛 `IllegalArgumentException` 且各计一次失败。扫描 `edu..bad` 抛同类异常。扫描一个没有候选的合法包前后，注册定义和统计快照相等。另检查错误状态优先于参数错误。 |

另用一个关闭时抛出指定异常的替身，断言第一次关闭原样传播异常、容器进入 CLOSED、第二次关闭不再调用工厂、统计快照仍可读。B 的 X06 单独验证真实工厂的逆序销毁和异常汇总。注册表可用直接断言核对按原名查找、类型候选顺序、新旧快照与只读性。

本线签收以 A 的用例全部实际执行通过、共享签名可编译、A 的生产实现无骨架占位为准。跨成员能力在合入后由 E 用真实实现验收。

| E 的用例 | 真实装配验收 |
| --- | --- |
| T01、T12–T13 | 按名和按接口获取。验证统计快照、异常、真实递归只计一次，以及代理和两种作用域的引用语义。 |
| S01 | 扫描后按名称和接口获取，确认构造器依赖已注入。 |
| S02 | 用两个独立 Context 比较扫描与显式注册，断言同组组件在两边均初始化一次，按接口获取代理，拦截事件顺序一致。 |
| S03 | 用真实查找确认原名称仍解析到显式注册的类，新候选没有部分注册。另测同批两个子包出现同简单类名，整批拒绝。 |
| T14、V01–V02 | 以 `A-801`、`教学楼 201`、`小林` 登记。记录为 `A-801:教学楼 201`，返回并发送 `场地已登记:A-801:教学楼 201`，登记和邮件各一次。两次按 `VenueOperations` 获取同一 JDK 代理。轨迹检查 `log-enter`、`timer-start`、`timer-end`、`log-exit` 的顺序，以单条登记和单次邮件验证目标执行次数。 |

B 独立负责场地 V01 单测和通知失败 X14。各项测试以断言和实际报告签收，失败、跳过或未执行均据实记录。

## 类和职责

| 位置 | A 的工作 |
| --- | --- |
| `minispring-core/src/main/java/edu/minispring/core` | Context、BeanFactory、统计记录、TraceSink、注解及框架异常声明。 |
| `core/internal` | BeanDefinition、非 final 的 BeanDefinitionRegistry、ManagedBeanFactory 声明、MetricsBeanFactory 和扫描实现。注册表可供 B 测试子类覆写。 |
| `demo-venue/src/main/java/edu/minispring/venue` | VenueAssembly、VenueDemo；业务类由 B 实现。 |
| `minispring-core/src/test/java` | 同包 Context 和扫描测试，测试夹具放独立包及子包。 |

E 维护父 POM、模块 POM、README 和跨模块测试，依赖变动由 E 合入。B 负责工厂、作用域、注入及生命周期。C 负责代理及拦截器。D 负责图书业务与装配。跨线缺陷交对应文件负责人修复。

## 注册表和扫描

1. 用 `LinkedHashMap<String, BeanDefinition>` 保存不可变定义。`register` 走 `registerAll` 的同一校验路径。将本批定义放在临时有序映射，遍历时验证参数和实现类型，并检查已有名称与批内名称。整批通过后才写入注册表。拒绝接口、抽象类和其他不可实例化类型，具体类的 public 构造器及生命周期约束留给 B 首次创建时检查。名称非空白后保留原字符串。
2. `findByName` 精确匹配，缺失抛 `NoSuchBeanException`。`findByType` 按 `type.isAssignableFrom(implementation)` 返回所有候选，由 B 判断缺失或歧义。`findByType` 与 `definitions` 返回注册顺序的只读快照，后续注册不改变旧快照。
3. `scan` 先检查 NEW，再检查包名。用 `SourceVersion.isName(basePackage, SourceVersion.RELEASE_21)` 或等价规则校验 Java 标识符，拒绝空白、空段和关键字。以同一个应用类加载器执行 `getResources(basePackage.replace('.', '/'))` 和 `Class.forName(binaryName, false, loader)`。对 `file:` URL 先转 URI 再转 `Path`，允许路径有空格及中文。用 try-with-resources 关闭 `Files.walk`，以包目录的相对路径构造二进制类名，跳过 `package-info.class` 等元数据。用 `getDeclaredAnnotation(Component.class)` 检查直接注解，排除接口与抽象类等不可实例化类型。构造器数量和回调签名仍由 B 在首次获取时检查。目录读取或候选加载失败应带上包名或类名报错，失败前不提交已扫描定义。
4. 对跨目录重复发现的同一全限定名先去重，再按全限定名排序，取简单类名首字符小写形成名称，scope 为 singleton，一次 `registerAll`。同简单类名的不同类仍应冲突。零候选成功。JAR、模块路径和自定义类加载器不在范围内。
5. 使用独立探针记录静态初始化和构造，避免测试提前读取组件静态字段。类字面量本身不触发初始化。夹具应编译至测试 classpath，扫描路径由类加载器解析。

## Context、统计与关闭

Context 持有同一个注册表和原始 `ManagedBeanFactory`。正式构造使用 `new DefaultBeanFactory(registry, new ProxyFactory(sink))`，测试构造器使用 `factoryBuilder.apply(registry)`。外部获取按 Context → `MetricsBeanFactory` → 私有 `BeanFactory` 委托 → 原始工厂的顺序执行。私有委托先判断 RUNNING，再校验参数，最后调用原始工厂的对应重载。NEW、CLOSED 和非法参数因此也进入失败统计。B 的递归查找留在原始工厂内部。

两个获取重载各只委托一次。可在 `finally` 统一按调用是否成功返回递增一个计数器，让异常沿原调用栈传播。总数由成功数和失败数相加。`getBeanAccessStats` 每次返回不可变记录。注册、扫描、启动、关闭和读取快照均不计数。

| 状态 | 注册、扫描、启动 | 获取 | 关闭 |
| --- | --- | --- | --- |
| NEW | 注册和扫描仅登记。`start()` 只切换到 RUNNING。 | 抛 `ContextStateException`，计一次失败。 | 先设为 CLOSED，再关闭原始工厂。 |
| RUNNING | 抛 `ContextStateException`。 | 校验后交给工厂，按结果计数。 | 先设为 CLOSED，再关闭原始工厂。 |
| CLOSED | 抛 `ContextStateException`。 | 抛 `ContextStateException`，计一次失败。 | 直接返回。 |

异常消息注明操作与当前状态。原始工厂负责销毁与自身引用清理，执行其 `close()` 后由 Context 在 `finally` 中清空 A 的定义表，即使销毁失败也保持 CLOSED。定义表的清理入口属于 A 的内部实现，可在 `BeanDefinitionRegistry` 增加内部使用的 `clear()`，不列入 B 的依赖契约。统计对象在关闭后仍可读取。

`TraceSink` 保留事件方法与默认空耗时回调，使 lambda 可用。无参 Context 的默认 sink 必须记录事件和纳秒；注入 sink 便于测试。C 的代理负责计时和事件顺序，A 不在 Context 中重复记录。

## 场地装配

两个 `VenueAssembly.createContext` 重载分别创建默认 Context 或 `new MiniApplicationContext(sink)`，再交给同一个私有装配方法。按表显式注册并调用 `start()`，返回处于 RUNNING 的 Context。

| Bean 名称 | 实现类 | 作用域 |
| --- | --- | --- |
| `venueStore` | `VenueStore` | `SINGLETON` |
| `campusNotice` | `CampusNoticeSender` | `SINGLETON` |
| `emailNotice` | `EmailNoticeSender` | `SINGLETON` |
| `venueService` | `VenueService` | `SINGLETON` |

`emailNotice` 与 B 的 `@Qualifier("emailNotice")` 一致。构造器注入和代理在工厂首次获取服务时完成。若注册或启动失败，捕获原异常并关闭已创建的 Context。若关闭抛出另一个异常，将其通过 `addSuppressed` 附到原异常，再原样抛出原异常。装配中直接构造服务会绕过 B 的注入和 C 的代理。

`VenueDemo.main` 使用 try-with-resources 管理 Context。用 `ctx.getBean(VenueOperations.class)` 获取服务，调用 `reserve("A-801", "教学楼 201", "小林")`，输出回执和 `getRegisteredCount()` 的结果。真实装配通过后，演示应输出该回执和登记数 `1`。通知内容、仓储记录、引用身份和代理轨迹以 E 的集成断言验收。

## 执行和交接

先落地测试夹具和断言，再实现注册表及 Context 状态、统计与扫描。各部分通过专项测试后实现 `VenueAssembly` 和 `VenueDemo`，通过编译核对与 B、C 的接口，最后交 E 做真实装配验证。

从 PowerShell 进入项目根目录，确认 Maven 实际使用 JDK 21。第一条 Maven 构建命令编译 A 的场地装配及其依赖，第二条仅运行 A 的核心测试。

```powershell
Set-Location -LiteralPath 'F:\software_design\期末作业'
git branch --show-current
mvn -version
mvn -pl demo-venue -am -DskipTests test-compile
mvn -pl minispring-core '-Dtest=MiniApplicationContextTest,ComponentScannerTest' test
```

相关实现合入后，E 可先定向运行真实容器与场地集成测试，再跑全量验收。

```powershell
mvn -pl minispring-tests -am '-Dtest=CoreIntegrationTest,VenueIntegrationTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
mvn clean verify
```

定向执行后核对两个集成类都出现在 `minispring-tests/target/surefire-reports` 中。场地运行入口可在真实实现合入并完成编译后从根目录演示。

```powershell
java -cp 'demo-venue/target/classes;minispring-core/target/classes' edu.minispring.venue.VenueDemo
```

向 B 交付注册表查询和工厂声明，向 C 交付 `TraceSink`，向 E 交付场地入口及 D06 验收证据。每个编号提供 JUnit 类与方法、命令、执行结果和报告路径，记录实际执行、失败、错误和跳过数量。改动共享签名前由文件所有者与调用方确认，再同步受影响的测试。模块 POM、README 和跨模块测试由 E 维护。

A 主笔问题模型、结构模型和模块依赖图，覆盖 D02、D03 中属于 A 的内容。问题模型说明容器解决的重复实例创建与依赖装配工作。结构模型说明两个 demo 各自依赖 core、集成测试依赖三个生产模块，场地仅用 core 公开入口，注册和扫描共用注册表及工厂。Bean 获取计算模型和创建时序由 B 主笔，框架核心图和 AOP 时序由 C 主笔。A 提供状态、统计及装配片段供对接。

P03 外观用 `MiniApplicationContext` 的注册、启动、获取与关闭说明业务入口，证据为 T01、T14。P06 装饰器用 `MetricsBeanFactory.getBean` 说明如何在工厂外统计请求并保留返回值与异常，证据为 T12、T13。两处均写明所解决的问题、具体类和方法、可观察行为、直接替代方案及收益与代价。D05 按实际工作记录个人任务、贡献和体会，并向 E 提供工具使用与人工核对证据。
