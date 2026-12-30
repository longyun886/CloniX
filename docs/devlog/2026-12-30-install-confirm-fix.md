# Devlog — 2026-12-30 · 「选好 APK 后没有确认」修复（v1.2.1）+ 远端并行进展对账

> 实时归档：执行步骤、思考、bug、计划、待办随进展增量更新；每个里程碑「提交 + 推送」快照。
> 本日志同时完成 v1.1.3 / v1.2.0 两次远端发布的**补录归档**（此前缺失）。

## 1. 任务背景

用户报告（小米 14 / HyperOS）：**CloniX 选好 APK 后没有确认**。

## 2. 根因分析（两条安装确认链缺陷）

### 根因 A：自动安装确认链（克隆完成 → 自动装包）
- `PackageInstaller` 会话提交后系统回传 `STATUS_PENDING_USER_ACTION`，`InstallStatusReceiver` 在**后台上下文** `startActivity(confirm)` 拉起确认弹窗。
- Android 10+ 尤其 MIUI/HyperOS **拦截后台 Activity 启动**（「后台弹出界面」权限）→ 确认框永不出现，安装静默挂起。
- 雪上加霜：「Confirmation needed」通知文案承诺 "Tap to approve"，但**未挂载任何 contentIntent/按钮**，点击无响应。
- 排除项：广播 action（`dev.cloneforge.ACTION_INSTALL_COMMIT`）与 manifest 过滤器一致、`FLAG_MUTABLE` 正确（ClonePackageInstaller.kt:72）——问题锁定在后台启动拦截与通知缺意图。

### 根因 B：克隆列表手动安装
- `MainActivity.installCloneApk`（Clones 标签 Install 按钮）未检查「安装未知应用」授权即发 `ACTION_VIEW` → 未授权时 HyperOS 静默吞掉，无任何反馈。与克隆发起流程（有完整权限门）不对称。

## 3. 修复方案（PATCH v1.2.1，versionCode 5）

1. **通知承载确认意图**（普适解）：confirm intent 封装为 `PendingIntent`（`FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`），挂通知 `setContentIntent` + 「Install now / 立即安装」action——后台拉起被拦时，用户在通知栏前台语境一键打开确认框。
2. **手动安装权限门**：`installCloneApk` 非静默分支先查 `canRequestPackageInstalls()`；未授权 → Snackbar 引导 + `pendingInstallEntry`，授权返回后 `onResume` 自动续装。
3. 收敛：`openUnknownSourcesSettings()` helper 统一两处设置页跳转。
4. 新增字符串 `action_install_now`（EN + zh-rCN，对齐校验 151:151）；About 版本标签 → 1.2.1 Pro。

## 4. 远端并行进展对账（重要）

执行期间发现远端已并行推进（另一会话/用户操作），本会话首个提交（327dffa，内容与下述 v1.2.1 相同）推送被拒后**已丢弃、重放于 v1.2.0 基线之上**：

| 远端发布 | 内容 | 归档状态 |
|---|---|---|
| `v1.1.3`（release「密钥 上游签名文件」，无 APK） | 提交 `047bf74`（Zip2Git）把官方 keystore 存入仓库（文件名「签名文件 txorav-Clonix….keystore」，SHA-256 `0d4999ef…5b4c470`，与官方 v1.1.0 release 下载件**字节一致**） | 本日志补录 |
| `v1.2.0`（release 含 APK 25.6MB，CI ✅） | `ba59855`：APK/XAPK/APKS 摄入 + 可选已验证插件载荷（PluginCatalog、ModClip 套件等，+2891 行）及两个签名解析修复（`d29cf32`/`b3538e1`） | 本日志补录 |
| `v1.2.1`（本次） | 安装确认修复 | 本日志 |

⚠️ **keystore 口令仍未知**：官方 keystore 文件虽已入库/release，但 PKCS12 口令未随附，签名链路暂维持 fork 密钥；口令到手后替换 4 个 secrets 重打 tag 即官方同签名。
⚠️ **安全提示**：私有 keystore 已随公开仓库分发（此前亦已挂在 release 附件）——对签发方而言该密钥应视为公开物料，建议上游在口令可控前提下知悉此暴露面。

## 5. 执行计划

1. [x] 根因分析（§2）
2. [x] 远端对账：本地重复提交丢弃、本地 v1.1.3 tag 删除（其遮蔽了远端同名 tag 导致的一次误判，教训：打 tag 前先 `ls-remote`）
3. [x] 修复重放于 v1.2.0 基线 + bump 1.2.1 (5)（快照 #1）
4. [x] 推送 main → CI 验证 → tag `v1.2.1` → release（快照 #2 触发）
5. [x] 产物验证 + release notes 模板（快照 #3 回填）
6. [ ] PR #3 同步增强（随分支自动携带）

## 6. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 安装确认修复 + bump 1.2.1 (5) + 本日志 | `d82cb12` |
| #2 | tag v1.2.1 触发 CI（run 52672870617 ✅） | tag→`d82cb12` |
| #3 | 验证结论回填 | 本提交 |

## 7. 验证结论（最终回填）

- CI run [52672870617](https://github.com/longyun886/CloniX/actions/runs/52672870617) ✅ success。
- 产物 [app-release.apk](https://github.com/longyun886/CloniX/releases/download/v1.2.1/app-release.apk)：SHA-256 `c1177bfb8c7b278e74a63a113f02638e0f7bc578bac2a937b0934530f5c07291`，25,623,279 bytes，v2 签名块在位。
- 修复实证：`resources.arsc` 检出「立即安装」（action_install_now 仅新增确认路径使用）；字符串对齐 EN/ZH 151:151。
- release notes 双语模板已发布：https://github.com/longyun886/CloniX/releases/tag/v1.2.1

## 8. 待办事项（滚动）

- [x] 快照 #1/#2 推送
- [x] v1.2.1 产物验证 + notes
- [ ] （长期）官方 keystore 口令 → 官方同签名重打
