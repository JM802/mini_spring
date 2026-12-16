# MiniSpring 测试验收记录（成员 E）

## 1. 验收依据和范围

本次验收依据[任务书](../task.md)和[接口与规范](../分工和接口文档/接口与规范.md)中的测试要求。四个模块共执行 83 次测试，全部通过。

本次核对涉及 T01–T18、V01–V02、L01–L08、B01–B07、S01–S03、X01–X16，共 54 个验收编号。核对时，先检查测试方法中的断言是否覆盖相应要求，再根据 Surefire XML 中的 `testcase` 确认各次执行结果。设计模式（P01–P11）和文档交付（D01–D09）另行验收。

## 2. 环境与执行记录

| 项目 | 实际记录 |
| --- | --- |
| 测试版本 | `f015b0092bcffbd9d9441a191fd95bea5fd86b8b` |
| 分支 | `task_E` |
| 操作系统 | Windows 11 amd64 |
| JDK | Eclipse Adoptium 21.0.13.1（依据 Surefire XML） |
| Maven | 3.9.16 |
| JUnit / Mockito | 5.11.4 / 5.14.2（依据父 POM） |
| 实际执行命令 | `mvn -o -B "-Dstyle.color=never" -l Task_E/evidence/minispring-verify-f015b00.tmp clean verify` |
| 执行结束时间（北京时间） | 2026-12-13 16:56:15 |
| 构建总耗时 | 10.512 s |
| Maven 结果 | BUILD SUCCESS，退出码 0 |
| 初次验收 | 2026-12-11 14:48:32，76 次测试全部通过。当前目录仅保留最新回归日志 |
| 全量回归日志 | [acceptance.log](acceptance.log) 保存本次 Maven 输出，采用 UTF-8 编码 |
| 测试清单 | [evidence/test-results.csv](evidence/test-results.csv) 从本次 Surefire XML 提取模块、测试类、方法、结果、耗时和报告路径，省略环境属性 |

本次在项目工作区使用本地 Maven 依赖缓存离线构建。日志保留了 Mockito、JVM 类数据共享（CDS）和测试模块空 JAR 的警告，构建正常完成。最终源码 ZIP 解压后的构建与演示仍待复验。

## 3. 测试执行统计

| 模块 | 执行 | 通过 | 失败 | 错误 | 跳过 |
| --- | ---: | ---: | ---: | ---: | ---: |
| minispring-core | 37 | 37 | 0 | 0 | 0 |
| demo-venue | 2 | 2 | 0 | 0 | 0 |
| demo-library | 21 | 21 | 0 | 0 | 0 |
| minispring-tests | 23 | 23 | 0 | 0 | 0 |
| 合计 | 83 | 83 | 0 | 0 | 0 |

`minispring-tests` 的 23 次执行包括 3 次基线契约检查、10 次核心集成、2 次场地集成和 8 次图书集成，与 12 月 11 日的复测相同。此次增加的 5 次执行全部来自核心模块，见第 6 节。参数化用例按 Surefire XML 中的实际执行次数计数。

## 4. 测试类与报告索引

第 5、6 节用 `Rxx#测试方法` 标明证据来源。按代号可在下表查到测试源码和对应的 Surefire XML。参数化方法在 XML 中带有参数类型和序号，例如 `rejectsUnavailableBooksBeforeRouting(BookStatus)[1]` 和 `[2]`。验收时逐次核对了这些执行结果。`mvn clean` 会清理原始报告，CSV 保留了本轮逐次执行的记录。

