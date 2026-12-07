# Task A 实现说明

## 范围与协作边界

Task A 负责容器入口、定义注册、组件扫描、访问统计和场地示例装配。`minispring-core` 中的构造注入及生命周期由 B 实现，方法代理由 C 实现，跨模块验收由 E 负责。当前仓库中的 B、C 部分仍为骨架，场地业务调用和真实依赖注入须在相应实现合入后验证。执行结果以 [验收记录](task_A_acceptance.md) 为准。

## 定义注册与扫描

`BeanDefinitionRegistry` 保存注册顺序，名称查询精确匹配，类型查询按实现类的可赋值关系返回候选快照。批量注册先校验再提交，避免名称冲突造成部分写入。扫描先校验 Java 包名，再通过类加载器查找目录资源，递归枚举类文件，以全限定类名排序并去重；类加载时不执行初始化。扫描只登记直接标注 `@Component` 的具体类，名称由简单类名首字符小写得到，作用域为单例。当前扫描范围是 `file:` 目录资源，JAR 和模块路径不在支持范围内。

## 容器状态与统计

`MiniApplicationContext` 初始为 NEW。注册和扫描仅在 NEW 可用，`start()` 将状态切换为 RUNNING；获取 Bean 仅在 RUNNING 可用。关闭先将状态设为 CLOSED，再调用底层工厂，并在 `finally` 中清空注册表；重复关闭直接返回。即使底层关闭抛出异常，状态仍转为 CLOSED，统计快照仍可读取。

外部获取经过 `MetricsBeanFactory`，每次调用只委托一次，并记录成功数或失败数，快照中的总数由二者相加得到。参数校验和状态异常也计入失败；底层工厂内部的递归获取不经过外部统计包装。统计快照用于观察调用结果，不能据此推断底层对象的实际构造次数。

## 场地装配

`VenueAssembly` 注册 `venueStore`、`campusNotice`、`emailNotice` 和 `venueService`，作用域均为单例，启动后返回容器。装配失败时关闭容器，关闭异常作为原异常的 suppressed 异常保留。`VenueDemo` 使用接口获取服务并关闭容器；完整业务行为依赖 B、C 的实现。V01 场景使用场地编号 `A-801`、地点 `教学楼 201`、预约人 `小林`；预期登记记录为 `A-801:教学楼 201`，通知内容为 `预约已登记:A-801:教学楼 201`。

## 验证与交接

| 编号 | 验证内容 | 责任边界 |
| --- | --- | --- |
| T01、T12、T13 | 名称及类型获取、统计快照、递归获取统计 | A 以替身工厂验证入口；真实构造及递归由 E 验收 |
| S01、S03 | 扫描发现、顺序与冲突时批量注册的原子性 | A 测试注册表及扫描；E 验证真实获取 |
| X01、X02、X07、X11、X16 | 重复注册、关闭、状态、注解元数据和非法参数 | A 负责对应单元测试 |
| S02、T14、V01、V02 | 显式注册与扫描等价、场地业务及代理调用 | 依赖 B、C，交 E 集成验证 |

P03 可用 `MiniApplicationContext` 的注册、启动、获取和关闭说明统一入口，并以 T01、T14 对照行为。P06 可用 `MetricsBeanFactory.getBean` 说明统计包装对返回值和异常的传递，并以 T12、T13 对照。T14 等集成证据必须以实际执行结果为准。

在项目根目录确认 JDK 21 和 Maven 后，可执行以下命令；测试类及执行状态以验收记录为准。

```powershell
Set-Location -LiteralPath 'F:\software_design\期末作业'
mvn -version
mvn -pl demo-venue -am -DskipTests test-compile
mvn -pl minispring-core '-Dtest=MiniApplicationContextTest,ComponentScannerTest' test
```

B、C 实现合入后，由 E 执行跨模块测试和 `mvn clean verify`。B 需对接 `BeanDefinitionRegistry` 的名称与类型查询及 `ManagedBeanFactory.close()`；C 需通过 `TraceSink` 记录代理事件；E 负责记录实际命令、结果与报告路径。

测试源码中的对应方法位于 `minispring-core/src/test/java/edu/minispring/core/`：`MiniApplicationContextTest.T01_T12_delegationAndSnapshots`、`T13_internalRecursiveCallCountsOnlyExternalRequest`、`X01_duplicateRetainsOriginal`、`X02_closedGetCountsFailure`、`X07_stateBeforeArgumentsAndLazyCreation`、`X16_invalidArgumentsAndEmptyScan` 和 `closeFailureStillClosesAndClears`；扫描测试位于 `ComponentScannerTest.S01_discoveryIsSortedAndDoesNotInitialize`、`S03_existingConflictIsAtomic`、`S03_batchConflictIsAtomic` 和 `X11_annotationContracts`。这些方法是测试位置，执行结果见验收记录。

