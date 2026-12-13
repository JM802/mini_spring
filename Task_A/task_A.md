# Task A 实现与测试验收

A 负责容器入口、Bean 定义注册、组件扫描（选做 B）、访问统计和场地装配。依据[任务要求](../task.md)、[分工](../分工和接口文档/分工.md)和[接口与规范](../分工和接口文档/接口与规范.md)验收。

**验收结果**　A 的 12 个单元测试全部通过。合并后，真实工厂、扫描注入和场地代理相关的集成测试也全部通过。2026-12-11 的 JDK 21 全量复测共执行 78 个测试，失败、错误、跳过均为 0，已包含 A 的 12 个测试。

## 测试

| 测试内容 | 测试结果 |
| --- | --- |
| T01 按名称和接口获取 Bean | 通过。两次获取返回同一个单例，调用业务方法返回 `hello`。 |
| T12 两次获取成功后查询未注册的名称 | 通过。原样抛出 `NoSuchBeanException`。总请求数、成功数、失败数从 `(2,2,0)` 变为 `(3,2,1)`，旧快照不变。 |
| T13 获取服务时递归查找依赖 | 通过。工厂查找两次，外部只计一次成功。加入统计后，单例仍复用，原型每次新建，代理拦截顺序不变。 |
| S01 扫描父包及子包并获取组件 | 通过。仅登记直接标注的具体组件，按全限定名排序，默认单例。`URLService` 注册为 `uRLService`。扫描和启动时未构造对象，首次获取时完成依赖注入。 |
| S02 比较扫描与显式注册的效果 | 通过。两种方式均只初始化一次，注入结果、代理行为和拦截顺序一致。 |
| S03 扫描结果与已有定义重名，或两个子包内的组件重名 | 通过。两种情况均抛出 `DuplicateBeanException`，整批拒绝，原定义仍可获取，其他新组件均未写入。 |
| X01 显式注册同名 Bean | 通过。第二次注册立即抛出 `DuplicateBeanException`，原定义未被覆盖。 |
| X02 关闭容器后获取 Bean | 通过。抛出 `ContextStateException`，失败数增加 1，统计快照仍可读取。 |
| X07 启动前获取 Bean，启动后再次注册、扫描或启动 | 通过。启动前两次获取均失败，统计为 `(2,0,2)`，工厂未收到请求。启动后三种操作均被拒绝，统计不变，首次合法获取才触发构造。 |
| X11 反射检查五个注解 | 通过。五个注解均在运行时保留。`Component` 用于类型，`Qualifier` 用于参数并提供 `String value()`，`Init`、`Destroy`、`Monitored` 用于方法。 |
| X16 使用非法参数获取 Bean，扫描非法包名和合法空包 | 通过。名称为 null、名称为空白、类型为 null 各计一次失败。非法包名 `edu..bad` 被拒绝，扫描空包后定义和统计不变。状态错误优先于参数错误。 |
| 工厂关闭时再次获取 Bean 并抛出异常 | 通过。获取被拒绝，关闭异常原样传出，注册表已清空。再次关闭后工厂关闭次数仍为 1，统计为 `(1,0,1)`。 |
| 检查注册表精确查名、候选顺序、只读快照和非法定义 | 通过。名称 `" a "` 只能按原串命中。候选保持注册顺序，旧快照不变且不可修改。空白名称、空类型、接口和抽象类均被拒绝，批量注册冲突后原有两项保持不变。 |
| T14 通过真实容器调用场地登记服务 | 通过。登记和邮件各新增一条记录，监控顺序为 `log-enter → timer-start → elapsed-nanos → timer-end → log-exit`，耗时只上报一次且非负。 |
| V01 为小林登记活动 `A-801`，场地为 `教学楼 201` | 通过。保存 `A-801:教学楼 201`，登记数为 1。返回 `场地已登记:A-801:教学楼 201`，小林收到一次内容相同的模拟邮件。 |
| V02 两次按 `VenueOperations` 获取服务并调用 | 通过。两次获取返回同一个 JDK 动态代理，第二次获取后调用仍触发监控。 |

