# LedgerAI

LedgerAI 是一个离线优先的 Android 个人记账 App。它面向日常高频记账场景，不需要登录、不需要服务器、不申请网络权限，账单数据只保存在本机 Room 数据库中。

## 已实现功能

真实 Emulator 运行截图：

![LedgerAI emulator run](docs/emulator/run_preview.png)

设计预览图：

![LedgerAI preview](docs/preview.png)

- 首页：本月预算、剩余额度、支出/收入摘要、最近动态、快速记账入口。
- 对话记账：支持输入 `午饭 22`、`昨天打车 31.5`、`工资 12000` 等自然语言，本地规则解析后直接保存。
- 统计页：月度切换、总支出、总收入、结余、每日趋势图、分类排行榜、分类圆环图。
- 日历页：月历视图、日期标记、选中日期账单列表。
- 设置页：月预算设置、本地隐私说明、清空账单二次确认。
- 本地数据：Room 保存账单和分类，DataStore 保存预算。
- 图标：已提供 adaptive launcher icon 和 round icon。

## 技术栈

- Kotlin
- Jetpack Compose
- Material 3
- Room
- DataStore
- ViewModel
- Coroutines / Flow
- Navigation Compose
- Gradle Kotlin DSL

## 运行方式

本机已生成 Gradle Wrapper，可直接运行：

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
```

Debug APK 输出路径：

```text
app/build/outputs/apk/debug/app-debug.apk
```

也可以用 Android Studio 打开当前目录，选择 `app` 配置运行。

## 测试结果

已执行：

```bash
./gradlew testDebugUnitTest assembleDebug
```

结果：`BUILD SUCCESSFUL`

当前单元测试覆盖自然语言解析器：

- `午饭 22` -> 支出、餐饮、22 元
- `昨天打车 31.5` -> 支出、交通、昨天、31.5 元
- `工资 12000` -> 收入、工资、12000 元
- `奶茶` -> 缺少金额，解析失败

## 隐私说明

当前版本没有在 `AndroidManifest.xml` 中申请 `INTERNET` 权限，不接入广告、统计、登录、云同步或服务端 API。

## 后续建议

- 增加编辑账单页面和分类管理页面。
- 增加 CSV / JSON 导入导出。
- 增加 Compose UI 自动化测试。
- 增加更多聊天解析规则，例如固定格式日期、周期账单、退款抵扣。
- 优化图标资产，补充多密度 PNG 或 Play Store 图标。
