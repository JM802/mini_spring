# MiniSpring 测试验收记录（成员 E）

## 1. 验收依据和范围

- 依据：[task.md](../task.md)、[接口与规范.md](../分工和接口文档/接口与规范.md) 中的测试用例与验收条款。
- 本记录只签收自动化测试相关的 T01–T18、V01–V02、L01–L08、B01–B07、S01–S03、X01–X16，共 54 个编号；P01–P11 与 D01–D09 属于后续设计、文档和交付验收，不能以测试通过代替。
- 验收方法：逐项核对需求、源码中具体测试方法的断言，再与 Surefire XML 的实际 testcase 匹配。测试执行通过不代表断言覆盖完整。

## 2. 环境与执行记录

| 项目 | 实际记录 |
| --- | --- |
| 测试版本 | 基础提交 `f0a490fdc74fd1175b2ea62b61baafca1a72fdfc` + X05、X09、X10 未提交的测试修订（见第 6 节） |
| 分支 | `task_E`（已同步 master） |
| 操作系统 | Windows 11 amd64 |
| JDK | Eclipse Adoptium 21.0.13.1（依据 Surefire XML） |
| Maven | 3.9.16 |
| JUnit / Mockito | 5.11.4 / 5.14.2（依据父 POM） |
| 实际执行命令 | `mvn -o -B "-Dstyle.color=never" -l Task_E/acceptance-retest.log clean verify` |
| 执行结束时间（北京时间） | 2026-12-11 15:03:53 |
| 构建总耗时 | 16.363 s |
| Maven 结果 | BUILD SUCCESS，退出码 0 |
| 初次验收情况 | 76 次测试通过，2026-12-11 14:48:32；初次日志已不在当前目录 |
| 修订后全量复测日志 | [acceptance.log](acceptance.log)（运行时文件名 acceptance-retest.log，现改名为 acceptance.log；UTF-8，78 次测试通过） |
| 测试清单 | [evidence/test-results.csv](evidence/test-results.csv)（从本次 Surefire XML 提取，仅保留用例、结果、耗时、来源，不包含环境属性） |

本次为有本地 Maven 依赖缓存的离线全量构建，尚未从最终源码 ZIP 的新解压目录复验。原始日志中的 Mockito/CDS 与测试模块空 JAR 警告正常保留；不影响本次测试结果。

## 3. 测试执行统计

| 模块 | 执行 | 通过 | 失败 | 错误 | 跳过 |
| --- | ---: | ---: | ---: | ---: | ---: |
| minispring-core | 32 | 32 | 0 | 0 | 0 |
| demo-venue | 2 | 2 | 0 | 0 | 0 |
| demo-library | 21 | 21 | 0 | 0 | 0 |
| minispring-tests | 23 | 23 | 0 | 0 | 0 |
| 合计 | 78 | 78 | 0 | 0 | 0 |

其中 minispring-tests 包含 3 次基线契约检查、10 次核心集成、2 次场地集成、8 次图书集成。X05、X09 各新增一次测试执行，X10 强化原有测试，不增加执行次数。参数化用例依据 XML 的每次执行计数。

## 4. 证据索引（报告代号）

下表给出测试类的源码和原始报告定位。后续矩阵以 `Rxx#测试方法` 引用；报告位置为测试执行时的路径，`mvn clean` 会清理原始报告，可使用本次 CSV 保存的执行证据或重新构建复查。参数化方法在 XML 中带参数类型和序号，如 `rejectsUnavailableBooksBeforeRouting(BookStatus)[1]`、`[2]`，本记录核对了全部实例。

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

## 5. 逐项验收矩阵

**状态说明：** “通过”表示已定位测试方法、确认实际断言覆盖该编号主要条件且对应执行全部通过。初次核查的 3 个待补证据已修订并通过全量复测，本次 54 个测试验收编号全部通过，建议签收；尚未验收的设计、文档与交付条款不计入本结论。最终签收由负责人复核。

