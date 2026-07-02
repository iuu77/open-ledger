# LedgerAI Android 个人记账 App 完整开发提示词

## 1. todo.md 需求解析

我要开发一个 Android 个人日常记账 App，项目名暂定为 `LedgerAI`。用户最在意的不是“做一个能跑的极简 demo”，而是一个真正可用、离线、安全、界面细致、有完整体验的日常记账工具。

核心约束如下：

- 这是个人记账软件，不需要联网，不申请服务器，不做账号系统，不依赖云端。
- 不希望完全从 0 手搓架构，可以参考成熟 GitHub Android 项目的架构组织、模块拆分、UI 组织方式和工程实践。
- App 必须有真实用户价值，不能是只有几个页面、没有图标、没有细节、像玩具一样的几 KB 应用。
- UI 要细致、好看、有质感，必须针对移动端日常高频使用优化。
- 视觉风格参考 `refs/image` 下的 6 张截图。

参考图提炼出的产品方向：

- 整体气质：浅色、柔和、低噪声、卡片式、轻拟物但不厚重。
- 主色建议：薄荷绿、浅青绿、暖杏色、淡粉红，用于强调收支、预算、分类和状态。
- 首页应有品牌感，例如 `Nanami 营业中` 这类人格化标题、月预算/余额卡片、快捷记账入口、最近动态。
- 支持“聊天式记账”体验：用户像发消息一样输入“午饭 22”“超市 58.6”“昨天打车 31”，App 自动解析为记账记录，并生成可编辑的记账卡片。
- 统计页应包含月度切换、总支出/收入/结余、每日趋势折线图、分类排行榜、圆环图。
- 日历页应按日期展示每天的收支摘要，点击某日查看当天记录。
- 底部导航建议包含：首页、对话记账、统计/账本、设置。

## 2. 技术路线建议

优先使用现代原生 Android 技术栈：

- 语言：Kotlin
- UI：Jetpack Compose
- Design System：Material 3
- 本地数据库：Room
- 偏好设置：DataStore
- 架构：UI layer + optional domain layer + data layer
- 状态管理：ViewModel + StateFlow + lifecycle-aware collect
- 图表：优先选择成熟 Compose 图表库，或者实现轻量 Canvas 图表组件
- 依赖注入：Hilt 或 Koin，若项目规模保持轻量，可使用手写 AppContainer
- 构建：Gradle Kotlin DSL
- 最低系统版本：minSdk 23 或以上

可参考但不要盲目照搬：

- `android/nowinandroid`：参考其 Kotlin + Jetpack Compose + 多层架构 + 模块化组织方式。
- Android 官方架构建议：采用清晰的数据层、UI 层和可选领域层，不做过度复杂的企业级 Clean Architecture。

官方参考资料：

- Android architecture recommendations: https://developer.android.com/topic/architecture/recommendations
- Android guide to app architecture: https://developer.android.com/topic/architecture
- Android data layer: https://developer.android.com/topic/architecture/data-layer
- Offline-first app guidance: https://developer.android.com/topic/architecture/data-layer/offline-first
- Jetpack Compose quick start: https://developer.android.com/develop/ui/compose/setup
- Material 3 in Compose: https://developer.android.com/develop/ui/compose/designsystems/material3
- Now in Android: https://github.com/android/nowinandroid
- Now in Android architecture notes: https://github.com/android/nowinandroid/blob/main/docs/ArchitectureLearningJourney.md

## 3. 可直接复制使用的完整提示词

你是一名资深 Android 产品工程师、Kotlin 架构师和移动端 UI 设计师。请在当前目录中开发一个名为 `LedgerAI` 的原生 Android 个人记账 App。这个 App 面向个人日常记账，必须离线可用，不需要联网、不需要登录、不需要服务器、不需要云同步。请把它做成一个真实用户愿意安装、愿意每天打开使用的完整应用，而不是极简 demo。

### 项目目标

开发一个现代、精致、离线优先的 Android 记账 App，帮助用户快速记录日常收支、查看月度预算、理解消费结构、回顾每天的账单，并支持一种轻量的“聊天式记账”体验。

