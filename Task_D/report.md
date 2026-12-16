# MiniSpring 图书借阅与归还

## 图书借阅计算模型

学生 `reader-01` 借走 `BK-001` 后，教师 `teacher-01` 也来借这本书。教师的借期是 30 天，可这次请求在检查图书状态时就被拒绝了。等书归还后，教师再借才会产生一条 30 天的记录。再查同一个书号，学生那条 14 天的借阅记录也还在。

[LibraryOperations](../demo-library/src/main/java/edu/minispring/library/LibraryOperations.java) 提供借阅和归还两个入口。`borrow` 接收 `BorrowRequest(readerId, readerType, bookId)`，先依据图书状态判断能否借出，再按本次请求中的读者身份确定借期。正常返回的 `BorrowRecord` 包含读者标识、图书编号和借期。`returnBook` 只需传入图书编号，成功时无返回值。

整理报告时，我把这几步连起来做了一次补充核对。邮件和短信各用一个独立容器，起初都只放入一本可借的 `BK-001`。每办理一次借还，我就查一次书，核对借阅记录、审计事件和通知的累计数量。

| 操作 | 操作结果 | 图书状态 | 借阅记录 | 审计 | 通知 |
| --- | --- | --- | ---: | ---: | ---: |
| 学生借书 | 借期 14 天 | `BORROWED` | 1 | 1 | 1 |
| 教师借同一本书 | 抛出 `BookStateException` | `BORROWED` | 1 | 1 | 1 |
| 归还这本书 | 恢复可借 | `AVAILABLE` | 1 | 1 | 1 |
| 教师再次借书 | 借期 30 天 | `BORROWED` | 2 | 2 | 2 |

两种配置下，模拟发送组件都留下了两条通知记录，收件人依次为 `reader-01` 和 `teacher-01`。小组的[图书集成测试](../minispring-tests/src/test/java/edu/minispring/tests/LibraryIntegrationTest.java)分别验证了重复借阅被拒后保留原记录（L03），以及归还后可以再借（L05）。

只有处于 `AVAILABLE` 状态的图书可以借出，也只有 `BORROWED` 状态的图书可以归还。对维修中的图书（`MAINTENANCE`）办理借阅或归还，都会抛出 `BookStateException`。操作被拒绝后，图书状态保持原样，系统不追加记录，也不发布借阅成功事件（B04、B05、L04）。

借阅请求和读者身份都不能为 `null`，读者标识和图书编号也不能为 `null` 或全空白。参数不合要求时，服务在查书前抛出 `IllegalArgumentException`。借书和归还共用同一处书号校验。若编号有效，仓储中却找不到这本书，服务会抛出 `BookNotFoundException`。这两种情况均由 X15 验证。

## 借阅与归还的执行过程

[LibraryAssembly.createContext](../demo-library/src/main/java/edu/minispring/library/LibraryAssembly.java) 将仓储、借期策略及路由、事件发布器、监听器、通知组件和借阅服务显式注册为单例。装配完成后，图书仓储为空，由演示入口或测试用例放入图书。调用方按 `LibraryOperations` 获取服务。由于 [LibraryService.borrow](../demo-library/src/main/java/edu/minispring/library/LibraryService.java) 标有 `@Monitored`，通过接口借书时，JDK 代理先后调用日志和计时拦截器，再进入借阅服务。

学生借书时，`LibraryService.borrow` 把请求交给 `AbstractBorrowWorkflow.executeBorrow`。查到图书后，`Book.requireBorrowable()` 先检查当前状态。检查通过后，`router.route(ReaderType.STUDENT)` 选中学生策略，`loanDays()` 返回 14。接着，`Book.borrow()` 将图书转为已借出，`records.save` 追加一条借阅记录。保存完成后，`LibraryService.afterBorrow` 同步发布一次成功事件。监听器处理完毕，服务才返回刚保存的记录（L01、B03、B06）。

计时拦截器包在借阅服务外层，所以这次调用的耗时也包括审计和通知。即使业务抛出异常，计时和日志拦截器仍会在 `finally` 中依次完成耗时上报、计时结束和日志退出。L06、B07 核对通过代理借书的过程，T10 单独验证拦截器的异常退出路径。

归还时，`LibraryService.returnBook` 按编号查书，调用 `Book.giveBack()`。已借出的图书恢复为可借状态。归还只改变这本书的当前状态，先前的借阅记录仍可查询。

