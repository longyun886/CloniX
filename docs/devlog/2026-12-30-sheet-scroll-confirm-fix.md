# Devlog — 2026-12-30 · 「选好 APK 后没有确认按钮」根因修复（v1.2.2）+ Release 溯源标记

> 实时归档：执行步骤、思考、bug、计划、待办随进展增量更新；每个里程碑「提交 + 推送」快照。

## 1. 任务背景（用户指令拆解）

1. 给本会话发布的 release 标题打溯源标记（区分/防遗忘）。
2. 用户复测反馈：**CloniX 选好 APK 后还是没有确认功能**（v1.2.1 安装确认修复后依旧）。

## 2. 思考方向与 bug 挖掘

- 复盘 v1.2.1 修复（安装确认通知）后，用户仍看不到「确认」——说明**确认入口本身不可达**，问题在 UI 层而非安装回调层。
- 检查 v1.2.0 新增改动：`bindPluginOptions()` 在**每一个**克隆面板（`sheet_clone`）里无条件渲染 `PluginCatalog.ALL` 的 **5 个 MaterialCheckBox**（每个 ≥48dp 触控高度），并追加说明文字。
- `sheet_clone.xml` 根布局是普通垂直 `LinearLayout`，**没有 ScrollView / NestedScrollView**；`BottomSheetDialog` 内容超过屏高时只裁剪、不滚动。
- 高度估算（v1.2.0 之后）：头部/标题/前缀/数量步进/4 个开关 ≈ 700dp + 插件区（标题 36 + 说明 34 + 5×48 + margin 8 ≈ 318dp）+ 开始按钮 80dp ≈ **1016dp**；小米 14（2670×1200 @ ~440dpi）可用高度 ≈ 900dp → 底部约 116dp 被裁掉：**「开始克隆」确认按钮完全不可见、不可点**。
- 对照 v1.1.2（无插件区）：≈ 700dp，可完整显示——确认是 v1.2.0 插件区引入的 UI 回归。用户「选好 APK 后没有确认」= 面板打开后找不到/点不到确认按钮。
- 附带发现（一并修复）：
  - `InstallStatusReceiver` 读取的 extras 键（`dev.cloneforge.EXTRA_SESSION_ID` / `EXTRA_SESSION_LABEL`）与 `ClonePackageInstaller` 写入的键（`CfConstants.EXTRA_SESSION_ID = "session_id"` / `EXTRA_MUTATED_PACKAGE = "mutated_pkg"`）**不匹配** → sessionId 恒为 -1、通知标题「需要确认：」为空、多克隆通知互相覆盖。
  - 确认通知走 `IMPORTANCE_DEFAULT` 渠道，MIUI 下不横幅弹出。
  - 用户拒绝通知权限后静默继续，无任何提示（而确认通知是后台拦截时的兜底通道）。

## 3. 修复方案（PATCH v1.2.2，versionCode 6）

1. **面板可滚动**：`sheet_clone.xml` 根布局改为 `NestedScrollView`（包裹原 `LinearLayout`），任何内容超高都可滚动到底部按钮。
2. **插件区默认折叠**：`tv_plugins_label` 改为可点击展开/收起（「可选插件载荷（点击展开/收起）」），`tv_plugins_helper` 与 `ll_plugin_options` 默认 `gone` → 默认面板高度回到 ≈700dp，**「开始克隆」按钮开屏即见**；展开后由 NestedScrollView 承接滚动。
3. **确认通知链路修正**：
   - `CfConstants` 新增 `EXTRA_SESSION_LABEL`；`ClonePackageInstaller.installCloneBundle` 增加 `appLabel` 参数并写入回调 Intent；`CloneForgePipeline` 透传。
   - `InstallStatusReceiver` 优先读 `CfConstants` 键并兼容旧键；`CloneBus` 的 `targetPackage` 改用 `EXTRA_MUTATED_PACKAGE`。
   - 新增 `install_confirm` 高重要性通知渠道（`IMPORTANCE_HIGH`），确认通知走该渠道（MIUI 可横幅弹出）。
4. **通知权限被拒提示**：`notifPermissionLauncher` 回调里若 `granted == false`，Toast 提示「通知权限未开启——安装确认可能无法弹出…」。
5. 新增中英字符串 4 条（对齐校验 155:155）；About 版本标签 → 1.2.2。

## 4. Release 溯源标记约定（新增，防遗忘）

本 fork 由 longyun886 发布的 release 标题统一追加标记（写在标题末尾）：

- `【longyun886·修复】` — bug 修复类（v1.1.1、v1.2.1、v1.2.2）
- `【longyun886·汉化】` — 本地化类（v1.1.2）

无标记的 release（如 v1.1.3「密钥 上游签名文件」、v1.2.0）为上游/并行会话产物。该约定同步写入 README 双语区块。

## 5. 执行计划

1. [x] 根因分析（§2）
2. [x] 修复实施 + bump 1.2.2 (6) + 本日志（快照 #1）
3. [x] 推送 main → CI 验证 → tag `v1.2.2` → release（CI run 52676818063 ✅）
4. [x] 产物验证 + release notes 模板（快照 #2）
5. [x] 回填 v1.1.1 / v1.1.2 / v1.2.1 / v1.2.2 release 标题溯源标记 + README 约定
6. [x] PR #3 自动携带

## 6. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 面板滚动+插件折叠+确认链路修正 + bump 1.2.2 (6) | `841a4f4` |
| #2 | 验证结论回填 + release 标题标记 + README 溯源约定 | 本提交 |

## 7. 验证结论（最终回填）

- CI run [52676818063](https://github.com/longyun886/CloniX/actions/runs/52676818063)：✅ success（tag `v1.2.2`）。
- 产物 [`app-release.apk`](https://github.com/longyun886/CloniX/releases/download/v1.2.2/app-release.apk)：SHA-256 `69da965c65b2fae83d7ce128d15f3bfe85acbf392183391d115bdfb047ca01d5`，25,626,099 bytes（24.44 MB），APK Signing Block (v2) 在位 ✅。
- 修复实证：`resources.arsc` 检出「点击展开」「安装确认」「立即安装」✅；中英字符串对齐 155:155。
- release notes 已发布（标题带 `【longyun886·修复】`）：https://github.com/longyun886/CloniX/releases/tag/v1.2.2
- Release 标题溯源标记已回填：v1.1.1 `【longyun886·修复】`、v1.1.2 `【longyun886·汉化】`、v1.2.1 `【longyun886·修复】`、v1.2.2 `【longyun886·修复】`；v1.1.3 / v1.2.0 无标记（非本会话产物）。
- README 已同步：v1.2.1/v1.2.2 下载表 + 溯源标记约定（双语）。

## 8. 待办事项（滚动）

- [x] 快照 #1 推送
- [x] tag v1.2.2 触发 CI
- [x] 产物验证 + notes
- [x] release 标题溯源标记（v1.1.1 / v1.1.2 / v1.2.1 / v1.2.2）
- [x] README 溯源约定 + v1.2.2 链接
- [ ] （长期）官方 keystore 口令 → 官方同签名重打