App 的核心体验应该像一个温柔、聪明、细致的个人账本助手：用户可以点按钮手动记账，也可以像聊天一样输入自然语言，例如“午饭 22”“昨天打车 31”“星巴克 36”“工资 12000”，App 自动解析金额、分类、日期、类型，并生成可编辑的记录卡片。

### 绝对约束

- 不要实现任何联网功能。
- 不要实现登录、注册、短信验证码、服务端 API、云同步或第三方账号。
- 不要把核心数据存到远端，只能存储在本地。
- 不要做成只有几个空页面的玩具 App。
- 不要使用没有图标、没有状态、没有空态、没有细节的粗糙 UI。
- 不要使用 WebView 套壳。
- 不要默认做英文界面，App 主界面使用中文。
- 不要复制商业 App 的受版权保护素材；可以参考视觉方向，但需要重新设计。

### 推荐技术栈

请使用：

- Kotlin
- Jetpack Compose
- Material 3
- Room
- DataStore
- ViewModel
- Kotlin Coroutines
- Flow / StateFlow
- Navigation Compose
- Gradle Kotlin DSL

架构参考 Android 官方架构建议和 `android/nowinandroid` 的工程组织方式，但要控制复杂度。项目可以采用单 app module + 清晰 package 分层，也可以采用轻量多模块。如果从空目录创建项目，请确保 Android Studio 可直接打开、Gradle 可构建、代码结构清晰。

建议 package 结构：

```text
app/src/main/java/.../ledgerai/
  MainActivity.kt
  LedgerAiApp.kt
  core/
    data/
    database/
    datastore/
    model/
    designsystem/
    ui/
  feature/
    home/
    chat/
    statistics/
    calendar/
    settings/
    transaction/
```

### 数据模型

至少实现以下核心实体：

```kotlin
Transaction(
    id: Long,
    type: TransactionType, // EXPENSE or INCOME
    amount: BigDecimal or Long cents,
    categoryId: Long,
    accountId: Long?,
    note: String,
    merchant: String?,
    occurredAt: LocalDateTime,
    createdAt: LocalDateTime,
    updatedAt: LocalDateTime
)

Category(
    id: Long,
    name: String,
    type: TransactionType,
    icon: String,
    color: Long,
    sortOrder: Int,
    isDefault: Boolean
)

Budget(
    id: Long,
    month: YearMonth,
    amount: Long,
    categoryId: Long?,
    warningRatio: Float
)

Account(
    id: Long,
    name: String,
    icon: String,
    color: Long,
    balance: Long
)
```

金额建议用“分”为单位存储，避免浮点误差。UI 层负责格式化为人民币金额，例如 `¥22.00`。

默认分类至少包含：

- 餐饮
- 购物
- 交通
- 医疗
- 娱乐
- 生活服务
- 居住
- 学习
- 旅行
- 红包
- 工资
- 副业
- 理财收入
- 其他

### 必须实现的页面

#### 1. 首页

首页是用户每天最常打开的页面，必须好看且信息密度合理。

首页包含：

- 顶部品牌标题，例如 `LedgerAI 营业中` 或 `Nanami 营业中`
- 搜索或快捷入口图标
- 本月预算卡片
- 已用金额、剩余额度、预算进度条
- 今日支出、今日收入、本月支出、本月收入摘要
- 快捷记账按钮
- 最近动态列表
- 每条记录包含分类图标、分类名、备注、时间、金额
- 空状态：没有记录时显示友好的插画或图标、简短文案和“记一笔”按钮

首页视觉参考 `refs/image/20260610-203227.jpeg`：浅色背景、圆角预算卡片、近期动态卡片、柔和但清晰的金额强调。

#### 2. 聊天式记账页

这是 App 的特色功能。

页面风格参考 `refs/image/20260610-203148.jpeg` 和 `refs/image/20260610-203208.jpeg`。

要求：

- 背景可以使用柔和渐变或浅色插画感背景，但不要影响文字可读性。
- 消息气泡采用聊天界面风格。
- 底部输入框提示语类似：`发送消息给 LedgerAI...`
- 支持用户输入自然语言记账。
- 输入后立刻生成一条解析结果卡片。
- 解析结果卡片包含：类型、分类、金额、日期、时间、备注。
- 卡片上提供“修改”“删除”“确认”操作。
- 已确认的记录写入 Room 数据库。
- 解析失败时给出温和提示，并引导用户补充金额或分类。