| 代号 | 负责人 | 测试类与源码 | Surefire XML（相对项目根目录） |
| --- | --- | --- | --- |
| R01 | A | [MiniApplicationContextTest](../minispring-core/src/test/java/edu/minispring/core/MiniApplicationContextTest.java) | `minispring-core/target/surefire-reports/TEST-edu.minispring.core.MiniApplicationContextTest.xml` |
| R02 | A | [ComponentScannerTest](../minispring-core/src/test/java/edu/minispring/core/ComponentScannerTest.java) | `minispring-core/target/surefire-reports/TEST-edu.minispring.core.ComponentScannerTest.xml` |
| R03 | B | [DefaultBeanFactoryTest](../minispring-core/src/test/java/edu/minispring/core/internal/DefaultBeanFactoryTest.java) | `minispring-core/target/surefire-reports/TEST-edu.minispring.core.internal.DefaultBeanFactoryTest.xml` |
| R04 | C | [ProxyFactoryTest](../minispring-core/src/test/java/edu/minispring/core/internal/ProxyFactoryTest.java) | `minispring-core/target/surefire-reports/TEST-edu.minispring.core.internal.ProxyFactoryTest.xml` |
| R05 | B | [VenueServiceTest](../demo-venue/src/test/java/edu/minispring/venue/VenueServiceTest.java) | `demo-venue/target/surefire-reports/TEST-edu.minispring.venue.VenueServiceTest.xml` |
| R06 | C | [BookAndBorrowPolicyTest$B01BorrowPolicyRouting](../demo-library/src/test/java/edu/minispring/library/BookAndBorrowPolicyTest.java) | `demo-library/target/surefire-reports/TEST-edu.minispring.library.BookAndBorrowPolicyTest$B01BorrowPolicyRouting.xml` |
| R07 | C | [BookAndBorrowPolicyTest$B02BorrowStateCheck](../demo-library/src/test/java/edu/minispring/library/BookAndBorrowPolicyTest.java) | `demo-library/target/surefire-reports/TEST-edu.minispring.library.BookAndBorrowPolicyTest$B02BorrowStateCheck.xml` |
| R08 | C | [BookAndBorrowPolicyTest$B05GiveBackStateCheck](../demo-library/src/test/java/edu/minispring/library/BookAndBorrowPolicyTest.java) | `demo-library/target/surefire-reports/TEST-edu.minispring.library.BookAndBorrowPolicyTest$B05GiveBackStateCheck.xml` |
| R09 | D | [LibraryServiceTest](../demo-library/src/test/java/edu/minispring/library/LibraryServiceTest.java) | `demo-library/target/surefire-reports/TEST-edu.minispring.library.LibraryServiceTest.xml` |
| R10 | D | [SmsNoticeAdapterTest](../demo-library/src/test/java/edu/minispring/library/SmsNoticeAdapterTest.java) | `demo-library/target/surefire-reports/TEST-edu.minispring.library.SmsNoticeAdapterTest.xml` |
| R11 | E | [BaselineContractTest](../minispring-tests/src/test/java/edu/minispring/tests/BaselineContractTest.java) | `minispring-tests/target/surefire-reports/TEST-edu.minispring.tests.BaselineContractTest.xml` |
| R12 | E | [CoreIntegrationTest](../minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java) | `minispring-tests/target/surefire-reports/TEST-edu.minispring.tests.CoreIntegrationTest.xml` |
| R13 | E | [VenueIntegrationTest](../minispring-tests/src/test/java/edu/minispring/tests/VenueIntegrationTest.java) | `minispring-tests/target/surefire-reports/TEST-edu.minispring.tests.VenueIntegrationTest.xml` |
| R14 | E | [LibraryIntegrationTest](../minispring-tests/src/test/java/edu/minispring/tests/LibraryIntegrationTest.java) | `minispring-tests/target/surefire-reports/TEST-edu.minispring.tests.LibraryIntegrationTest.xml` |
| R15 | C | [ProxyFactoryPackageAccessTest](../minispring-core/src/test/java/edu/minispring/core/ProxyFactoryPackageAccessTest.java) | `minispring-core/target/surefire-reports/TEST-edu.minispring.core.ProxyFactoryPackageAccessTest.xml` |

## 5. 逐项验收矩阵

表中“JUnit 结果”记录测试方法的运行结果，“验收结论”说明断言是否覆盖该编号的主要要求。初次核查发现的 3 处证据缺口已补齐，54 个编号均通过核查，待负责人复核签收。