### 图书仓储与借阅记录

[InMemoryBookRepository](../demo-library/src/main/java/edu/minispring/library/InMemoryBookRepository.java) 按图书编号保存 `Book`，`findById` 返回仓储持有的对象。`borrow()` 和 `giveBack()` 直接改变这个对象的状态。下次按编号查询时就能看到变化，无需再次调用 `BookRepository.save()`。

[InMemoryBorrowRecordStore](../demo-library/src/main/java/edu/minispring/library/InMemoryBorrowRecordStore.java) 按保存顺序追加记录，`findAll()` 用 `List.copyOf` 返回只读快照。[LibraryServiceTest](../demo-library/src/test/java/edu/minispring/library/LibraryServiceTest.java#L35) 在学生借完第一本书时取一次快照，等教师借完另一本书再查。第二次查询得到两条记录，第一次取到的快照仍只有学生那一条，向其中追加记录会抛出 `UnsupportedOperationException`（T15）。

## 借阅成功事件与通知渠道

`BorrowSucceededEvent` 携带原请求和刚保存的记录。[AuditListener](../demo-library/src/main/java/edu/minispring/library/AuditListener.java) 保存收到的事件，[NoticeListener](../demo-library/src/main/java/edu/minispring/library/NoticeListener.java) 从请求中取出收件人，再用记录中的图书编号和借期拼出正文。例如，学生借到 `BK-001` 后，模拟发送组件记下的收件人为 `reader-01`，消息为 `借阅成功:BK-001:14`。

[LibraryDemo](../demo-library/src/main/java/edu/minispring/library/LibraryDemo.java) 无参启动时默认使用邮件。指定 `SMS` 后，装配入口为同一个 Bean 名称 `noticeSender` 选择短信适配器。两种配置都由容器通过构造器向通知监听器注入一个 `NoticeSender`。

| 启动参数 | 注入的实现 | 核对发送结果的位置 |
| --- | --- | --- |
| `EMAIL` | `EmailNoticeSender` | 模拟邮件组件的 `getDeliveries()` |
| `SMS` | `SmsNoticeAdapter`，另注册 `LegacySmsClient` | 模拟短信客户端的 `getDeliveries()` |

T18 在两个独立容器中提交相同的学生借阅请求。邮件和短信各发送一次，收件人和正文一致，两次借阅也都只上报了一次耗时。L07 直接检查短信客户端记录的参数。

切换现有渠道只需改启动参数。要接入第三种渠道，还需提供 `NoticeSender` 的实现，扩展 `NoticeChannel`，在 `LibraryAssembly.configure` 中注册相应的组件，并在 `LibraryDemo` 中补上读取发送结果的分支。借阅模板、通知监听器和容器核心可以继续复用。

### 业务层设计决策（审计与通知的顺序）

如果先发通知，短信客户端一旦返回 `false`，适配器就会抛出异常，发布器随即停止调用后面的监听器。这样，仓储里能查到借阅记录，审计里却找不到对应的事件。为此，`LibraryAssembly` 在容器启动后先登记审计监听器，再登记通知监听器。

[X12](../demo-library/src/test/java/edu/minispring/library/LibraryServiceTest.java#L109) 用 Mockito 模拟短信发送失败。在 `pushText` 返回 `false` 之前，测试就在回调里检查了图书状态、借阅记录和审计。此时图书已转为 `BORROWED`，记录和审计各有一条。等调用方收到 `NoticeSendException` 后再查，三项结果都没有变化。此时原样重试借阅，只会因为这本书已经借出而被拒绝。

## 设计模式

### P09 模板方法模式

检查图书状态要早于计算借期，保存记录要早于发布成功事件。[AbstractBorrowWorkflow](../demo-library/src/main/java/edu/minispring/library/AbstractBorrowWorkflow.java) 将 `executeBorrow` 声明为 `final`，固定借阅步骤，把保存后的处理留给 `afterBorrow`。`LibraryService` 覆写这个方法，调用 `publisher.publish`。B04 检查拒借时路由的调用次数为零。B03、B06 在监听器收到事件时检查图书是否已借出，并用 `assertSame` 核对事件携带的记录与刚保存的记录是否为同一个对象。

把这些步骤写在 `LibraryService.borrow` 里，顺着一个方法就能读完整个过程。使用模板后，子类可以复用检查和保存的顺序，但要沿着父类和子类才能看清事件在哪里发布。以后若要调整借出和保存的先后关系，仍需改动模板本身。

### P10 观察者模式

如果由借阅服务直接调用审计和通知，再增加一项借阅后的处理，就要修改服务。[SynchronousBorrowEventPublisher.publish](../demo-library/src/main/java/edu/minispring/library/SynchronousBorrowEventPublisher.java) 按登记顺序逐个调用 `BorrowListener.onBorrowSucceeded`。T16 验证成功借书时审计和通知各执行一次，拒借时两者都没有新增记录。测试还通过 `addListener` 登记了一个检查仓储的监听器，借阅服务沿用原来的实现。

同步发布让调用方在借阅返回时就能查到审计和通知结果，代价是两项处理都会占用借阅的时间。前一个监听器抛出异常还会阻止后面的监听器运行。X12 把一个测试监听器排在通知之后，验证了短信失败时它一次也没有被调用。

### P11 适配器模式

`NoticeSender.send(recipient, message)` 没有返回值，第三方模拟组件 [LegacySmsClient](../demo-library/src/main/java/edu/minispring/library/LegacySmsClient.java) 的 `pushText(phone, text)` 用布尔值报告发送结果。[SmsNoticeAdapter](../demo-library/src/main/java/edu/minispring/library/SmsNoticeAdapter.java) 通过构造器接收客户端，在 `send` 中把收件人和正文原样传给 `pushText`。返回 `true` 时，`send` 正常结束。返回 `false` 时，适配器抛出 `NoticeSendException`。

若在通知监听器里直接调用 `pushText`，监听器还得识别短信渠道并解释返回值。适配器把两种接口的差异留在一处，装配时则多了一个需要创建和注入的对象。项目里的模拟客户端记录发送参数后总是返回 `true`。[SmsNoticeAdapterTest](../demo-library/src/test/java/edu/minispring/library/SmsNoticeAdapterTest.java) 用它核对成功时的发送内容，再用 Mockito 指定返回 `false`，验证调用只有一次且异常类型正确（T17、L08）。

## 个人总结

### 实现与体会

我负责完善图书借还流程、两类内存仓储、成功事件和监听器、模拟邮件、短信适配及图书应用装配，编写了 `LibraryServiceTest` 和 `SmsNoticeAdapterTest`。并行开发时，我用 Mockito 模拟图书的状态行为和借期路由，先检查服务在什么条件下调用它们。合并后，我再对照成员 C 实现的图书状态和借期策略，核对成员 E 用真实容器执行的借还场景。

在重复借阅的单测里，我直接放入一本状态为 `BORROWED` 的书，检查拒借后记录、审计和通知三个列表是否都为空。读到集成测试 L03 时，我注意到它多做了一步，先让学生成功借一次。这样一来，教师借书被拒绝后，三个列表里都应该还留着学生的那一项。假如服务在拒绝时误把旧记录清空，我原来的检查照样能通过。复核时，我又接着做了归还和教师再次借书两步，检查第二次借出后第一笔记录里的读者和借期有没有被覆盖。

### AI 使用与核对

我使用 AI 辅助梳理接口约定、编写借阅流程和单元测试，并整理报告。第一版参数检查照着 X15 列出的几种输入写，漏掉了空白读者标识和归还时的空白书号。复查[接口与规范](../分工和接口文档/接口与规范.md#L90)时，我发现通用参数约定还要求所有必需的业务标识都不能为 `null` 或全空白。于是把书号校验放进借还共用的 `findBook`，在借阅入口补上读者标识校验，并用 `verifyNoInteractions` 检查非法请求在访问仓储前就已退出。

我对照[设计模式核查记录](../Task_E/design-acceptance.md)核对了 P09、P10、P11 的源码，再按测试方法查阅了小组 12 月 11 日的[验收记录](../Task_E/acceptance.md)和[测试执行清单](../Task_E/evidence/test-results.csv)。其中 `LibraryServiceTest` 执行 7 次，`SmsNoticeAdapterTest` 执行 2 次，`LibraryIntegrationTest` 执行 8 次。整理报告时，我在 JDK 21 下复跑了这三个测试类，17 次执行全部通过。

