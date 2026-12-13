# 成员 B：Bean 工厂、生命周期、场地业务及设计模式报告

## 1. Bean 获取计算模型

本节对应设计文档计算模型要求，刻画 `DefaultBeanFactory` 与 `Scope` 在容器 `RUNNING` 阶段执行 `getBean` 与 `close` 时的输入输出、内部状态、判定规则、不变式及对应的自动化测试依据。

### 1.1 输入、输出与内部状态

- **输入**：
  - 按名称获取：`getBean(String name)`，期望非空且非空白的逻辑 Bean 名称。
  - 按类型获取：`getBean(Class<T> type)`，期望非空的目标接口或类对象。
  - 关闭容器：`close()`，无输入参数。
- **输出**：
  - 成功时返回满足请求名称或类型兼容性的最终对外对象引用（受监控 Bean 为 JDK 动态代理，未增强 Bean 为原始实例）；失败时抛出对应 `MiniSpringException` 子类或 `IllegalArgumentException`。
  - `close()` 成功时释放缓存并按逆序清理单例；若有销毁异常则汇总抛出 `BeanDestructionException`。
- **内部状态**：
  - `registry: BeanDefinitionRegistry`：保存只读 Bean 定义集合，按名称精确索引、按可赋值关系筛选类型候选。
  - `singletonScope.cache: Map<String, Object>`：以 Bean 名称为键缓存已成功创建、初始化并增强的单例**最终对外引用**。
  - `creatingBeans: LinkedHashSet<String>`：按当前递归调用栈顺序记录正在创建中的 Bean 名称，用于检测构造器循环依赖。
  - `initializedSingletons: List<SingletonInstance>`：按初始化与增强全部完成的顺序记录 `(name, rawTarget, destroyMethod)`，保存单例的**原始目标对象**供关闭销毁。
  - `closed: boolean`：工厂关闭标记，初始为 `false`，进入 `close()` 后立即置为 `true`。

### 1.2 计算规则与状态转换表

| 规则编号 | 判定条件 | 执行动作与状态变化 | 异常或返回值 |
| --- | --- | --- | --- |
| R-B1 | `closed == true` 时调用 `getBean` | 拒绝访问，内部状态不变 | 抛 `ContextStateException` |
| R-B2 | `name == null \|\| name.isBlank()` 或 `type == null` | 拒绝请求，内部状态不变 | 抛 `IllegalArgumentException` |
| R-B3 | 按名称查找未命中，或按类型查找候选数为 0 | 终止查找，不触发任何 Bean 构造 | 抛 `NoSuchBeanException` |
| R-B4 | 按类型查找候选数 `> 1` | 终止查找，消息列出冲突 Bean 名称 | 抛 `AmbiguousBeanException` |
| R-B5 | 作用域为 `SINGLETON` 且 `cache.containsKey(name)` | 直接命中缓存，不调用 `creator` | 返回 `cache.get(name)` |
| R-B6 | `creatingBeans.contains(name)` | 按 `creatingBeans` 顺序追加 `name` 生成 `A→B→A` 路径 | 抛 `CircularDependencyException` |
| R-B7 | 非具体类、public 构造器数量 `!= 1`、或 `@Init`/`@Destroy` 重复/签名非法 | 在调用构造器前直接拦截，构造与回调计数均为 0 | 抛 `BeanCreationException` |
| R-B8 | 构造参数带 `@Qualifier(qName)` | 空白抛异常；按 `qName` 精确查找并先校验 `paramType.isAssignableFrom(def.implementation())`，递归解析后再验 `paramType.isInstance(resolved)` | 缺失抛 `NoSuchBeanException`；不兼容抛 `BeanTypeException` |
| R-B9 | 构造参数无 `@Qualifier` | 按参数类型筛选唯一候选并递归 `resolveBean`，再验 `paramType.isInstance(resolved)` | 0 候选抛 `NoSuchBeanException`；多候选抛 `AmbiguousBeanException`；不兼容抛 `BeanTypeException` |
| R-B10 | 构造、注入、`@Init` 或 `enhance` 成功 | `SINGLETON` 写入 `cache`（对外引用）及 `initializedSingletons`（原目标）；`PROTOTYPE` 不缓存也不进销毁表；`finally` 移出 `creatingBeans` | 返回对外引用 `exposed` |
| R-B11 | 构造、注入、`@Init` 或 `enhance` 任一步抛异常 | `finally` 移出 `creatingBeans`；不写入 `cache`；不加入 `initializedSingletons` | 构造/`@Init` 失败包装为 `BeanCreationException`，解析及 `MiniSpringException` 原样传播 |
| R-B12 | 按类型返回前 `!type.isInstance(bean)`（如代理按实现类查询） | 拒绝返回不兼容的代理对象 | 抛 `BeanTypeException` |
| R-B13 | 调用 `close()` | 若已关闭直接返回；否则先置 `closed = true` 并快照后清空缓存与列表，再逆序对 `rawTarget` 调用 `@Destroy` | 全部尝试销毁；若有异常则汇总抛出 `BeanDestructionException` |