### 5.1 框架及集成测试（T01–T18）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| T01 | 名称、接口获取同一已注册单例；调用返回 hello | `R01#T01_T12_delegationAndSnapshots`；`R12#findsRegisteredBeanByNameAndInterface` | PASS | 通过 |
| T02 | 两次取 singleton 引用相同，构造、初始化及增强各一次 | `R03#singletonReusesSameReferenceAndInitializesOnce` | PASS | 通过 |
| T03 | 两次取 prototype 引用不同，每个实例初始化一次 | `R03#prototypeCreatesAndInitializesFreshInstanceEachTime` | PASS | 通过 |
| T04 | 注入 singleton 与直接获取引用相同；singleton 持有固定 prototype | `R03#injectsSingletonAndFixesPrototypeInsideSingleton` | PASS | 通过 |
| T05 | 同接口多候选且无 Qualifier，抛 AmbiguousBeanException | `R03#throwsAmbiguousBeanExceptionWhenMultipleCandidatesWithoutQualifier` | PASS | 通过 |
| T06 | 限定名选择正确；缺名、类型不符分别抛指定异常 | `R03#qualifierSelectsTargetOrFailsOnMissingNameOrTypeMismatch` | PASS | 通过 |
| T07 | 两次循环报 A→B→A；无关 Bean 仍正常获取 | `R03#detectsCircularDependencyTwiceAndRecoversForUnrelatedBean` | PASS | 通过 |
| T08 | 依赖先初始化、原目标逆序销毁、重复 close 不再销毁 | `R03#initializesInDependencyOrderAndDestroysRawTargetsInReverseOnce` | PASS | 通过 |
| T09 | 完整日志/计时/目标轨迹、目标执行一次、耗时一次且非负 | `R04#t09MonitoredInvocationProducesFullTrace`；`R12#injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup` | PASS | 通过 |
| T10 | 传递同一个运行时异常；退出轨迹完整且耗时报告一次 | `R04#t10RuntimeExceptionPropagatesUnchanged` | PASS | 通过 |
| T11 | 真实容器按接口注入同一 JDK 代理，监控生效；按具体类获取报 BeanTypeException | `R12#injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup` | PASS | 通过 |
| T12 | 两成功一失败；新旧快照 (3,2,1)/(2,2,0)；异常传播 | `R01#T01_T12_delegationAndSnapshots`；`R12#countsExternalLookupsAndKeepsOlderSnapshotsUnchanged` | PASS | 通过 |
| T13 | 递归创建仅计一次；装饰前后单例/原型引用及代理轨迹一致 | `R01#T13_internalRecursiveCallCountsOnlyExternalRequest`；`R12#countsRecursiveLookupOnceAndPreservesFactorySemantics` | PASS | 通过 |
| T14 | 真实装配，登记记录、回执、邮件、调用次数、监控轨迹正确 | `R13#reservesVenueAndSendsEmailThroughTheContainer` | PASS | 通过 |
| T15 | 学生 14 天、教师 30 天，状态正确；不可借时记录和事件不变 | `R09#borrowsForStudentAndTeacher`；`R09#rejectsUnavailableBooksBeforeRouting`；`R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`；`R14#teacherBorrowsForThirtyDays`；`R14#rejectsBorrowingAnAlreadyBorrowedBook`；`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| T16 | 成功每次两监听器各一次；失败无新增记录、审计和通知 | `R09#borrowsForStudentAndTeacher`；`R09#rejectsUnavailableBooksBeforeRouting`；`R14#rejectsBorrowingAnAlreadyBorrowedBook`；`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| T17 | 短信真实客户端收到原始接收者和内容一次；mock false 抛 NoticeSendException | `R10#forwardsRecipientAndMessageToLegacyClient`；`R10#throwsNoticeSendExceptionWhenLegacyClientRejectsMessage` | PASS | 通过 |
| T18 | 独立真实容器使用邮件、短信，借阅成功，监控轨迹和消息正确 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`；`R14#studentBorrowsThroughMonitoredServiceAndReceivesSms` | PASS | 通过 |

