# Task A 测试与验收记录

本次验收对象为 `task_A` 分支的成员 A 交付。A 的 12 项独立测试及现有 4 项基线契约测试均通过。场地装配的启动和定义核对通过。真实注入、代理和场地登记须待 B、C 的实现及 E 的集成用例合入后签收。执行环境使用 Maven 3.9.16、JDK 24.0.2 和 `javac --release 21`。JDK 21 运行时复验待补。

## 执行结果

在 `F:\software_design\期末作业` 根目录运行以下命令。离线构建使用本机已缓存的依赖。

```powershell
mvn -version
mvn -o -B -ntp -pl minispring-core '-Dtest=MiniApplicationContextTest,ComponentScannerTest' test
mvn -o -B -ntp clean verify
```

6.1 Terra 执行定向测试，主 agent 从清理后的构建目录复跑 `clean verify`，核对编译日志和 Surefire XML。Maven 父工程与四个模块全部构建成功。

| Surefire 测试类 | 执行 | 失败 | 错误 | 跳过 |
| --- | ---: | ---: | ---: | ---: |
| `MiniApplicationContextTest` | 8 | 0 | 0 | 0 |
| `ComponentScannerTest` | 4 | 0 | 0 | 0 |
| `BaselineContractTest` | 4 | 0 | 0 | 0 |
| 合计 | 16 | 0 | 0 | 0 |

运行记录可在 [Context XML](../minispring-core/target/surefire-reports/TEST-edu.minispring.core.MiniApplicationContextTest.xml)、[扫描 XML](../minispring-core/target/surefire-reports/TEST-edu.minispring.core.ComponentScannerTest.xml) 和 [基线 XML](../minispring-tests/target/surefire-reports/TEST-edu.minispring.tests.BaselineContractTest.xml) 查看。`target/` 内的报告由 Maven 重新生成。

## A 的独立验收

| 验收编号 | 核对的实际断言 | 结果 |
| --- | --- | --- |
| T01、T12 | 按名及按业务接口委托成功，参数和返回引用正确。缺失请求抛出同一个异常对象，旧快照 `(2,2,0)` 不变，新快照为 `(3,2,1)`。 | 通过 |
| T13 | 替身在一次外部请求内继续获取依赖，实际工厂有两次调用，外部快照为 `(1,1,0)`。 | 通过 |
| X01、X02 | 同名注册拒绝且保留原定义。关闭后拒绝获取，失败计数加一且快照可读。 | 通过 |
| X07、X16 | NEW 状态的两种获取均拒绝且计数。启动后拒绝再次注册、扫描和启动。首次获取才触发替身构造。RUNNING 下非法获取各计一次失败，非法包名拒绝，合法空包不改变注册表或统计。 | 通过 |
| S01 | 从父包递归发现子包组件，验证确定性顺序、`URLService` 命名为 `uRLService`、默认单例。排除未标注与抽象类。扫描后静态初始化和构造计数均为零。 | 通过，A 的发现部分 |
| S03 | 与已有注册冲突、批内不同包同名两种情况均拒绝整批。无冲突定义先于冲突定义被枚举，仍未写入注册表。 | 通过，A 的注册表部分 |
| X11 | 五个注解的保留策略、目标及属性符合契约。 | 通过 |
| 注册表与异常关闭补充断言 | 精确查名、候选顺序、旧快照与只读性均符合约定。底层关闭回调内已禁止获取，关闭异常原样传播，注册表清空且再次关闭不重复调用工厂。 | 通过 |

测试实现见 [MiniApplicationContextTest.java](../minispring-core/src/test/java/edu/minispring/core/MiniApplicationContextTest.java) 和 [ComponentScannerTest.java](../minispring-core/src/test/java/edu/minispring/core/ComponentScannerTest.java)。源码检查还确认 A 的生产实现和共享接口签名符合分工，POM 及 B、C、D、E 的实现文件无改动。P03 的入口和 P06 的获取统计在实现说明中对应到类、方法及现有断言。

## 场地装配核查

主 agent 用本次编译的类运行临时反射探针，退出码为 `0`。两个 `createContext` 重载都返回 RUNNING 的 Context，四个定义按 `venueStore`、`campusNotice`、`emailNotice`、`venueService` 顺序登记为单例，初始统计为 `(0,0,0)`。自定义 `TraceSink` 按原引用传入代理工厂。默认 sink 的测试记录包含事件 `probe-event` 和纳秒值 `elapsedNanos=17`。底层关闭骨架抛异常后，A 的注册表仍清空，第二次关闭正常返回。

从项目根目录另行执行真实演示入口。

```powershell
java -cp 'demo-venue/target/classes;minispring-core/target/classes' edu.minispring.venue.VenueDemo
```

真实演示退出码为 `1`。主异常来自 `DefaultBeanFactory.getBean(Class)` 的 `UnsupportedOperationException`，关闭时该工厂的 `close()` 占位异常被记为 suppressed。调用在获取 `VenueOperations` 时停止，未执行 `reserve`。因此本次仅验收 A 的装配定义、启动和调用路径。运行入口与注册代码见 [VenueDemo.java](../demo-venue/src/main/java/edu/minispring/venue/VenueDemo.java) 和 [VenueAssembly.java](../demo-venue/src/main/java/edu/minispring/venue/VenueAssembly.java)。

## 待合入复验

| 验收项 | 缺少的可执行证据 |
| --- | --- |
| T01、T12–T13 | 用真实工厂完成按名与接口查找，以及递归注入、作用域、代理和访问统计的联动验证。 |
| S01–S03 | 用真实工厂验证发现后的注入、显式注册与扫描的初始化及代理等价、冲突后的真实查找。 |
| T14、V01–V02 | 用真实场地服务验证存储 `A-801:教学楼 201`，返回 `场地已登记:A-801:教学楼 201`，向小林发送一次邮件且登记计数为 `1`。验证两次接口查找返回同一代理，并检查拦截顺序。V01 的业务单测及 X14 由 B 负责。 |
| JDK 21 最终验收 | 在 JDK 21 运行时执行 `mvn clean verify`，并核对 E 的跨模块功能用例确已执行。 |

当前 `minispring-tests` 只执行了 `BaselineContractTest`。上述集成项保留为待验收。A 的实现与使用说明见 [task_A_implementation.md](task_A_implementation.md)。