### 1.3 不变式

1. **失败不入缓存与销毁序列**：仅当构造、依赖注入、`@Init` 与 `BeanEnhancer.enhance` 全部成功返回非空对象时，单例才写入 `SingletonScope.cache` 并登记到 `initializedSingletons`。
2. **创建路径必复位**：无论 `createBean` 正常返回或中途抛出任何异常，`finally` 块均从 `creatingBeans` 移除当前 `name`，保证后续无关或重试请求不受残留标记影响。
3. **对外代理与销毁原目标分离**：`SingletonScope.cache` 存储经 `enhance` 处理后的最终对外引用，而 `initializedSingletons` 保存实例化得到的 `rawTarget`，确保关闭时 `@Destroy` 作用在真实实现目标而非代理壳上。
4. **构造前静态拦截**：非具体类、多/零 `public` 构造器及非法或重复的 `@Init`/`@Destroy` 声明必须在 `constructor.newInstance` 之前报错。
5. **关闭幂等与全量逆序清理**：`close()` 至多执行一次销毁流程；即使中间某个单例销毁抛错，其余已初始化单例仍按初始化完成顺序的逆序完成清理。

### 1.4 核心计算伪代码

```text
function getBean(type):
    assert !closed                                         // R-B1 -> ContextStateException
    assert type != null                                    // R-B2 -> IllegalArgumentException
    candidates = registry.findByType(type)
    if candidates.isEmpty(): throw NoSuchBeanException     // R-B3
    if candidates.size() > 1: throw AmbiguousBeanException // R-B4
    bean = resolveBean(candidates[0])
    if !type.isInstance(bean): throw BeanTypeException     // R-B12
    return type.cast(bean)

function resolveBean(def):
    scope = (def.scope == SINGLETON) ? singletonScope : prototypeScope
    return scope.get(def.name, () -> createBean(def))      // R-B5

function createBean(def):
    if def.name in creatingBeans:
        throw CircularDependencyException(path(creatingBeans, def.name)) // R-B6
    validateConcreteClassAndSinglePublicCtor(def)          // R-B7
    callbacks = inspectLifecycleCallbacks(def.impl)        // R-B7
    creatingBeans.add(def.name)
    try:
        args = [resolveDependency(def.name, p) for p in ctor.parameters] // R-B8, R-B9
        rawTarget = instantiate(ctor, args)
        invokeInit(rawTarget, callbacks.init)
        exposed = enhancer.enhance(def.name, rawTarget)
        if def.scope == SINGLETON:
            initializedSingletons.add((def.name, rawTarget, callbacks.destroy))
        return exposed                                     // R-B10
    finally:
        creatingBeans.remove(def.name)                     // R-B11
```

### 1.5 计算规则与自动化测试对应关系