## 类和职责

| 位置 | A 负责的实现 |
| --- | --- |
| `minispring-core/src/main/java/edu/minispring/core` | Context、BeanFactory、统计记录、TraceSink、注解及框架异常声明。 |
| `core/internal` | BeanDefinition、非 final 的 BeanDefinitionRegistry、ManagedBeanFactory 声明、MetricsBeanFactory 和扫描实现。注册表可供 B 测试子类覆写。 |
| `demo-venue/src/main/java/edu/minispring/venue` | VenueAssembly、VenueDemo；业务类由 B 实现。 |
| `minispring-core/src/test/java` | 同包 Context 和扫描测试，测试夹具放独立包及子包。 |

E 维护父 POM、模块 POM、README 和跨模块测试，依赖变动由 E 合入。B 负责工厂、作用域、注入及生命周期。C 负责代理及拦截器。D 负责图书业务与装配。跨线缺陷交对应文件负责人修复。

## 注册表和扫描

1. 用 `LinkedHashMap<String, BeanDefinition>` 保存不可变定义。`register` 走 `registerAll` 的同一校验路径。将本批定义放在临时有序映射，遍历时验证参数和实现类型，并检查已有名称与批内名称。整批通过后才写入注册表。拒绝接口、抽象类和其他不可实例化类型，具体类的 public 构造器及生命周期约束留给 B 首次创建时检查。名称非空白后保留原字符串。
2. `findByName` 精确匹配，缺失抛 `NoSuchBeanException`。`findByType` 按 `type.isAssignableFrom(implementation)` 返回所有候选，由 B 判断缺失或歧义。`findByType` 与 `definitions` 返回注册顺序的只读快照，后续注册不改变旧快照。
3. `scan` 先检查 NEW，再检查包名。用 `SourceVersion.isName(basePackage, SourceVersion.RELEASE_21)` 校验 Java 标识符，拒绝空白、空段和关键字。以同一个应用类加载器执行 `getResources(basePackage.replace('.', '/'))` 和 `Class.forName(binaryName, false, loader)`。对 `file:` URL 先转 URI 再转 `Path`，允许路径有空格及中文。用 try-with-resources 关闭 `Files.walk`，以包目录的相对路径构造二进制类名，跳过 `package-info.class` 等元数据。用 `getDeclaredAnnotation(Component.class)` 检查直接注解，排除接口与抽象类等不可实例化类型。构造器数量和回调签名仍由 B 在首次获取时检查。目录读取或候选加载失败应带上包名或类名报错，失败前不提交已扫描定义。
4. 对跨目录重复发现的同一全限定名先去重，再按全限定名排序，取简单类名首字符小写形成名称，scope 为 singleton，一次 `registerAll`。同简单类名的不同类仍应冲突。零候选成功。JAR、模块路径和自定义类加载器不在范围内。
5. 使用独立探针记录静态初始化和构造，避免测试提前读取组件静态字段。类字面量本身不触发初始化。夹具应编译至测试 classpath，扫描路径由类加载器解析。

## Context、统计与关闭

Context 持有同一个注册表和原始 `ManagedBeanFactory`。正式构造使用 `new DefaultBeanFactory(registry, new ProxyFactory(sink))`，测试构造器使用 `factoryBuilder.apply(registry)`。外部获取按 Context → `MetricsBeanFactory` → 私有 `BeanFactory` 委托 → 原始工厂的顺序执行。私有委托先判断 RUNNING，再校验参数，最后调用原始工厂的对应重载。NEW、CLOSED 和非法参数因此也进入失败统计。B 的递归查找留在原始工厂内部。