自然语言解析可以先使用本地规则，不要联网调用 AI：

- 提取金额：识别 `22`、`22.5`、`¥22`、`花了22`、`收入12000`
- 判断类型：出现“工资、收入、报销、奖金、退款”倾向收入；其他默认支出
- 判断日期：识别“今天、昨天、前天、3月25日、2026-03-25”
- 判断分类：根据关键词映射分类，例如“午饭、奶茶、咖啡、外卖”归餐饮，“地铁、打车、公交”归交通
- 备注：保留原始输入或去掉金额后的主体描述

#### 3. 统计页

页面风格参考 `refs/image/20260610-203212.jpeg` 和 `refs/image/20260610-203219.jpeg`。

要求：

- 顶部有分段控制：日历记账 / 统计图表，或 月度 / 年度。
- 月份切换：上一月、下一月、当前月份，例如 `2026 年 3 月`。
- 汇总卡片：总支出、总收入、结余。
- 每日趋势折线图：显示当月每日支出走势。
- 分类圆环图：按分类统计支出占比。
- 分类排行榜：每项包含图标、分类名、百分比、金额、进度条。
- 支持支出/收入切换。
- 没有数据时显示空状态，不要崩溃或空白。

#### 4. 日历账本页

页面风格参考 `refs/image/20260610-203223.jpeg`。

要求：

- 月历视图显示当月日期。
- 有记录的日期显示小金额摘要或彩色标记。
- 点击某日后，下方显示当天记录列表。
- 支持新增、编辑、删除当天记录。
- 月份可以左右切换。
- 当前日期有清晰高亮。

#### 5. 记一笔页面 / 弹窗

提供快速手动记账能力。

要求：

- 支出/收入切换。
- 金额输入大而清晰。
- 分类选择使用图标网格。
- 日期时间选择。
- 备注输入。
- 保存按钮状态明确。
- 保存成功后回到来源页并刷新数据。
- 支持编辑已有记录。

可以使用底部弹窗 `ModalBottomSheet`，也可以使用独立页面。

#### 6. 设置页

设置页至少包含：

- 月预算设置
- 默认账本/账户设置
- 分类管理
- 数据导出
- 数据导入
- 清空数据
- 关于 App

数据导出建议支持 CSV 或 JSON，保存到系统文件选择器。数据导入必须有确认提示，避免误覆盖。

### 视觉设计要求

整体 UI 必须细致好看，并与参考图气质一致：

- 背景使用非常浅的青绿色或近白色，例如 `#F5FAF7`。
- 主强调色使用柔和薄荷绿，例如 `#8DCDBB` 或 `#A8DCCF`。
- 支出强调可以使用柔和粉红，例如 `#E78FA1`。
- 收入强调可以使用暖杏色或浅金色，例如 `#D8A45F`。
- 卡片使用白色或半透明浅色，圆角建议 20dp 到 28dp。
- 阴影非常轻，不要厚重。
- 图标统一风格，不能混用粗糙素材。
- 金额数字要清晰，使用稳定字宽或合适的数字排版。
- 底部导航要有图标和文字，当前项清晰高亮。
- 所有点击区域满足移动端可触达尺寸。
- 页面要适配常见 Android 手机尺寸。
- 支持深色模式可以作为加分项，但浅色模式必须优先完成且精致。

必须提供完整 App 图标：

- launcher icon
- adaptive icon
- round icon
- notification/icon-like small mark 如果有需要

图标方向：可以用账本、叶子、圆形硬币、聊天气泡等元素组合，风格简洁、圆润、现代。

### 交互细节

必须处理：

- 加载状态
- 空状态
- 错误状态
- 保存成功反馈
- 删除二次确认
- 输入校验
- 金额非法输入
- 日期为空
- 分类为空
- 数据库为空
- 首次启动默认分类初始化

动效建议：

- 页面切换轻微淡入或滑动
- 卡片进入列表时有轻微动画
- 预算进度条有平滑过渡
- 统计图绘制可以有轻微动画
- 不要过度炫技影响性能

### 本地数据与隐私

因为这是个人账本，隐私非常重要：

