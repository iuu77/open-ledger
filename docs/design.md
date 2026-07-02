# LedgerAI 设计说明

## 视觉方向

设计参考 `refs/image` 下的手机截图，提炼为：

- 浅色背景。
- 柔和薄荷绿主色。
- 淡粉红用于支出强调。
- 暖杏色用于收入或辅助强调。
- 圆角卡片、轻阴影、低噪声布局。
- 首页强调“营业中”的人格化记账助手气质。
- 对话记账采用聊天气泡和输入框。
- 统计页采用月度摘要、趋势图、分类排行榜、圆环图。
- 日历页采用月历和日期账单摘要。

## 颜色

核心颜色定义在 `core/designsystem/Theme.kt`：

- `SoftBackground = #F5FAF7`
- `Mint = #8DCDBB`
- `MintLight = #DFF3EC`
- `Blush = #E78FA1`
- `Apricot = #D8A45F`
- `Ink = #263331`
- `Muted = #7C8A86`

## 组件

已抽取的通用组件：

- `TransactionRow`
- `BudgetProgress`
- `CategoryBadge`
- `SectionTitle`
- `EmptyState`

## 页面

- 首页：预算卡片、摘要卡片、最近动态、快速记账。
- 对话：消息气泡、解析结果卡片、底部输入框。
- 统计：月切换、汇总、Canvas 趋势图、排行榜、圆环图。
- 日历：月历网格、选中日期账单。
- 设置：预算设置、本地隐私、清空确认。

## 图标

当前版本使用 vector adaptive icon，元素包含账本、加号、叶子和柔和底色。后续发布版建议补充更完整的多尺寸品牌图标。