两个获取重载各只委托一次。在 `finally` 统一按调用是否成功返回递增一个计数器，让异常沿原调用栈传播。总数由成功数和失败数相加。`getBeanAccessStats` 每次返回不可变记录。注册、扫描、启动、关闭和读取快照均不计数。

| 状态 | 注册、扫描、启动 | 获取 | 关闭 |
| --- | --- | --- | --- |
| NEW | 注册和扫描仅登记。`start()` 只切换到 RUNNING。 | 抛 `ContextStateException`，计一次失败。 | 先设为 CLOSED，再关闭原始工厂。 |
| RUNNING | 抛 `ContextStateException`。 | 校验后交给工厂，按结果计数。 | 先设为 CLOSED，再关闭原始工厂。 |
| CLOSED | 抛 `ContextStateException`。 | 抛 `ContextStateException`，计一次失败。 | 直接返回。 |

异常消息注明操作与当前状态。原始工厂负责销毁与自身引用清理，执行其 `close()` 后由 Context 在 `finally` 中清空 A 的定义表，即使销毁失败也保持 CLOSED。定义表的清理入口属于 A 的内部实现，由 `BeanDefinitionRegistry` 提供 `clear()`，不列入 B 的依赖契约。统计对象在关闭后仍可读取。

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

`VenueDemo.main` 使用 try-with-resources 管理 Context。用 `ctx.getBean(VenueOperations.class)` 获取服务，调用 `reserve("A-801", "教学楼 201", "小林")`，输出回执和 `getRegisteredCount()` 的结果。演示输出该回执和登记数 `1`。通知内容、仓储记录、引用身份和代理轨迹以 E 的集成断言验收。

## 设计模式与验收依据

- **P03 外观**。业务通过 `MiniApplicationContext` 注册、启动、获取和关闭。相比直接操作注册表、工厂和代理工厂，统一入口减少了业务对内部类的依赖，代价是上下文需要协调装配和状态检查。T01、T14 验证入口及真实调用。
- **P06 装饰器**。`MetricsBeanFactory` 实现 `BeanFactory` 并持有同接口委托。相比直接修改 `DefaultBeanFactory`，统计可以独立维护，代价是增加一层委托并需区分外部请求与递归查找。T12、T13 验证统计、异常及对象引用。

## 测试记录与复现

分支阶段使用 Maven 3.9.16、JDK 24.0.2 和 `--release 21`，A 的 12 项单测与 4 项基线测试均通过。临时装配探针确认两个入口均返回 RUNNING 容器，四项单例定义顺序正确，初始快照为 `(0,0,0)`，自定义 TraceSink 按原引用传入，默认实现记录了事件和 17 纳秒的探针值。当时工厂仍为骨架，演示在获取接口时因 `UnsupportedOperationException` 退出，退出码为 1，未执行登记。

合并后 E 使用 Maven 3.9.16 和 Eclipse Adoptium 21.0.13.1 完成全量复测，构建成功，场地演示退出码为 0。上述结果依据[验收记录](../Task_E/acceptance.md)、[构建日志](../Task_E/acceptance.log)和[逐方法测试清单](../Task_E/evidence/test-results.csv)。最终源码压缩包解压复验属于独立交付检查。

在项目根目录使用 JDK 21 执行以下命令。离线模式需要本机已缓存依赖。

```powershell
mvn -version
mvn -o -B -ntp -pl minispring-core '-Dtest=MiniApplicationContextTest,ComponentScannerTest' test
mvn -o -B -ntp -pl minispring-tests -am '-Dtest=CoreIntegrationTest,VenueIntegrationTest' '-Dsurefire.failIfNoSpecifiedTests=false' test
mvn -o -B -ntp clean verify
java -cp 'demo-venue/target/classes;minispring-core/target/classes' edu.minispring.venue.VenueDemo
```

各模块的 `target/surefire-reports/` 保存本次运行的 XML。按测试类和方法名核对执行状态，确认没有失败、错误或跳过。