### 5.1 框架及集成测试（T01–T18）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| T01 | 按名称和接口取得同一单例，调用问候方法返回 `hello` | `R01#T01_T12_delegationAndSnapshots`、`R12#findsRegisteredBeanByNameAndInterface` | PASS | 通过 |
| T02 | 两次获取同一单例，构造、初始化和增强各执行一次 | `R03#singletonReusesSameReferenceAndInitializesOnce` | PASS | 通过 |
| T03 | 两次获取原型得到不同对象，每个对象各初始化一次 | `R03#prototypeCreatesAndInitializesFreshInstanceEachTime` | PASS | 通过 |
| T04 | 注入的单例与直接获取的单例引用相同。单例始终持有构造时注入的那个原型 | `R03#injectsSingletonAndFixesPrototypeInsideSingleton` | PASS | 通过 |
| T05 | 同一接口有多个候选且缺少 `@Qualifier` 时，工厂抛出 `AmbiguousBeanException` | `R03#throwsAmbiguousBeanExceptionWhenMultipleCandidatesWithoutQualifier` | PASS | 通过 |
| T06 | 限定名选中指定依赖。名称缺失时抛出 `NoSuchBeanException`，类型不符时抛出 `BeanTypeException` | `R03#qualifierSelectsTargetOrFailsOnMissingNameOrTypeMismatch` | PASS | 通过 |
| T07 | 连续两次查找都报告循环路径 `A→B→A`，随后仍能获取无关 Bean | `R03#detectsCircularDependencyTwiceAndRecoversForUnrelatedBean` | PASS | 通过 |
| T08 | 依赖先初始化，原始对象按初始化的逆序销毁。重复调用 `close` 不会再次销毁 | `R03#initializesInDependencyOrderAndDestroysRawTargetsInReverseOnce` | PASS | 通过 |
| T09 | 日志与计时依次开始，目标执行一次，计时先于日志结束。耗时只上报一次且非负 | `R04#t09MonitoredInvocationProducesFullTrace`、`R12#injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup` | PASS | 通过 |
| T10 | 调用方收到目标抛出的同一个运行时异常。计时和日志依次退出，耗时上报一次 | `R04#t10RuntimeExceptionPropagatesUnchanged` | PASS | 通过 |
| T11 | 按接口注入的 JDK 代理与容器返回的代理相同，调用触发监控。按实现类获取时抛出 `BeanTypeException` | `R12#injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup` | PASS | 通过 |
| T12 | 两次成功后，快照为 `(2, 2, 0)`。一次失败后，新快照为 `(3, 2, 1)`，旧快照保持原值，调用方收到原异常 | `R01#T01_T12_delegationAndSnapshots`、`R12#countsExternalLookupsAndKeepsOlderSnapshotsUnchanged` | PASS | 通过 |
| T13 | 递归装配只计一次外部请求。接入统计前后，单例复用、原型创建和代理调用顺序一致 | `R01#T13_internalRecursiveCallCountsOnlyExternalRequest`、`R12#countsRecursiveLookupOnceAndPreservesFactorySemantics` | PASS | 通过 |
| T14 | 通过场地装配入口登记一次，仓储增加一条记录，邮件正文与回执相同，监控记录完整 | `R13#reservesVenueAndSendsEmailThroughTheContainer` | PASS | 通过 |
| T15 | 学生借期为 14 天，教师为 30 天。成功借阅后图书转为已借出，拒借时记录和事件保持原样 | `R09#borrowsForStudentAndTeacher`、`R09#rejectsUnavailableBooksBeforeRouting`、`R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`、`R14#teacherBorrowsForThirtyDays`、`R14#rejectsBorrowingAnAlreadyBorrowedBook`、`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| T16 | 借阅成功时审计和通知各执行一次，拒借时记录、审计和通知均无新增 | `R09#borrowsForStudentAndTeacher`、`R09#rejectsUnavailableBooksBeforeRouting`、`R14#rejectsBorrowingAnAlreadyBorrowedBook`、`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| T17 | 模拟短信客户端收到一次原始收件人和正文。用 Mockito 令客户端返回 `false` 时，适配器抛出 `NoticeSendException` | `R10#forwardsRecipientAndMessageToLegacyClient`、`R10#throwsNoticeSendExceptionWhenLegacyClientRejectsMessage` | PASS | 通过 |
| T18 | 两个独立容器分别使用邮件和短信。两次借阅均成功，收件人、正文和监控顺序一致 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`、`R14#studentBorrowsThroughMonitoredServiceAndReceivesSms` | PASS | 通过 |

### 5.2 场地业务（V01–V02）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| V01 | 小林将活动 `A-801` 登记在教学楼 201。仓储新增一条记录，登记数为 1，邮件正文与回执相同 | `R05#reservesVenueAndSendsNoticeWithReadOnlySnapshots`、`R13#reservesVenueAndSendsEmailThroughTheContainer` | PASS | 通过 |
| V02 | 两次获取返回同一个单例代理，通过第二次取得的 JDK 代理调用服务仍触发监控 | `R13#returnsTheSameMonitoredSingletonProxy` | PASS | 通过 |