### 5.2 场地业务（V01–V02）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| V01 | A-801、教学楼 201、小林；仓储、回执、次数、邮件完全一致 | `R05#reservesVenueAndSendsNoticeWithReadOnlySnapshots`；`R13#reservesVenueAndSendsEmailThroughTheContainer` | PASS | 通过 |
| V02 | 两次获取同一 singleton JDK 代理，调用仍增强 | `R13#returnsTheSameMonitoredSingletonProxy` | PASS | 通过 |

### 5.3 图书业务（L01–L08）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| L01 | 学生借可用书，14 天，BORROWED，一条记录，审计通知各一次 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |
| L02 | 教师借可用书，30 天，BORROWED，一条记录，审计通知各一次 | `R14#teacherBorrowsForThirtyDays` | PASS | 通过 |
| L03 | 重借拒绝，原状态、记录、审计、通知保持不变 | `R14#rejectsBorrowingAnAlreadyBorrowedBook` | PASS | 通过 |
| L04 | 维修图书拒借，状态不变，无记录、审计、通知 | `R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| L05 | 合法归还恢复 AVAILABLE 后可再借；AVAILABLE/MAINTENANCE 归还拒绝且不变 | `R14#returnsBorrowedBookAndMakesItAvailableForTheNextLoan`；`R14#rejectsReturningABookThatIsNotBorrowed` | PASS | 通过 |
| L06 | 经 LibraryOperations 的代理借书，业务一次，轨迹和耗时正确 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |
| L07 | 短信装配后借阅成功，客户端仅一条正确接收者、内容的发送记录 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesSms` | PASS | 通过 |
| L08 | mock false 抛 NoticeSendException；调用一次；NoticeSender 公开签名不变 | `R10#throwsNoticeSendExceptionWhenLegacyClientRejectsMessage`；`R11#demoAssemblyAndOperationsUseSharedContracts` | PASS | 通过 |

### 5.4 图书规则（B01–B07）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| B01 | 真实两策略和路由正确；借阅工作流每次按身份选路由 | `R06#policiesReturnExpectedLoanDays`；`R06#routerReturnsMatchingPolicyInstance`；`R09#borrowsForStudentAndTeacher` | PASS | 通过 |
| B02 | 真实 Book 的三种状态，AVAILABLE 可借，其余拒绝且不变 | `R07#availableBookCanBeBorrowed`；`R07#borrowedBookRejectsBorrow`；`R07#maintenanceBookRejectsBorrow` | PASS | 通过 |
| B03 | 成功状态 BORROWED，记录包含 readerId、bookId、loanDays | `R09#borrowsForStudentAndTeacher`；`R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail`；`R14#teacherBorrowsForThirtyDays` | PASS | 通过 |
| B04 | 两类不可借状态拒绝，状态/记录/事件不变，策略路由无调用 | `R09#rejectsUnavailableBooksBeforeRouting`；`R14#rejectsBorrowingAnAlreadyBorrowedBook`；`R14#rejectsBorrowingABookUnderMaintenance` | PASS | 通过 |
| B05 | 真实 Book 合法归还及再借；两种非法状态归还拒绝 | `R08#borrowedBookCanBeReturnedAndBorrowedAgain`；`R08#availableBookRejectsGiveBack`；`R08#maintenanceBookRejectsGiveBack`；`R14#returnsBorrowedBookAndMakesItAvailableForTheNextLoan`；`R14#rejectsReturningABookThatIsNotBorrowed` | PASS | 通过 |
| B06 | 成功同步事件；通知/审计每次各一次；失败无事件 | `R09#borrowsForStudentAndTeacher`；`R09#rejectsUnavailableBooksBeforeRouting` | PASS | 通过 |
| B07 | 真实容器通过 LibraryOperations 代理 borrow，业务和监控轨迹正确 | `R14#studentBorrowsThroughMonitoredServiceAndReceivesEmail` | PASS | 通过 |