| 计算规则 / 不变式 | 对应验收编号 | 自动化测试方法与核对断言 |
| --- | --- | --- |
| R-B3（缺省候选构造前拒绝） | `X03` | `R03#throwsNoSuchBeanExceptionForUnregisteredTypeWithoutConstructing`：抛 `NoSuchBeanException`，已有 Bean 构造计数保持 `0` |
| R-B4 / R-B9（多候选歧义） | `T05` | `R03#throwsAmbiguousBeanExceptionWhenMultipleCandidatesWithoutQualifier`：无 `@Qualifier` 时抛 `AmbiguousBeanException` |
| R-B5 / 不变式 1（单例复用与原型新建） | `T02`、`T03`、`T04` | `R03#singletonReusesSameReferenceAndInitializesOnce`、`R03#prototypeCreatesAndInitializesFreshInstanceEachTime`、`R03#injectsSingletonAndFixesPrototypeInsideSingleton` |
| R-B6 / 不变式 2（循环依赖与路径复位） | `T07` | `R03#detectsCircularDependencyTwiceAndRecoversForUnrelatedBean`：两次均报 `A→B→A`，随后获取无关 Bean 正常成功 |
| R-B7 / 不变式 4（构造前校验与继承覆写） | `X04`、`X13` | `R03#rejectsMultiplePublicConstructorsBeforeConstruction`、`R03#validatesLifecycleAnnotationsBeforeConstructionAndExecutesValidPairOnce`、`R03#resolvesInheritedAndOverriddenLifecycleCallbacks` |
| R-B8 / R-B12（限定选择与代理类型校验） | `T06`、`T11` | `R03#qualifierSelectsTargetOrFailsOnMissingNameOrTypeMismatch`、`R12#injectsMonitoredBeanByInterfaceAndRejectsConcreteTypeLookup` |
| R-B11 / 不变式 1（失败不缓存可重试） | `X08` | `R03#retriesSingletonCreationAfterConstructorOrInitFailure`：构造或 `@Init` 首次失败后第二次重新构造成功且计数为 `2` |
| R-B13 / 不变式 3、5（逆序销毁、异常汇总与容器隔离） | `T08`、`X06`、`X09` | `R03#initializesInDependencyOrderAndDestroysRawTargetsInReverseOnce`、`R03#continuesReverseDestructionWhenOneDestroyFailsAndThrowsAggregatedException`、`R03#isolatesSingletonsPerFactoryAndDoesNotDestroyPrototypes`、`R12#isolatesContextsAndDoesNotDestroyPrototype` |

---

## 2. 构造器注入与生命周期执行过程

以下对照 [DefaultBeanFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/DefaultBeanFactory.java) 追踪四类执行路径中由工厂负责的核心链路：

### 2.1 首次外部查找到缓存复用（路径 ① 工厂侧）