- 所有账单数据只存储在本机。
- 不使用网络权限，除非有极充分理由；默认 AndroidManifest 不申请 INTERNET。
- 不接入广告 SDK、统计 SDK、崩溃上报 SDK。
- 导出数据需要用户主动触发。
- 清空数据必须二次确认。

### 工程质量要求

请交付一个可维护的 Android 工程，而不是一坨代码。

要求：

- 使用清晰的 package 分层。
- UI 组件可复用，例如 AmountText、CategoryIcon、TransactionRow、BudgetCard、MonthSwitcher。
- ViewModel 不直接操作 UI 控件。
- Repository 负责数据读写。
- Room DAO 使用 Flow 返回可观察数据。
- 业务逻辑可测试，尤其是自然语言记账解析器。
- 关键字符串放入资源文件，至少主界面中文字符串统一管理。
- 颜色、字体、间距、形状进入 design system。
- 不要把大量硬编码散落在页面里。

### 测试要求

至少提供：

- 自然语言解析器单元测试：
  - `午饭 22` -> 支出、餐饮、22 元
  - `昨天打车 31.5` -> 支出、交通、昨天、31.5 元
  - `工资 12000` -> 收入、工资、12000 元
  - `奶茶` -> 解析失败或要求补充金额
- Repository 或 DAO 基础测试。
- 至少一个 Compose UI Preview 覆盖首页核心卡片。

### 验收标准

完成后必须满足：

- Android Studio 可以打开项目。
- Gradle build 成功。
- App 可以在模拟器或真机启动。
- 首页、聊天记账、统计、日历、设置至少 5 个主页面可访问。
- 可以新增一笔支出。
- 可以通过聊天输入新增一笔支出。
- 可以编辑和删除记录。
- 首页和统计页能反映真实数据库数据。
- 关闭 App 后重新打开，数据仍然存在。
- 没有网络依赖。
- UI 有完整图标、卡片、状态、导航和视觉细节。
- 参考图中的视觉方向被吸收：柔和色彩、细致卡片、聊天式记账、月度统计、日历账本、近期动态。

### 最终交付内容

请输出并实现：

- 完整 Android 项目源码。
- `README.md`：说明项目目标、技术栈、运行方式、主要功能。
- `docs/design.md`：说明视觉设计、颜色、组件、参考图吸收方式。
- `docs/architecture.md`：说明架构分层、数据流、数据库设计。
- 可运行的 debug build。
- 如果无法在当前环境构建，请说明原因，并给出本地 Android Studio 构建步骤。

请先检查当前目录。如果目录为空或没有 Android 项目，请初始化一个新的 Android 工程。如果已有项目，请在现有结构上迭代，不要破坏用户已有文件。实现时优先保证真实可用的 MVP，再逐步补齐 UI 细节和测试。不要停留在说明层面，请直接落地代码。

## 4. 面向执行 Agent 的补充指令

如果把上面的提示词交给另一个编码 Agent，可以再附加这一段：

```text
工作方式要求：
1. 先读取 todo.md 和 refs/image 下的参考图，提炼需求和视觉方向。
2. 再检查当前目录是否已有 Android 工程。
3. 如果没有工程，创建可由 Android Studio 打开的 Kotlin + Compose 工程。
4. 不要申请网络权限，不要接入服务端。
5. 优先完成可运行闭环：新增记录 -> 本地保存 -> 首页展示 -> 统计汇总 -> 日历查看。
6. 然后补充聊天式记账、分类、预算、导入导出、图标和细节 UI。
7. 每完成一个阶段运行构建或测试。
8. 最终总结已实现功能、运行方式、测试结果和未完成风险。
```

## 5. 建议的第一阶段 MVP 范围

为了避免项目一开始失控，第一阶段建议锁定以下闭环：

- 创建 Android Compose 项目。
- 完成本地 Room 数据库。
- 初始化默认分类。
- 完成首页。
- 完成手动记一笔。
- 完成聊天式规则解析并保存。
- 完成统计页基础汇总。
- 完成日历页基础展示。
- 完成设置页预算设置。
- 完成基础图标和主题。
- 完成解析器单元测试。

第一阶段不做：

- 云同步
- 账号系统
- OCR 发票识别
- 银行账单自动导入
- 多设备同步
- 复杂 AI 模型
- 广告和埋点

这些能力可以作为后续版本规划，但不能影响“离线个人记账”的核心体验。