### 5.3 图书业务（L01–L08）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| L01 | 学生借阅可借图书，借期为 14 天。图书转为 `BORROWED`，新增一条记录，审计和通知各执行一次 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |
| L02 | 教师借阅可借图书，借期为 30 天。图书转为 `BORROWED`，新增一条记录，审计和通知各执行一次 | `R14#teacherBorrowsForThirtyDays` | PASS | 通过 |
| L03 | 重复借阅被拒，图书状态、原借阅记录、审计和通知均保持原样 | `R14#rejectsBorrowingAnAlreadyBorrowedBook` | PASS | 通过 |
| L04 | 维修中的图书拒绝借阅，状态保持原样，记录、审计和通知均为空 | `R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| L05 | 已借出的图书归还后恢复为 `AVAILABLE`，可再次借出。归还可借或维修中的图书时，操作被拒且状态保持原样 | `R14#returnsBorrowedBookAndMakesItAvailableForTheNextLoan`、`R14#rejectsReturningABookThatIsNotBorrowed` | PASS | 通过 |
| L06 | 通过 `LibraryOperations` 代理借书，业务执行一次，日志与计时按顺序退出，耗时上报一次 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |
| L07 | 装配短信适配器后，客户端只收到一条消息，收件人和正文均与请求相符 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesSms` | PASS | 通过 |
| L08 | 模拟客户端返回 `false` 时，适配器抛出 `NoticeSendException`。客户端只调用一次，`NoticeSender` 的公开签名保持原样 | `R10#throwsNoticeSendExceptionWhenLegacyClientRejectsMessage`、`R11#demoAssemblyAndOperationsUseSharedContracts` | PASS | 通过 |

### 5.4 图书规则（B01–B07）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| B01 | 路由每次按读者身份选择策略，学生和教师策略分别返回 14 天和 30 天 | `R06#policiesReturnExpectedLoanDays`、`R06#routerReturnsMatchingPolicyInstance`、`R09#borrowsForStudentAndTeacher` | PASS | 通过 |
| B02 | `Book` 只允许借出 `AVAILABLE` 图书，其余两种状态下拒绝借阅并保留原状态 | `R07#availableBookCanBeBorrowed`、`R07#borrowedBookRejectsBorrow`、`R07#maintenanceBookRejectsBorrow` | PASS | 通过 |
| B03 | 借出后图书转为 `BORROWED`，记录包含 `readerId`、`bookId` 和 `loanDays` | `R09#borrowsForStudentAndTeacher`、`R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`、`R14#teacherBorrowsForThirtyDays` | PASS | 通过 |
| B04 | 已借出和维修中的图书均在选择策略前拒借。路由调用次数为零，状态、记录和事件保持原样 | `R09#rejectsUnavailableBooksBeforeRouting`、`R14#rejectsBorrowingAnAlreadyBorrowedBook`、`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| B05 | 已借出的图书可以归还并再次借出。其余两种状态下归还被拒 | `R08#borrowedBookCanBeReturnedAndBorrowedAgain`、`R08#availableBookRejectsGiveBack`、`R08#maintenanceBookRejectsGiveBack`、`R14#returnsBorrowedBookAndMakesItAvailableForTheNextLoan`、`R14#rejectsReturningABookThatIsNotBorrowed` | PASS | 通过 |
| B06 | 借阅成功后同步发布事件，通知和审计各执行一次。拒借时不发布成功事件 | `R09#borrowsForStudentAndTeacher`、`R09#rejectsUnavailableBooksBeforeRouting` | PASS | 通过 |
| B07 | 通过容器提供的 `LibraryOperations` 代理调用 `borrow`，业务执行一次，监控事件按预期顺序出现 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |

### 5.5 组件扫描（S01–S03）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| S01 | 递归扫描子包时跳过抽象类和未标注组件的类。扫描与启动期间不构造对象，首次获取时完成构造和注入 | `R02#S01_discoveryIsSortedAndDoesNotInitialize`、`R12#scansChildPackageAndInjectsDiscoveredBeanLazily` | PASS | 通过 |
| S02 | 扫描注册和显式注册的组件均只初始化一次，依赖注入、代理行为和拦截顺序一致 | `R12#scannedAndExplicitBeansHaveEquivalentLifecycleAndAop` | PASS | 通过 |
| S03 | 扫描结果与已有定义重名或同批子包出现重名时，整批注册失败，已有定义仍可查询 | `R02#S03_existingConflictIsAtomic`、`R02#S03_batchConflictIsAtomic`、`R12#scanCollisionPreservesExistingRegistrationAndRejectsOtherCandidates`、`R12#scanCollisionBetweenChildPackagesRejectsTheWholeBatch` | PASS | 通过 |

