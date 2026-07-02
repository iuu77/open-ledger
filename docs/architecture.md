# LedgerAI 架构说明

## 分层

当前工程采用轻量 Android 官方推荐架构：

- UI 层：Compose 页面、可复用组件、ViewModel。
- 数据层：Repository、Room DAO、DataStore。
- 本地模型层：`core/model` 中定义账单、分类、预算、统计数据。
- 解析层：`core/parser` 中实现聊天式记账的本地规则解析。

## 主要目录

```text
app/src/main/java/com/ledgerai/
  MainActivity.kt
  LedgerAiApplication.kt
  core/
    data/
    database/
    designsystem/
    model/
    parser/
    ui/
  feature/
    home/
    chat/
    statistics/
    calendar/
    settings/
    transaction/
```

## 数据流

页面通过 `LedgerViewModel` 订阅 `StateFlow`：

```text
Compose Screen -> LedgerViewModel -> LedgerRepository -> Room DAO -> Room Database
```

预算数据流：

```text
SettingsScreen -> LedgerViewModel -> BudgetPreferences -> DataStore
```

聊天记账数据流：

```text
ChatScreen -> LedgerViewModel.sendChat -> LedgerTextParser -> LedgerRepository.addTransaction -> Room
```

## 数据库

Room 数据库名：

```text
ledgerai.db
```

表：

- `categories`：默认分类。
- `transactions`：账单记录。

金额以“分”为单位保存，避免浮点误差。

## 默认分类初始化

App 启动后，`LedgerViewModel` 调用 `repository.initializeDefaults()`。如果分类表为空，就写入 `DefaultCategories.all`。

## 离线策略

当前版本没有网络层。所有数据只来自本地数据库和本地偏好设置，因此天然离线可用。
