# LedgerAI 数据层与云同步方案

## 目标

LedgerAI 的数据层要从演示原型升级为真实可用：账单不丢、分类全局一致、可备份、可恢复、可迁移到新手机，并能通过 WebDAV 做小范围自动备份。

## 唯一真实数据源

- App 当前运行时以 Room 数据库作为唯一真实数据源。
- DataStore 只保存轻量配置，例如月预算。
- JSON、CSV、Excel 都是导出文件，不是第二份长期数据。
- UI 不直接决定核心数据规则，写入和覆盖恢复都必须经过 Repository / Backup 层。

## 数据范围

第一阶段完整备份包含：

- 分类配置：名称、收支类型、emoji、颜色、排序、关键词、优先级、是否默认分类。
- 账单数据：类型、金额、分类快照、备注、商户、发生时间、创建/更新时间、置顶状态。
- 聊天记录：消息文本、用户/系统、时间、关联账单、消息类型。
- 预算配置：当前月预算金额。

后续可扩展：

- 多月预算。
- App 偏好设置。
- CSV / Excel 账单导出。
- 云端备份历史清理策略。

## 分类规则

- 默认分类只用于空库初始化。
- 用户修改后的分类属于用户配置，必须参与备份和恢复。
- 全局所有页面都必须读取同一份分类定义。
- “无分类”是系统兜底分类：
  - 用户不能手动新增为无分类。
  - 用户不能编辑无分类。
  - 用户不能删除无分类。
  - 只有匹配不到普通分类时，账单才进入无分类。
- 修改分类关键词、优先级或删除分类后，历史账单需要重新归类。
- 如果仍然匹配不到普通分类，则进入对应收支类型的无分类。

## 账单规则

- 金额必须大于 0。
- 支出和收入由 `type` 区分，金额本身不使用负数。
- 删除分类、导入配置、导入账单后，账单分类快照需要刷新。
- 导入账单时，非法金额、非法类型、缺失关键字段要拒绝或跳过，并在导入摘要中提示。

## 明文备份文件

备份文件使用明文 JSON，后缀建议：

```text
LedgerAI-backup-2026-06-18-2130.ledgerai.json
```

文件可被文本编辑器、浏览器、脚本直接解析。第一版 schema：

```json
{
  "schemaVersion": 1,
  "app": "LedgerAI",
  "exportedAtMillis": 1781790000000,
  "budget": {
    "monthlyBudgetCents": 500000
  },
  "categories": [],
  "transactions": [],
  "chatMessages": []
}
```

## 导入策略

第一版使用覆盖导入，不做复杂合并。

可选覆盖范围：

- 配置：分类 + 预算。
- 账单：真实记账数据。
- 聊天：聊天记录。
- 完整恢复：配置 + 账单 + 聊天。

导入流程：

1. 解析 JSON。
2. 校验 schemaVersion。
3. 显示摘要：分类数、账单数、聊天数、预算。
4. 二次确认覆盖。
5. 在数据库事务内清空并写入对应数据。
6. 确保无分类存在。
7. 刷新分类快照和统计。

## WebDAV 小范围自用方案

优先使用 WebDAV 作为云同步入口，适合坚果云、NAS、Alist、Nextcloud、ownCloud、群晖 WebDAV 等服务。

用户配置：

- WebDAV 地址。
- 用户名。
- 应用密码。
- 远程目录，默认 `/LedgerAI/`。

云端目录：

```text
/LedgerAI/
  ledgerai-current.ledgerai.json
```

第一阶段同步策略：

- 手动上传当前明文 JSON 到 WebDAV。
- 新手机配置同一个 WebDAV 后，下载 `ledgerai-current.ledgerai.json` 并覆盖恢复。
- 不做自动双向合并，避免重复账单和冲突分类。
- 密码第一版保存在本机 DataStore，后续可迁移到 Android Keystore。

## OneDrive 备选方案

使用 Microsoft Graph API。推荐权限：

```text
Files.ReadWrite.AppFolder
offline_access
User.Read
```

云端目录：

```text
OneDrive/Apps/LedgerAI/
  ledgerai-current.ledgerai.json
  backups/
    LedgerAI-backup-2026-06-18-2130.ledgerai.json
```

第一阶段同步策略：

- 本机数据变化后，生成最新明文 JSON。
- 手动或定时上传到 OneDrive App Folder。
- 新手机登录同一 OneDrive 后，下载 `ledgerai-current.ledgerai.json` 并覆盖恢复。
- 不做自动双向合并，避免重复账单和冲突分类。

需要配置：

- Microsoft Entra / Azure App Registration。
- Android redirect URI。
- `clientId` 写入本地配置，不提交真实密钥。

当前 Android 接入参数：

- 包名：`com.ledgerai`
- Debug redirect URI：`msauth://com.ledgerai/4UV27n3dmdg9p90T5hIsdNzfrd0%3D`
- 权限范围：`User.Read`、`Files.ReadWrite.AppFolder`、`offline_access`
- Graph 上传/下载路径：`/me/drive/special/approot:/ledgerai-current.ledgerai.json:/content`

配置位置：

- 推荐写入本机 `local.properties`：`ONEDRIVE_CLIENT_ID=你的 clientId`
- 或通过环境变量构建：`ONEDRIVE_CLIENT_ID=你的 clientId ./gradlew assembleDebug`
- Gradle 会自动生成 `BuildConfig.ONEDRIVE_CLIENT_ID` 和 `res/raw/msal_auth_config.json`，不要手动维护两份配置。

配置完成后，设置页会启用 OneDrive 登录、上传云端、云端恢复和退出登录。

## 验收标准

- 覆盖安装 APK 不丢数据。
- 导出 JSON 后能用文本工具直接查看。
- 从 JSON 完整恢复后，分类、账单、聊天、预算数量一致。
- 只导入配置时，不覆盖账单和聊天。
- 只导入账单时，不覆盖聊天。
- 无分类不可编辑、不可删除、不可手动选择。
- 修改分类后，全局显示的 emoji、颜色、名称同步。
- OneDrive 未配置时，UI 明确提示“需要配置 Microsoft clientId”，不假装同步成功。

## 数据库版本清单

Room 当前版本：`6`。

| 版本 | 变更 | 验证重点 |
|---|---|---|
| 1 | 初始分类与账单表 | 初始安装可创建分类和账单 |
| 2 | `categories` 增加 `keywords`、`priority` | 旧分类升级后关键词为空、优先级为 0 |
| 3 | `transactions` 增加 `isPinned` | 旧账单升级后默认不置顶 |
| 4 | 新增 `chat_messages` | 升级后聊天表存在，空聊天不崩溃 |
| 5 | `transactions` 增加 `categoryColor` 并从分类回填 | 旧账单升级后有分类颜色快照 |
| 6 | 给账单和聊天增加索引 | 大量账单查询时不全表无序扫描 |

每次新增字段或表时必须同步做三件事：

1. 增加 Room migration。
2. 更新这张版本清单。
3. 增加或更新迁移测试，至少验证旧库升级到当前版本后关键表、字段、索引存在。
