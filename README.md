# MiniSpring

项目使用 JDK 21 和 Maven 3.9。从本目录运行。

```powershell
mvn -version
mvn -DskipTests test-compile
mvn clean verify
```

当前交付是开发骨架。基线测试核对模块、类型、方法签名和注解约定。尚未实现的业务与容器操作会直接抛出 `UnsupportedOperationException`。功能完成后，场地和图书分别通过 `VenueIntegrationTest` 与 `LibraryIntegrationTest` 验证。

## 开工入口

- [task.md](task.md) 规定课程交付范围。
- [接口与规范.md](接口与规范.md) 规定接口签名、异常行为和功能验收用例。
- [分工.md](分工.md) 列出 A–E 的文件归属与交接方式。
- [基线验收.md](基线验收.md) 规定初始骨架的通过条件。