1. 外部调用 `MiniApplicationContext.getBean(...)` 经过 `MetricsBeanFactory` 计入一次外部请求，完成 `RUNNING` 状态与参数校验后进入 `DefaultBeanFactory.getBean`（[MiniApplicationContext.java](../minispring-core/src/main/java/edu/minispring/core/MiniApplicationContext.java#L42-L59)）。
2. `DefaultBeanFactory` 向 `BeanDefinitionRegistry` 查找定义：按名称调用 `findByName`，按类型调用 `findByType` 并核对候选唯一性。
3. 进入 `resolveBean(definition)`，根据 `ScopeType` 分派给 `SingletonScope` 或 `PrototypeScope`。
4. 对于 `SINGLETON`，`SingletonScope.get` 检查 `cache.containsKey(name)`：首次未命中时执行 `creator.get()`（即 `createBean`），完成后写入 `cache` 并返回对外引用；后续再次查询同名单例直接从 `cache.get(name)` 返回同一引用（`T02`、`V02`）。
5. 工厂内部递归解析依赖直接调用 `resolveBean`，不经过 `MiniApplicationContext` 与 `MetricsBeanFactory`，确保一次外部获取只增加一次请求统计（`T13`）。

### 2.2 唯一构造器解析、递归注入与循环退出（路径 ②）

1. `createBean` 先检测 `creatingBeans.contains(name)`。若命中说明存在环路，立即调用 `buildCircularPath(name)` 以无空格 `→` 串联当前创建链与重复节点（如 `A→B→A`）并抛出 `CircularDependencyException`（`T07`）。
2. 在构造之前依次执行静态元数据检查：`validateConcreteClass` 排除接口、抽象类等非具体类型；`findUniquePublicConstructor` 通过 `impl.getConstructors()` 确认恰好存在 1 个 `public` 构造器（`X04`）；`inspectLifecycleCallbacks` 校验生命周期注解。
3. 将 `name` 压入 `creatingBeans` 后进入 `try ... finally` 块，逐个解析构造器参数：
   - 存在 `@Qualifier` 时，校验注解值非空白后调用 `registry.findByName(qualifiedName)`，先检查参数类型与注册实现类的可赋值关系，再递归调用 `resolveBean(targetDef)`，返回后再次检查 `paramType.isInstance(resolved)`，防止增强后的代理对象按实现类注入（`T06`）。
   - 无 `@Qualifier` 时，按参数类型从 `findByType` 取唯一候选并递归 `resolveBean`，同样执行运行时类型兼容校验（`T05`）。
4. 全部参数就绪后反射调用构造器生成原始实例 `rawTarget`。若构造器或 `@Init` 回调内部抛出受检或运行时异常，`InvocationTargetException` 会被解包并包装为 `BeanCreationException`（保留原始 `cause`），参数解析阶段抛出的各类 `MiniSpringException` 则直接穿透；无论正常或异常退出，`finally` 均将 `name` 从 `creatingBeans` 移除，且不写缓存、不入销毁序列（`X08`）。

### 2.3 生命周期回调检查、代理与逆序销毁（路径 ③ 衔接与路径 ④）

1. **继承链回调校验规则**：`inspectLifecycleCallbacks` 从实现类 `impl` 沿 `getSuperclass()` 向上遍历至 `Object.class`（不含）。对具体类自身检查全部声明方法（从而捕获 `private`、`static` 等非法标注），对父类仅检查 `public` 方法，并通过 `MethodSignature(name, parameterTypes)` 跳过已被子类覆写的实例方法。覆写后的方法以子类自身是否标注 `@Init`/`@Destroy` 为准；最终全类至多允许 1 个 `@Init` 和 1 个 `@Destroy`，且须满足 `public`、非 `static`、无参、`void` 返回（`X13` 与 `DefaultBeanFactoryTest#resolvesInheritedAndOverriddenLifecycleCallbacks`）。
2. **初始化与增强顺序**：实例化完成后先对 `rawTarget` 执行一次 `@Init`，再交由 `BeanEnhancer.enhance(name, rawTarget)`（即 `ProxyFactory`）生成代理或保留原对象；全部成功后若是 `SINGLETON` 才将 `(name, rawTarget, destroyMethod)` 记入 `initializedSingletons`。
3. **关闭与逆序销毁**：调用 `close()` 时，若 `closed` 为 `true` 直接返回（幂等）；否则先置 `closed = true`，复制 `initializedSingletons` 快照并立即清空 `initializedSingletons`、`singletonScope`、`prototypeScope`、`creatingBeans`，随后按索引逆序对每个单例的 `rawTarget` 调用 `@Destroy`（`T08`）。单次销毁异常仅记录类名与解包后的异常，不中断其余单例清理，循环结束后汇总抛出 `BeanDestructionException`（首异常为 `cause`，其余通过 `addSuppressed` 附加，`X06`）。容器不跟踪也不自动销毁 `PROTOTYPE` 实例（`X09`）。

---

## 3. 图 3：Bean 创建与注入时序图

![图 3 Bean 创建与注入时序图](figures/Bean创建与注入时序图.png)

**图 3　Bean 创建与注入时序图**（可编辑矢量源文件：[Bean创建与注入时序图.svg](figures/Bean创建与注入时序图.svg)）

图 3 以场地业务的核心服务 `VenueService`（构造器依赖 `VenueStore` 与 `@Qualifier("emailNotice") NoticeSender`）为例，完整展示容器从配置到复用与异常边界的运行时序：

1. **阶段 1（定义注册与启动）**：`VenueAssembly` 在 `NEW` 状态向 `MiniApplicationContext` 注册 `venueStore`、`emailNotice`、`venueService` 三个单例定义，存入 `BeanDefinitionRegistry`；调用 `start()` 切换至 `RUNNING` 状态，此阶段不实例化任何 Bean。
2. **阶段 2（首次外部查找与前置校验）**：调用方请求 `getBean(VenueOperations.class)`，经 `MetricsBeanFactory` 计入 1 次外部请求后委托 `DefaultBeanFactory`；工厂从注册表查得唯一候选 `venueService`，向 `SingletonScope.get` 请求缓存；未命中后进入 `createBean`，先完成 `creatingBeans` 环路检查、唯一构造器检查与生命周期回调校验，再将 `"venueService"` 记入 `creatingBeans`。
3. **阶段 3（递归装配依赖）**：工厂依次按类型解析 `VenueStore`、按 `@Qualifier("emailNotice")` 解析 `EmailNoticeSender`；内部递归直接走工厂和 `SingletonScope`，不经过统计装饰器；两个无 `@Monitored` 方法的依赖经 `ProxyFactory.enhance` 后返回原对象，分别完成缓存写入与销毁登记。
4. **阶段 4（目标构造、初始化、代理与缓存）**：反射调用 `new VenueService(venueStore, emailNotice)` 生成 `rawTarget`，若有 `@Init` 则执行一次，随后由 `ProxyFactory.enhance` 识别 `@Monitored reserve` 生成 JDK 动态代理；工厂将 `(venueService, rawTarget, destroyMethod)` 记入 `initializedSingletons` 并在 `finally` 中移除 `creatingBeans` 标记，向 `SingletonScope` 写入最终代理引用，最终校验 `VenueOperations.isInstance(proxy)` 后返回给调用方。
5. **阶段 5（二次获取命中缓存）**：再次调用 `getBean(VenueOperations.class)` 时，外部统计加 1，而 `SingletonScope.get` 直接命中缓存返回同一代理引用，不再触发构造、初始化或代理创建（对应 `V02`）。

---

## 4. 场地登记业务实现与 V01 / X14 验收证据

### 4.1 业务需求与组件协作

`demo-venue` 模块通过内存仓储与模拟通知实现场地登记用例，各核心类位于 `edu.minispring.venue` 包下：

| 组件 | 源码文件 | 核心职责与行为契约 |
| --- | --- | --- |
| `VenueOperations` | [VenueOperations.java](../demo-venue/src/main/java/edu/minispring/venue/VenueOperations.java) | 公开业务接口，声明 `reserve(activityId, room, leader)` 与 `getRegisteredCount()` |
| `VenueService` | [VenueService.java](../demo-venue/src/main/java/edu/minispring/venue/VenueService.java) | 业务实现类；构造器接收 `VenueStore` 与 `@Qualifier("emailNotice") NoticeSender`；`reserve` 标注 `@Monitored` |
| `VenueStore` | [VenueStore.java](../demo-venue/src/main/java/edu/minispring/venue/VenueStore.java) | 内存登记仓储；`save` 校验非空白后按序追加记录；`findAll` 返回 `List.copyOf` 只读快照 |
| `NoticeSender` / `Delivery` | [NoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/NoticeSender.java)、[Delivery.java](../demo-venue/src/main/java/edu/minispring/venue/Delivery.java) | 场地通知接口与发送记录值对象 `Delivery(recipient, message)` |
| `EmailNoticeSender` / `CampusNoticeSender` | [EmailNoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/EmailNoticeSender.java)、[CampusNoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/CampusNoticeSender.java) | 两个 `NoticeSender` 实现；均校验参数非 `null` 且非空白，按序记录发送历史并提供 `getDeliveries()` 只读快照 |

### 4.2 `reserve` 执行顺序与失败语义

`VenueService.reserve(activityId, room, leader)`（[VenueService.java](../demo-venue/src/main/java/edu/minispring/venue/VenueService.java#L26-L41)）严格按照任务书 §6.1 执行：

1. **参数校验**：`activityId`、`room`、`leader` 任一为 `null` 或 `isBlank()` 时立即抛出 `IllegalArgumentException`，非空白字符串保留原值使用（不做 `trim`）。
2. **保存记录**：拼接 `record = activityId + ":" + room`，先调用 `store.save(record)` 将记录写入仓储。
3. **生成回执并同步通知**：再生成 `receipt = "场地已登记:" + record`，调用 `sender.send(leader, receipt)` 向负责人发送相同内容通知，最后返回 `receipt`。
4. **异常保留语义**：方法不捕获 `sender.send` 抛出的异常；通知失败时，仓储中已保存的登记记录保持不变，原异常对象直接传播给调用方，本次调用不返回回执。

### 4.3 场地验收证据（V01、V02、T14、X14）

| 验收编号 | 测试位置 | 输入条件与关键断言 | JUnit 执行结果 |
| --- | --- | --- | --- |
| `V01`（单测） | `R05#reservesVenueAndSendsNoticeWithReadOnlySnapshots`（[VenueServiceTest.java](../demo-venue/src/test/java/edu/minispring/venue/VenueServiceTest.java#L16-L41)） | 传入 `("A-801", "教学楼 201", "小林")`，分别以通知替身与真实 `EmailNoticeSender` 校验回执 `场地已登记:A-801:教学楼 201`、`store.findAll()` 仅含 `A-801:教学楼 201`、`getRegisteredCount() == 1`、`getDeliveries()` 含 `Delivery("小林", "场地已登记:A-801:教学楼 201")` 且均返回不可变快照 | PASS（0.015 s） |
| `X14`（单测） | `R05#preservesSavedRecordAndPropagatesExactExceptionWhenNoticeFails`（[VenueServiceTest.java](../demo-venue/src/test/java/edu/minispring/venue/VenueServiceTest.java#L45-L60)） | 通知替身在 `send` 中读取 `store.findAll()` 确认记录已保存，随后抛出预设 `IllegalStateException`；断言 `reserve` 抛出的异常与预设实例 `assertSame`、计数从 `0` 变为 `1`、通知仅尝试 `1` 次 | PASS（0.035 s） |
| `T14` / `V01`（集成） | `R13#reservesVenueAndSendsEmailThroughTheContainer`（[VenueIntegrationTest.java](../minispring-tests/src/test/java/edu/minispring/tests/VenueIntegrationTest.java#L28-L53)） | 通过真实 `VenueAssembly.createContext(trace)` 获取 `VenueOperations` 代理完成登记，核对记录、回执、邮件及监控轨迹 `log-enter → timer-start → elapsed-nanos → timer-end → log-exit`（耗时上报 1 次且非负） | PASS（0.009 s） |
| `V02`（集成） | `R13#returnsTheSameMonitoredSingletonProxy`（[VenueIntegrationTest.java](../minispring-tests/src/test/java/edu/minispring/tests/VenueIntegrationTest.java#L57-L70)） | 两次调用 `context.getBean(VenueOperations.class)` 断言 `assertSame` 且 `Proxy.isProxyClass` 为 `true`，再次调用 `reserve` 验证缓存代理仍完整触发拦截链 | PASS（0.001 s） |

---

## 5. 框架层设计决策及取舍

### 5.1 决策一：分离存储“原始目标”与“对外缓存引用”，并在 `SingletonScope` 显式规避 `Map.computeIfAbsent`

- **面临的问题**：一方面，经 `ProxyFactory` 增强后的单例对外是一个 JDK 动态代理对象，它不持有实现类上标注的 `@Destroy` 方法语义，而 `close()` 需要对原始实现目标调用 `@Destroy`；另一方面，若在 `SingletonScope.get` 中直接写 `cache.computeIfAbsent(name, k -> creator.get())`，当创建单例 `A` 的 `creator` 内部递归创建单例 `B` 并向同一个 `LinkedHashMap` 写入 `B` 时，Java 9+ 的 `HashMap.computeIfAbsent` 会检测到结构并发修改并抛出 `ConcurrentModificationException`。
- **采用方案**：`SingletonScope.cache` 仅在外部创建、初始化与增强全部成功后通过显式 `containsKey` → `creator.get()` → `put` 缓存**最终对外引用**；`DefaultBeanFactory` 则独立维护 `initializedSingletons` 列表保存 `(name, rawTarget, destroyMethod)`。
- **放弃的替代方案**：① 让 `Scope` 接口同时承担销毁职责并缓存原始目标与代理的二元组；② 在 `SingletonScope` 直接使用 `computeIfAbsent`。方案 ① 会使原本只负责“获取与复用”的 `Scope` 策略耦合生命周期与代理细节；方案 ② 在递归依赖装配下会直接崩溃。
- **收益与代价**：`Scope` 接口保持精简单一，递归创建单例稳定可靠，且失败实例天然不会进入缓存；代价是 `DefaultBeanFactory` 需额外维护 `initializedSingletons` 列表并在 `close()` 时同步清空两个结构。

### 5.2 决策二：构造前完成全部元数据校验，构造器循环依赖直接失败而非提前暴露

- **面临的问题**：当 Bean 声明了多个 `public` 构造器、或 `@Init`/`@Destroy` 签名不合规时，如果延迟到实例化之后才检查，构造器已经执行过（破坏 `X04`、`X13` 构造计数为零的要求）。同时，对于 `A(B)` 与 `B(A)` 的构造器循环依赖，是否需要像部分框架那样引入半成品缓存尝试解决？
- **采用方案**：在 `createBean` 调用 `constructor.newInstance` 之前，一次性完成循环检查、具体类检查、唯一 `public` 构造器检查以及沿继承链覆写规则的 `@Init`/`@Destroy` 校验；对于构造器循环依赖，直接构造完整路径字符串并抛出 `CircularDependencyException`，不引入提前暴露缓存。
- **放弃的替代方案**：在实例化时边创建边校验，或尝试通过延迟代理打破构造器循环。前者会导致非法 Bean 触发多余构造副作用；后者在构造器参数阶段无法绕开“必须先拿到参数实例才能调用构造器”的 Java 语言限制，还会大幅增加状态复杂度。
- **收益与代价**：错误发现时机确定、失败后无脏对象或残留构造计数，且在 `finally` 复位 `creatingBeans` 后容器立即可恢复服务后续无关 Bean；代价是不支持构造器互相依赖的自动破解，业务与测试组件需保持无环构造依赖。

---

## 6. 设计模式说明与概念辨析

### 6.1 P01 工厂思想

- **解决的问题**：应用入口和业务服务不应在各处硬编码 `new` 协作对象，也不应自行处理递归依赖、反射构造及异常封装；容器需要在不写死任何 `demo-venue` 或 `demo-library` 业务类型的情况下，根据 `BeanDefinition` 统一创建未知具体类。
- **关键类与方法**：
  - [DefaultBeanFactory.java](../minispring-core/src/main/java/edu/minispring/core/internal/DefaultBeanFactory.java)：`getBean(String)`、`getBean(Class<T>)`、`resolveBean(BeanDefinition)`、`createBean(BeanDefinition)`、`resolveDependency(String, Parameter)`、`instantiate(...)`；
  - [BeanDefinition.java](../minispring-core/src/main/java/edu/minispring/core/internal/BeanDefinition.java)。
- **一次可观察的运行过程**：在 `DefaultBeanFactoryTest`（`T04`）和 `CoreIntegrationTest`（`T01`、`T13`）中，测试类将工厂完全未静态导入的独立测试类（如 `SingletonConsumer`、`PlainGreeting`）注册为 `BeanDefinition`。调用 `factory.getBean(SingletonConsumer.class)` 时，工厂读取其唯一 `public` 构造器，递归查找并构造依赖 `TrackedSingleton`，反射注入参数并完成初始化后返回可用实例。
- **直接替代方案**：由 `VenueAssembly` 或业务服务直接 `new VenueService(new VenueStore(), new EmailNoticeSender())` 手工装配。
- **收益与代价**：核心模块与业务模块完全解耦，新业务类型只需注册定义即可复用全部注入与生命周期机制；代价是引入反射实例化、`InvocationTargetException` 解包及依赖查找异常，同时将错误检查从编译期推迟到运行期。本处采用通用反射工厂统一创建注册类，不将其硬称为针对单一产品族的 GoF 工厂方法模式。
- **关联测试编号**：`T01`、`T04`、`T05`–`T07`、`X03`、`X04`。

### 6.2 P02 作用域策略

- **解决的问题**：不同 Bean 在容器内的复用策略不同（如共享仓储 `VenueStore` 需要单例，每次获取新建对象的服务需要原型），工厂主流程需要屏蔽“查缓存复用”与“每次重建”的分支差异。
- **关键类与方法**：
  - [Scope.java](../minispring-core/src/main/java/edu/minispring/core/internal/Scope.java)：`get(String name, Supplier<Object> creator)`、`clear()`；
  - [SingletonScope.java](../minispring-core/src/main/java/edu/minispring/core/internal/SingletonScope.java)、[PrototypeScope.java](../minispring-core/src/main/java/edu/minispring/core/internal/PrototypeScope.java)；
  - `DefaultBeanFactory.resolveBean(BeanDefinition)`。
- **一次可观察的运行过程**：`DefaultBeanFactory.resolveBean` 根据 `definition.scope()` 选择 `singletonScope` 或 `prototypeScope`，统一调用 `scope.get(name, () -> createBean(definition))`。在 `T02` 中连续获取两次 `SINGLETON` 时，`SingletonScope` 仅回调一次 `creator` 并缓存对外引用，两次 `assertSame` 为真；在 `T03` 中连续获取两次 `PROTOTYPE` 时，`PrototypeScope` 每次直接执行 `creator`，返回不同对象且各自初始化一次。
- **直接替代方案**：在 `DefaultBeanFactory.resolveBean` 内部直接用 `if (scope == SINGLETON)` 分支内联管理 `Map` 缓存与原型创建。
- **收益与代价**：将缓存读写、空值保护与清理语义收敛到独立策略类，职责清晰且便于隔离测试；代价是增加了 `Scope` 接口与两个策略对象，若未来新增第三种作用域仍需扩展 `ScopeType` 枚举并调整 `resolveBean` 的分派点。
- **关联测试编号**：`T02`、`T03`、`T04`、`X09`。

### 6.3 Bean 作用域与 GoF Singleton / Prototype 的区别

1. **单例作用域 vs GoF Singleton**：GoF 单例模式通过私有构造器和全局静态访问点保证**整个 JVM 类加载器范围内该类只有一个实例**，调用方通常直接依赖具体静态入口。MiniSpring 的 `SINGLETON` 作用域是以**容器实例 + 注册 Bean 名称**为范围，同一 `DefaultBeanFactory` 内同名 Bean 返回同一最终引用，但两个独立容器获取同名单例会得到两个互相隔离的不同实例（`X09`），同一实现类也可以不同名称注册为多个独立单例或供多份配置复用。
2. **原型作用域 vs GoF Prototype**：GoF 原型模式通过已有对象的 `clone()` 方法复制自身来避免重复高代价初始化；而 MiniSpring 的 `PROTOTYPE` 作用域由 `PrototypeScope` 在每次请求时通过 `creator` 重新走完构造器注入、依赖解析、初始化回调与代理增强流程（`T03`），不依赖对象拷贝机制，也不会被容器缓存或自动销毁（`X09`）。

---

## 7. 特别复核：CoreIntegrationTest 中 X09 集成测试复核结论

依据项目组统稿要求，本人对照当前 `master` 分支的 [CoreIntegrationTest.java](../minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java#L223-L255) 与 [DefaultBeanFactoryTest.java](../minispring-core/src/test/java/edu/minispring/core/internal/DefaultBeanFactoryTest.java#L264-L283) 对 **X09 集成测试**进行了逐项核查：

- **覆盖场景核对**：成员 E 补充的 `isolatesContextsAndDoesNotDestroyPrototype()` 通过两个独立的真实 `MiniApplicationContext`（`first` 与 `second`）注册同名 `"shared"` 单例，同时在 `first` 注册 `"prototype"` 原型：
  1. 断言同一容器内多次获取 `"shared"` 返回同一引用（`assertSame`），而两个独立容器的 `"shared"` 引用不同（`assertNotSame`），从公开容器入口验证了单例作用范围限定在“容器 + Bean 名称”。
  2. 断言连续两次获取 `"prototype"` 返回不同实例（`assertNotSame`），且关闭两个容器后两个原型实例的 `destroyCount` 均为 `0`。
  3. 测试同时将两个单例在 `close()` 后的 `destroyCount == 1` 作为**正向对照组**，排除了“容器销毁回调根本未执行导致计数为 0”的假阴性可能，弥补了原工厂单测只测独立工厂实例且未设置单例销毁正对照的边界不足。
- **复核结论**：**通过**。该集成用例符合 `DefaultBeanFactory` 与 `SingletonScope`/`PrototypeScope` 的实现语义，与 [acceptance.md](../Task_E/acceptance.md#L141) 及 [test-results.csv](../Task_E/evidence/test-results.csv#L60) 中的执行记录完全一致，同意签收。

---

## 8. 工作汇总与 AI 使用核对

### 8.1 个人总结

本次负责 `DefaultBeanFactory` 与场地登记业务，让我直观体会到 IoC 容器把“对象创建图”与“生命周期管理”从业务入口抽离出来的价值。开发过程中最大的难点不在正常路径的反射调用，而在各种失败与边界状态下的一致性约束：构造器或 `@Init` 失败时不能污染单例缓存与 `creatingBeans` 栈；增强返回 JDK 代理后，销毁阶段必须针对内部保留的 `rawTarget` 逆序执行 `@Destroy`；继承链上子类覆写父类回调方法时，必须以子类自身注解状态覆盖父类定义。通过自行构造 `StubBeanDefinitionRegistry` 与 `RecordingBeanEnhancer` 替身独立验证这些约束，再与成员 A、C、E 的真实实现联调通过，让我切身体会到契约先行、面向接口隔离以及在失败路径上写足状态不变式断言的重要性。

### 8.2 AI 使用与人工核对说明

- **AI 辅助内容**：在编码与文档阶段使用 AI Coding Agent 辅助梳理 `DefaultBeanFactory` 的异常矩阵、生成工厂与场地业务初始实现、编写单测骨架以及绘制时序图并整理本报告初稿。
- **代表性设计或修复决策**：
  1. **规避 `Map.computeIfAbsent` 递归并发修改**：在实现 `SingletonScope.get` 时识别出递归注入依赖会修改同一个 `LinkedHashMap`，明确改用 `containsKey` → `creator.get()` → `put` 显式缓存流程，避免 Java 9+ 下的 `ConcurrentModificationException`。
  2. **修正 `VenueService.reserve` 业务步骤顺序**：在复查合并代码对照任务书 §6.1 时，发现最初实现存在“先拼回执字符串、再调用 `store.save`”的顺序偏差，随后将其调整为严格“先保存记录 → 再生成回执 → 再发送通知”并重跑 `demo-venue` 单测验证通过。
- **人工核对方法**：所有 AI 生成的代码与测试均逐条对照 [接口与规范.md](../分工和接口文档/接口与规范.md) 核验方法签名、异常类型与触发顺序；单测全部基于真实容器行为边界编写计数与引用断言（不依赖控制台打印）；最终对照 [acceptance.md](../Task_E/acceptance.md)、[design-acceptance.md](../Task_E/design-acceptance.md) 及 [test-results.csv](../Task_E/evidence/test-results.csv) 逐行确认了 `DefaultBeanFactoryTest`（14/14）、`VenueServiceTest`（2/2）与集成测试 `CoreIntegrationTest#X09`、`VenueIntegrationTest` 的真实通过记录。