### 5.5 组件扫描（S01–S03）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| S01 | 递归发现、扫描/启动不提前构造、首次获取及注入、不注册未注解/抽象类 | `R02#S01_discoveryIsSortedAndDoesNotInitialize`；`R12#scansChildPackageAndInjectsDiscoveredBeanLazily` | PASS | 通过 |
| S02 | 扫描与显式注册均单次初始化，依赖、代理及拦截轨迹一致 | `R12#scannedAndExplicitBeansHaveEquivalentLifecycleAndAop` | PASS | 通过 |
| S03 | 与显式注册或同批子包名称冲突时整批拒绝且原定义保留 | `R02#S03_existingConflictIsAtomic`；`R02#S03_batchConflictIsAtomic`；`R12#scanCollisionPreservesExistingRegistrationAndRejectsOtherCandidates`；`R12#scanCollisionBetweenChildPackagesRejectsTheWholeBatch` | PASS | 通过 |

### 5.6 异常与边界（X01–X16）

| 编号 | 核对的主要断言 / 实际行为 | 测试方法与证据代号 | JUnit 结果 | 验收结论 |
| --- | --- | --- | --- | --- |
| X01 | 重复名称立即抛异常，注册表快照不变 | `R01#X01_duplicateRetainsOriginal` | PASS | 通过 |
| X02 | 关闭后获取异常且失败统计加一 | `R01#X02_closedGetCountsFailure` | PASS | 通过 |
| X03 | 未注册类型报 NoSuchBeanException，已有候选构造计数 0 | `R03#throwsNoSuchBeanExceptionForUnregisteredTypeWithoutConstructing` | PASS | 通过 |
| X04 | 多个 public 构造器报 BeanCreationException 且构造计数 0 | `R03#rejectsMultiplePublicConstructorsBeforeConstruction` | PASS | 通过 |
| X05 | 无接口增强对象报 BeanCreationException；真实容器按名称、类型获取均失败，异常含 Bean 标识，其他 Bean 正常获取 | `R04#x05MonitoredWithoutInterfacesFails`；`R12#rejectsMonitoredBeanWithoutInterface` | PASS | 通过 |
| X06 | 一单例销毁失败，其余仍按 C、B、A 逆序销毁；再次关闭不执行 | `R03#continuesReverseDestructionWhenOneDestroyFailsAndThrowsAggregatedException` | PASS | 通过 |
| X07 | NEW 两次获取失败并计数，RUNNING 禁注册/扫描/再次启动，首次获取才构造 | `R01#X07_stateBeforeArgumentsAndLazyCreation`；`R12#countsRecursiveLookupOnceAndPreservesFactorySemantics` | PASS | 通过 |
| X08 | 构造或 Init 首次失败；第二次重建成功，计数为 2，缓存成功实例 | `R03#retriesSingletonCreationAfterConstructorOrInitFailure` | PASS | 通过 |
| X09 | 两个独立真实 Context 同名 singleton 引用不同、各自复用；关闭时 singleton 各销毁一次，两个 prototype 均不销毁 | `R03#isolatesSingletonsPerFactoryAndDoesNotDestroyPrototypes`；`R12#isolatesContextsAndDoesNotDestroyPrototype` | PASS | 通过 |
| X10 | 直接经代理调用受监控 helper 产生完整拦截轨迹；连续两次 greet 内部自调用 helper 不产生额外拦截及耗时回调；未监控及 Object 方法无增强 | `R04#x10UnmonitoredSelfCallAndObjectMethodsAreNotEnhanced` | PASS | 通过 |
| X11 | 反射验证五个注解 RUNTIME、Target 和 Qualifier 属性类型 | `R02#X11_annotationContracts` | PASS | 通过 |
| X12 | 短信 false 抛异常；调用一次，图书 BORROWED、记录及审计各一条 | `R09#preservesBorrowWhenSmsFails` | PASS | 通过 |
| X13 | 六类非法/重复生命周期回调在构造前失败；合法回调各一次 | `R03#validatesLifecycleAnnotationsBeforeConstructionAndExecutesValidPairOnce` | PASS | 通过 |
| X14 | 通知时仓储已保存记录；原异常传播，记录数 1，通知仅尝试一次 | `R05#preservesSavedRecordAndPropagatesExactExceptionWhenNoticeFails` | PASS | 通过 |
| X15 | null/空白/身份非法请求在访问协作对象前拒绝；未知图书报 BookNotFoundException，无新增副作用 | `R09#validatesBorrowBeforeLookingUpBooks`；`R09#rejectsUnknownBookWithoutSideEffects` | PASS | 通过 |
| X16 | 非法取 Bean 的三次失败计数；非法扫描报错、空包扫描不改变定义和统计 | `R01#X16_invalidArgumentsAndEmptyScan` | PASS | 通过 |