### 5.6 异常与边界（X01–X16）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| X01 | 注册重名组件立即抛出异常，注册表快照保持原样 | `R01#X01_duplicateRetainsOriginal` | PASS | 通过 |
| X02 | 容器关闭后获取 Bean 抛出异常，失败次数增加 1 | `R01#X02_closedGetCountsFailure` | PASS | 通过 |
| X03 | 获取未注册类型时抛出 `NoSuchBeanException`，已有组件的构造次数为 0 | `R03#throwsNoSuchBeanExceptionForUnregisteredTypeWithoutConstructing` | PASS | 通过 |
| X04 | 存在多个公开构造器时抛出 `BeanCreationException`，构造次数为 0 | `R03#rejectsMultiplePublicConstructorsBeforeConstruction` | PASS | 通过 |
| X05 | 按名称和类型获取无接口的受监控 Bean 均抛出 `BeanCreationException`。异常信息标明对应 Bean，其他 Bean 仍可获取 | `R04#x05MonitoredWithoutInterfacesFails`、`R12#rejectsMonitoredBeanWithoutInterface` | PASS | 通过 |
| X06 | 容器按 C、B、A 的顺序销毁单例。某个回调失败后仍继续清理，重复关闭不会再次执行回调 | `R03#continuesReverseDestructionWhenOneDestroyFailsAndThrowsAggregatedException` | PASS | 通过 |
| X07 | `NEW` 状态下两次获取均计为失败。进入 `RUNNING` 后拒绝注册、扫描和再次启动，首次获取时才构造对象 | `R01#X07_stateBeforeArgumentsAndLazyCreation`、`R12#countsRecursiveLookupOnceAndPreservesFactorySemantics` | PASS | 通过 |
| X08 | 首次构造或 `@Init` 失败后，第二次获取重新创建并缓存成功实例，构造次数为 2 | `R03#retriesSingletonCreationAfterConstructorOrInitFailure` | PASS | 通过 |
| X09 | 不同容器中的同名单例各自复用，跨容器引用不同。关闭时各单例销毁一次，两个原型的销毁次数均为 0 | `R03#isolatesSingletonsPerFactoryAndDoesNotDestroyPrototypes`、`R12#isolatesContextsAndDoesNotDestroyPrototype` | PASS | 通过 |
| X10 | 通过代理调用 `helper` 触发完整拦截链。连续两次调用 `greet` 时，内部自调用均未额外计时。未标注方法和 `Object` 方法不触发增强 | `R04#x10UnmonitoredSelfCallAndObjectMethodsAreNotEnhanced` | PASS | 通过 |
| X11 | 反射检查五个注解的 `RUNTIME` 保留策略、`@Target` 声明及 `@Qualifier` 的属性类型 | `R02#X11_annotationContracts` | PASS | 通过 |
| X12 | 短信客户端只调用一次，返回 `false` 后抛出通知异常。图书仍为 `BORROWED`，借阅记录和审计各有一条 | `R09#preservesBorrowWhenSmsFails` | PASS | 通过 |
| X13 | 六类非法或重复声明的生命周期回调均在构造前被拒，合法回调各执行一次 | `R03#validatesLifecycleAnnotationsBeforeConstructionAndExecutesValidPairOnce` | PASS | 通过 |
| X14 | 发送通知前已保存记录。通知仅尝试一次，调用方收到原异常，登记数仍为 1 | `R05#preservesSavedRecordAndPropagatesExactExceptionWhenNoticeFails` | PASS | 通过 |
| X15 | 请求缺失、标识空白或身份缺失时，服务在访问仓储前拒绝请求。查无此书时抛出 `BookNotFoundException`，记录和事件均无新增 | `R09#validatesBorrowBeforeLookingUpBooks`、`R09#rejectsUnknownBookWithoutSideEffects` | PASS | 通过 |
| X16 | 三次非法获取均计为失败。非法扫描抛出异常，扫描空包后定义和统计值保持原样 | `R01#X16_invalidArgumentsAndEmptyScan` | PASS | 通过 |

