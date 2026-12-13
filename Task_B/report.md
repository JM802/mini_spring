# Bean 工厂、生命周期与场地登记

## 1. Bean 获取的计算模型

### 1.1 输入、输出与状态

应用调用 `getBean(String name)` 按名称查找，或用 `getBean(Class<T> type)` 按类型查找。名称必须包含非空白字符，类型参数必须有值。查找成功后，调用方得到原始实例或 JDK 代理。按类型查找时，工厂还要检查返回对象能否赋给请求类型。容器关闭后拒绝新的获取请求。

[DefaultBeanFactory](../minispring-core/src/main/java/edu/minispring/core/internal/DefaultBeanFactory.java) 分别记录查找、创建和销毁所需的状态。

| 状态 | 内容及用途 |
| --- | --- |
| `registry` | 保存 Bean 定义，支持按名称精确查找和按类型筛选候选 |
| `singletonScope.cache` | 按名称保存可供调用方复用的单例引用，包括已经生成的代理 |
| `creatingBeans` | 用 `LinkedHashSet` 记录当前递归路径上的名称，保留加入顺序，便于还原循环路径 |
| `initializedSingletons` | 按创建完成顺序保存名称、原始对象及销毁方法 |
| `closed` | 初值为 `false`，首次关闭时置为 `true` |

### 1.2 查找、创建与关闭规则

| 规则 | 条件 | 工厂行为与结果 |
| --- | --- | --- |
| R-B1 | 工厂已关闭 | 拒绝获取，抛出 `ContextStateException` |
| R-B2 | 名称为 `null` 或全空白，或类型为 `null` | 抛出 `IllegalArgumentException` |
| R-B3 | 名称不存在或类型候选数为 0 | 抛出 `NoSuchBeanException`，构造次数为 0 |
| R-B4 | 按类型查得多个候选 | 抛出 `AmbiguousBeanException`，列出冲突名称 |
| R-B5 | 单例缓存命中 | 返回已有引用，跳过创建过程 |
| R-B6 | 当前创建路径已包含该名称 | 抛出 `CircularDependencyException`，报告完整路径，如 `A→B→A` |
| R-B7 | 类无法实例化、公开构造器数量不等于 1，或生命周期声明非法 | 在构造前抛出 `BeanCreationException` |
| R-B8 | 构造参数有 `@Qualifier` | 按限定名称解析，检查实现类和最终对象的类型。名称缺失时报 `NoSuchBeanException`，类型错误时报 `BeanTypeException` |
| R-B9 | 构造参数没有限定名称 | 按类型递归解析唯一候选。缺失、歧义分别按 R-B3、R-B4 处理，结果类型不符时报 `BeanTypeException` |
| R-B10 | 依赖解析、构造、初始化及增强全部成功 | 返回最终引用。单例另登记原始目标并缓存对外引用，原型每次重新创建 |
| R-B11 | 创建过程中任一步失败 | 清除当前创建标记，失败对象不进入缓存和销毁列表。构造或初始化异常由 `BeanCreationException` 保留原始原因 |
| R-B12 | 最终对象无法赋给请求类型 | 抛出 `BeanTypeException`，例如按实现类获取 JDK 代理 |
| R-B13 | 调用 `close()` | 首次关闭时按逆序清理单例，汇总失败并抛出 `BeanDestructionException`。重复关闭直接返回 |

### 1.3 计算不变式与测试依据

同一容器中，同名的单例在创建成功后始终返回同一引用。创建路径只包含当前还在解析的 Bean，成功返回和异常退出都必须移除本次加入的名称。单例的销毁回调只作用于原始对象，每个回调至多执行一次。

| 规则 | 验收编号 | 可观察结果 |
| --- | --- | --- |
| R-B3、R-B4、R-B9 | X03、T05 | 缺失候选时已有对象的构造计数仍为 0，多个候选且缺少限定名时报告歧义 |
| R-B5、R-B10 | T02、T03、T04 | 单例只初始化一次，原型每次获取都初始化。注入单例的原型随该单例复用 |
| R-B6 | T07 | 连续两次请求都报告 `A→B→A`，随后可以取得无关 Bean |
| R-B7 | X04、X13 | 构造器或回调声明非法时构造次数为 0，覆写方法按子类声明判断 |
| R-B8、R-B12 | T06、T11 | 限定名选中正确依赖，接口注入得到代理，按具体类查找代理时报类型错误 |
| R-B11 | X08 | 首次构造或初始化失败后，第二次重新创建并成功返回，构造计数为 2 |
| R-B13 | T08、X06、X09 | 单例逆序销毁，单个回调失败后仍清理其余对象，原型销毁计数为 0 |