## 6. 验收修订及复测记录

| 编号 | 初次核查发现 | 修订内容 | 复测结果 |
| --- | --- | --- | --- |
| X05 | 原单测仅直接调用 ProxyFactory.enhance，未从公开获取入口验证。 | E 在 CoreIntegrationTest 中新增 rejectsMonitoredBeanWithoutInterface，验证真实容器注册后按名称、类型获取无接口受监控 Bean 均报错，其他 Bean 仍能获取。保留原单测。 | PASS |
| X09 | 原单测仅比较两个独立工厂，未从真实容器入口验证隔离及关闭边界。 | E 在 CoreIntegrationTest 中新增 isolatesContextsAndDoesNotDestroyPrototype，使用真实 Context 比较同名 singleton 与 prototype，并以 singleton 销毁一次作为正向对照。保留原单测。 | PASS |
| X10 | 原 helper 无 @Monitored 且不属于业务接口，无法充分证明可增强方法的自调用绕过代理。 | 在 ProxyFactoryTest 的原 X10 用例中增加 SelfCallingOperations 接口，helper 为可增强方法；加入外部直接调用的正向对照、内部自调用轨迹与耗时次数断言，保留原未标注、Object 和连续调用检查。 | PASS |

修订仅涉及两份测试源码，框架及业务生产源码未修改。为区分未提交测试修订和基础提交，记录本次参与构建的两份测试文件 Git blob 哈希（可用 `git hash-object <路径>` 复核）：

| 测试源码 | Git blob 哈希 |
| --- | --- |
| minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java | `6fca419a6df118a6058cc6d1b36c160b2588ee3f` |
| minispring-core/src/test/java/edu/minispring/core/internal/ProxyFactoryTest.java | `9d54e5b07f935557d6a91146f88dadd02f901db8` |

复测使用 JDK 21 执行全量 clean verify，实际 78 次测试全部通过，无失败、错误或跳过；54 个测试验收编号的证据均已对应。第 2 节日志以及第 4、5 节索引、矩阵均已更新至本次结果。

## 7. 后续验收

- [ ] 由 A–D 核对对应编号、各自交接记录及相关测试修订。
- [x] 补充 X05、X09、X10 的证据并实际运行全量复测。
- [x] 修订 README 的 demo 命令及限制说明。2026-12-11 使用 JDK 21 在 Windows 下实际运行场地、图书 EMAIL、SMS 及无参默认 EMAIL，均以退出码 0 正常结束。Linux/macOS 命令按其类路径分隔符提供，未在本机独立执行。
- [x] 完成 P01–P11 的设计模式源码及测试证据核查，见 [design-acceptance.md](design-acceptance.md)。
- [x] 完成 E 负责的测试、集成验收、限制与 AI 使用说明报告初稿，见 [task_E_report.md](task_E_report.md)。本人身份、贡献率和最终章节编号待统稿确认。
- [ ] 待报告统稿后补 P01–P11 的报告定位与主笔复核，并完成 D01–D09 的文档及打包证据。
- [ ] 从最终源码 ZIP 新解压目录，以 JDK 21 执行 `mvn clean verify`、演示两套业务并更新最终结论。