## 6. 测试修订与回归结果

| 编号 | 初次核查发现 | 修订内容 | 复测结果 |
| --- | --- | --- | --- |
| X05 | 原单测直接调用 `ProxyFactory.enhance`，缺少从容器入口获取对象的验证。 | E 保留原单测，在 `CoreIntegrationTest` 中新增 `rejectsMonitoredBeanWithoutInterface`。按名称和类型获取无接口的受监控 Bean 均抛出异常，其他 Bean 仍可获取。 | PASS |
| X09 | 原单测只比较两个工厂创建的单例。 | E 保留原单测，在 `CoreIntegrationTest` 中新增 `isolatesContextsAndDoesNotDestroyPrototype`。测试比较两个容器中的同名单例，并用单例销毁回调的执行次数确认容器确实执行了清理。 | PASS |
| X10 | 原来的 `helper` 既缺少 `@Monitored`，也未在接口中声明，无法判断自调用为何没有触发拦截。 | 在 `ProxyFactoryTest` 的原用例中增加 `SelfCallingOperations` 接口，并在 `helper` 的实现方法上标注 `@Monitored`。对比外部调用与自调用的事件和计时次数，同时保留对未标注方法、`Object` 方法及连续调用的检查。 | PASS |

12 月 11 日，X05 和 X09 各新增一个集成测试，X10 在原用例中补充断言。执行总数由 76 次增至 78 次。下表列出当时参与复测的两份测试源码及其 Git blob 哈希。

| 测试源码 | Git blob 哈希 |
| --- | --- |
| minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java | `6fca419a6df118a6058cc6d1b36c160b2588ee3f` |
| minispring-core/src/test/java/edu/minispring/core/internal/ProxyFactoryTest.java | `9d54e5b07f935557d6a91146f88dadd02f901db8` |

12 月 13 日的全量回归新增 5 次执行，全部来自 `minispring-core`。其中 1 次检查组件扫描，另外 4 次检查代理行为。

| 补充场景 | 测试方法 | 结果 |
| --- | --- | --- |
| 扫描跳过没有公开构造器的组件 | `R02#scanSkipsComponentWithoutPublicConstructor` | PASS |
| 仅接口默认方法标注 `@Monitored` | `R04#defaultMethodAnnotationAloneDoesNotEnhance` | PASS |
| 覆写方法带注解时触发增强 | `R04#overrideWithAnnotationIsEnhanced` | PASS |
| 覆写方法无注解时跳过增强 | `R04#overrideWithoutAnnotationWinsOverInterfaceDefault` | PASS |
| 通过接口代理调用包级可见类的公开监控方法 | `R15#monitoredCallOnPackagePrivateTargetSucceeds` | PASS |

场地模块仍执行原有的两项单元测试。X14 在发送通知时读取仓储，证实此时登记记录已经保存。保存与生成回执的先后顺序则通过查看 `VenueService.reserve` 确认，`store.save(record)` 位于生成回执的语句之前。

## 7. 后续验收

- [ ] A 至 D 分别复核本人负责的验收编号、交接记录和测试修订。
- [x] 已补充 X05、X09、X10 的测试证据并完成全量复测。
- [x] 已更新 README 中的演示命令与运行限制。2026-12-11 在 Windows 和 JDK 21 下运行场地登记，以及图书借阅的 EMAIL、SMS 和无参默认 EMAIL 三种配置，四次演示的退出码均为 0。Linux 和 macOS 命令按各自的类路径分隔符编写，尚未在对应系统上验证。
- [x] 已核对 P01–P11 的源码与测试证据，详见[设计模式验收记录](design-acceptance.md)。
- [x] 已完成[成员 E 的报告](task_E_report.md)初稿，涵盖测试方案、集成验收、实现限制和 AI 使用情况。
- [ ] 在 Word 定稿中核对 P01–P11 的章节和页码，由各主笔复核技术内容，并补齐 D01–D09 的文档与交付证据。小组还需确认成员信息和贡献率。
- [ ] 将最终源码 ZIP 解压到新目录，在 JDK 21 下执行 `mvn clean verify`，运行两套业务演示并记录结果。