[工厂单元测试](../minispring-core/src/test/java/edu/minispring/core/internal/DefaultBeanFactoryTest.java)用计数器和对象引用检查上述规则。[核心集成测试](../minispring-tests/src/test/java/edu/minispring/tests/CoreIntegrationTest.java)从公开入口核对代理类型与容器隔离。

### 1.4 按类型获取 Bean 的伪代码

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
    ctor = validateConcreteClassAndSinglePublicCtor(def)          // R-B7
    callbacks = inspectLifecycleCallbacks(def.impl)        // R-B7
    creatingBeans.add(def.name)
    try:
        args = [resolveDependency(def.name, p) for p in ctor.parameters] // R-B8, R-B9
        rawTarget = instantiate(ctor, args)
        invokeInit(rawTarget, callbacks.init)
        exposed = requireNonNull(enhancer.enhance(def.name, rawTarget))
        if def.scope == SINGLETON:
            initializedSingletons.add((def.name, rawTarget, callbacks.destroy))
        return exposed                                     // R-B10
    finally:
        creatingBeans.remove(def.name)                     // R-B11
```

## 2. 构造器注入与生命周期

### 2.1 首次获取与缓存复用

应用调用 `MiniApplicationContext.getBean` 时，`MetricsBeanFactory` 将请求交给上下文中的委托对象。通过运行状态和参数检查后，`DefaultBeanFactory` 查询定义，`resolveBean` 按 `ScopeType` 选择作用域并调用 `scope.get(name, creator)`。无论查找成功还是抛出异常，外层都记录一次结果。

第一次获取单例时，`SingletonScope` 调用 `creator.get()` 创建对象，并缓存返回的引用。后续请求直接读取缓存。构造器参数的递归查找由工厂内部完成，因此增加一个依赖也不会增加外部请求数（T13）。

### 2.2 递归注入与循环检测

假设 A 的构造器需要 B，B 又需要 A。工厂依次把 A、B 加入创建路径，再次遇到 A 时，`buildCircularPath` 将重复名称追加到路径末尾，得到 `A→B→A`。异常沿调用栈返回时，各层在 `finally` 中移除自己加入的名称。T07 连续发起两次请求，检验第二次能否还原同一条完整路径。

对于没有循环的依赖，工厂先检查类能否实例化、是否恰有一个公开构造器、生命周期方法声明是否合法，再逐个解析参数。有 `@Qualifier` 时先检查限定名与实现类型，缺少限定名时按参数类型查找。取得依赖后还要检查运行时类型，因为 JDK 代理可以实现业务接口，却无法赋给具体实现类。

参数就绪后，工厂通过反射调用构造器。构造器或初始化方法抛出的异常会由反射包装，工厂取出原始异常作为 `BeanCreationException` 的原因。依赖缺失、类型不符和循环依赖各自保留对应的异常类型。

### 2.3 初始化、增强与销毁

`inspectLifecycleCallbacks` 从实现类逐级检查父类，直到 `Object`。工厂检查实现类自身声明的全部方法和父类的公开方法，按方法名和参数类型识别覆写。子类覆写后，以子类方法上的注解为准。每类回调至多有一个有效方法，且必须是公开、非静态、无参、返回 `void` 的实例方法（X13）。

构造完成后，工厂在原始目标上执行 `@Init`，再调用 `BeanEnhancer.enhance`。增强成功后，工厂为单例登记原始目标和销毁方法，作用域缓存最终返回的引用。若依赖先于服务完成初始化，关闭时便先销毁服务，再销毁它依赖的对象。

首次调用 `close()` 时，工厂设置关闭标志，复制销毁列表，清空列表、作用域缓存和创建路径，随后按快照的逆序调用 `@Destroy`。某个回调失败时，工厂继续清理其余单例，最后将首个异常作为 `BeanDestructionException` 的原因，其余异常通过 `addSuppressed` 附加。重复关闭不会再次执行回调。原型实例由调用方管理（T08、X06、X09）。

## 3. Bean 创建与注入时序

![图 3 Bean 创建与注入时序图](figures/Bean创建与注入时序图.png)

**图 3　Bean 创建与注入时序图**

`VenueAssembly` 注册 `venueStore`、`campusNotice`、`emailNotice` 和 `venueService` 四个单例。图 3 只追踪本次登记涉及的依赖。调用 `start()` 后，容器进入 `RUNNING` 状态，首次请求 `VenueOperations` 时才开始创建服务。

`VenueService` 的第一个构造参数按类型匹配 `VenueStore`。第二个参数有两个候选，`@Qualifier("emailNotice")` 指定 `EmailNoticeSender`，因此这条路径无需创建 `campusNotice`。工厂将两个依赖传给服务构造器，完成初始化检查后为 `reserve` 生成接口代理。第二次查找使外部请求数再增加 1，返回的仍是第一次缓存的代理（V02）。

## 4. 场地登记

### 4.1 接口与协作对象

| 组件 | 源码文件 | 职责 |
| --- | --- | --- |
| `VenueOperations` | [VenueOperations.java](../demo-venue/src/main/java/edu/minispring/venue/VenueOperations.java) | 公开业务接口，声明 `reserve(activityId, room, leader)` 与 `getRegisteredCount()` |
| `VenueService` | [VenueService.java](../demo-venue/src/main/java/edu/minispring/venue/VenueService.java) | 业务实现类。构造器接收 `VenueStore` 与 `@Qualifier("emailNotice") NoticeSender`。`reserve` 标注 `@Monitored` |
| `VenueStore` | [VenueStore.java](../demo-venue/src/main/java/edu/minispring/venue/VenueStore.java) | 内存登记仓储。`save` 校验非空白后按序追加记录。`findAll` 返回 `List.copyOf` 只读快照 |
| `NoticeSender` / `Delivery` | [NoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/NoticeSender.java)、[Delivery.java](../demo-venue/src/main/java/edu/minispring/venue/Delivery.java) | 场地通知接口与发送记录值对象 `Delivery(recipient, message)` |
| `EmailNoticeSender` / `CampusNoticeSender` | [EmailNoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/EmailNoticeSender.java)、[CampusNoticeSender.java](../demo-venue/src/main/java/edu/minispring/venue/CampusNoticeSender.java) | 两个 `NoticeSender` 实现。均校验参数非 `null` 且非空白，按序记录发送历史并提供 `getDeliveries()` 只读快照 |

### 4.2 登记顺序与通知失败

[VenueService.reserve](../demo-venue/src/main/java/edu/minispring/venue/VenueService.java) 接收活动编号、场地和负责人。任一参数为 `null` 或全空白时，方法抛出 `IllegalArgumentException`。通过检查的字符串保留原值。

服务先把 `活动编号:场地名称` 写入仓储，再生成 `场地已登记:活动编号:场地名称`，将同一份回执发给负责人并返回给调用方。通知失败时，调用方收到原异常，登记记录仍可查询。

### 4.3 验收结果

| 编号 | 测试入口 | 验证结果 |
| --- | --- | --- |
| V01 | [VenueServiceTest](../demo-venue/src/test/java/edu/minispring/venue/VenueServiceTest.java) | 小林登记活动 A-801，仓储新增一条 `A-801:教学楼 201`，邮件正文与返回的回执一致。仓储与邮件记录的快照均不可修改 |
| X14 | `VenueServiceTest` | 通知替身在读取记录后抛出预设异常。服务只尝试发送一次，调用方收到原异常，登记数仍为 1 |
| T14、V01 | [VenueIntegrationTest](../minispring-tests/src/test/java/edu/minispring/tests/VenueIntegrationTest.java) | 通过容器取得服务，检查回执、记录、收件人及拦截顺序。代理只上报一次耗时，数值非负 |
| V02 | `VenueIntegrationTest` | 两次获取返回同一个 JDK 代理，再次登记仍触发完整的拦截链 |

X14 的通知替身在 `send` 内查询仓储，能直接验证发送前记录已保存。回执字符串的生成时机则通过检查 `store.save(record)` 与字符串拼接语句的先后顺序确定。

## 5. 框架设计决策

### 5.1 单例的对外引用与销毁对象

应用通过业务接口拿到代理，而 `@Destroy` 可能只声明在实现类上。若只保存代理，关闭时便很难定位原始对象的回调。为此，`SingletonScope` 按名称缓存对外引用，`DefaultBeanFactory` 按初始化顺序另存原始对象。这需要在关闭时清理两处数据，但作用域实现只需处理对象的创建和复用。

创建服务时，递归解析依赖可能向同一个 `LinkedHashMap` 写入其他单例。在 `computeIfAbsent` 的映射函数内修改这张表可能触发 `ConcurrentModificationException`。因此，`SingletonScope.get` 先查缓存，未命中时在映射函数之外完成创建，成功后再写入缓存。

### 5.2 构造前校验与循环处理

如果等到实例化后才检查回调签名，非法 Bean 的构造器可能已经产生副作用。工厂把构造器和回调校验放到实例化之前，X04 和 X13 据此检查构造次数是否为 0。对于构造器循环依赖，项目选择直接报告路径。引入延迟代理还需要处理代理类型和目标就绪时机，当前实现要求应用消除构造器依赖环。

## 6. 设计模式

### P01 工厂思想

手工装配场地服务时，入口需要依次创建仓储、通知组件和服务。`DefaultBeanFactory.createBean` 根据 `BeanDefinition` 确定实现类，交给 `resolveDependency` 解析构造参数，再由 `instantiate` 创建实例。T01 和 T04 用独立测试类验证了这条路径，T05–T07 检查候选歧义、限定名和循环依赖。

工厂可以处理新注册的类型，核心模块无需导入业务类。相应地，依赖缺失和反射调用错误要到运行时才能发现。这里采用的是通用反射工厂，创建逻辑集中在同一实现中。

### P02 作用域策略

`DefaultBeanFactory.resolveBean` 把创建操作交给 `Scope.get`。`SingletonScope` 只在缓存未命中时调用创建函数，`PrototypeScope` 每次都调用。T02、T03 分别比较返回引用与初始化次数。T04 还检查了单例持有的原型依赖，后续调用沿用构造时注入的那一个实例。

若把缓存分支直接写入工厂，工厂就要同时维护两种复用规则。独立的作用域类便于分别测试，但增加一种作用域时仍需扩展 `ScopeType` 并调整工厂的选择逻辑。

### Bean 作用域与 GoF 模式

GoF Singleton 由类自身限制实例的创建。MiniSpring 将单例范围限定在容器和注册名称内，同一个类可以按不同名称注册，在不同容器中也能各自创建。GoF Prototype 通过复制已有对象得到新对象。MiniSpring 的原型作用域每次都重新解析依赖、调用构造器并执行初始化。

## 7. X09 容器隔离复核

`CoreIntegrationTest.isolatesContextsAndDoesNotDestroyPrototype()` 在两个独立容器中注册同名单例 `shared`。同一容器内多次查找的引用相同，跨容器比较则不同。第一个容器还创建了两个不同的原型。关闭后，单例各执行一次销毁回调，两个原型的 `destroyCount` 均为 0。单例的回调计数同时表明关闭流程已执行。

## 8. 个人总结

### 实现与体会

我负责 Bean 工厂、构造器注入、作用域、生命周期和场地登记。实现单例管理时，我需要为同一个 Bean 保存两种引用。业务调用要经过代理，关闭容器时却要在原始对象上执行销毁方法。把这两种用途分开后，我可以分别检查应用拿到的引用和实际收到回调的对象。

我用 `StubBeanDefinitionRegistry` 和 `RecordingBeanEnhancer` 单独测试工厂，再与容器和代理实现联调。创建失败后的第二次请求尤其值得检查。如果上一次调用留下了创建标记，重试就可能误报循环依赖。为此，我同时核对了重试时的构造次数和异常路径。

### AI 使用与核对

我使用 AI Coding Agent 梳理异常条件，起草工厂、场地服务和单元测试，并辅助绘制时序图、整理报告。核对递归装配时，我检查了缓存写入时机，改用先查找、再创建、最后写入的顺序。

复查场地服务时，我发现原实现先拼接回执再保存记录，两种顺序生成的回执相同。对照任务书第 6.1 节，我把拼接语句移到 `store.save` 之后，重新运行场地单元测试，并查阅了[测试清单](../Task_E/evidence/test-results.csv)中工厂 14 次、场地 2 次单测及 X09、V01、V02 的集成记录。
