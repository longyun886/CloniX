# Devlog — 2026-12-30 · 「选好 APK 确认后没动静」静默失败修复（v1.2.3）+ 署名改 trae + 产物文件名

> 实时归档：执行步骤、思考、bug、计划、待办随进展增量更新；每个里程碑「提交 + 推送」快照。

## 1. 任务背景（用户指令拆解）

1. 署名标记应为 **trae** 而非 longyun886（发布标题打标）。
2. release 产物必须有正经文件名，不能糊弄（默认 `app-release.apk`）。
3. 复测反馈：**原有「从已安装应用克隆」一切正常；但「选择 APK 文件 → 面板确认 → 点开始克隆」后毫无动静**。

## 2. 思考方向与 bug 挖掘

- 已安装应用克隆正常 = `buildAndInstall` → 签名 → `installCloneBundle` → 通知 整条链全部通；唯一代码差异分支是 `sourceApkPath != null`（APK 文件路径走 `ingestApkFile`，已安装走 `ingestInstalledPackage`）。
- APK 文件路径任何环节抛异常（最可能候选：未签名 / V1-only APK 的 `extractCertificateFromApk` 失败；或 splits 启发式匹配不全导致 `INSTALL_FAILED_MISSING_SPLIT`）都会被 pipeline `catch(t)` 吞成 `CloneResult(success=false, message=…)`。
- **真凶定位（反馈层）**：`MainActivity.collectCloneBus()`（MainActivity.kt:820）对 `finished=true` 事件**只 `renderClones()`**，对 `success=false` **零任何 Toast / Snackbar 反馈**；同时失败通知走 `CHANNEL_INSTALL_JOBS`，HyperOS 下通知权限被拒/被收 → 用户只看到「开始克隆」Toast 一闪，之后毫无动静。
- 即：构建不是没跑，是**失败原因被 UI 吞掉了**。先把失败显性化，再谈具体根因。

## 3. 修复方案（PATCH v1.2.3，versionCode 7）

1. **失败显性反馈**：`collectCloneBus()` 中对 `event.finished && !event.success` 弹 `Toast.LENGTH_LONG`，内容取 `event.message`（构建/安装阶段的具体异常文本），并兜底 `notif_install_failed_generic`。新增字符串 `toast_clone_failed_arg`（中英 1:1）。
2. **产物规范化命名**（CI）：build.yml 新增「Rename artifact」步，把 `app-release.apk` 复制为 `dist/CloniX-v<版本>-trae.apk`，upload-artifact 与 release 均挂该命名文件。版本号取自 `GITHUB_REF_NAME`（去掉 `v` 前缀）。
3. **署名改 trae**：README 溯源约定改为 `【trae·修复】` / `【trae·汉化】` + 产物文件名约定；历史 release 标题保留原 `【longyun886·…】` 标记。
4. About 版本标签 → 1.2.3。

## 4. 执行计划

1. [x] 根因分析（§2）
2. [x] 失败显性 Toast + bump 1.2.3 (7) + CI 产物改名 + README 约定（快照 #1）
3. [ ] 推送 main → CI 验证 → tag `v1.2.3` → release（产物文件名 `CloniX-v1.2.3-trae.apk`）
4. [ ] 产物 SHA-256 / 尺寸回填（实测后填，不预填）
5. [ ] 实测用户场景：选 APK → 面板 → 开始克隆 → 失败原因 Toast 是否可见；若为「证书提取失败」则再补 V1-only 兜底

## 5. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 失败显性化 Toast + 中英串 + bump 1.2.3 (7) + CI 产物改名 + README trae 约定 | 本提交 |

## 6. 验证结论（最终回填）

- CI run [52681373255](https://github.com/longyun886/CloniX/actions/runs/52681373255)：✅ success（tag `v1.2.3`，含 Rename artifact + Release 步）。
- 产物 [`CloniX-v1.2.3-trae.apk`](https://github.com/longyun886/CloniX/releases/download/v1.2.3/CloniX-v1.2.3-trae.apk)：SHA-256 `ec2234864419744defceeef262951d4d87c8bd1b82f20e3b6da0df69a2534078`，25,626,575 B（24.44 MB），APK Signing Block (v2) 在位 ✅。
- release 已发布（标题带 `【trae·修复】`）：https://github.com/longyun886/CloniX/releases/tag/v1.2.3
- 关键实证：产物文件名已是规范命名 `CloniX-v1.2.3-trae.apk`（不再是默认 `app-release.apk`）。

## 7. 待办事项（滚动）

- [ ] 用户复测：选 APK → 面板 → 开始克隆 → 现在应能看到失败原因 Toast；若为「未签名 APK 证书提取失败」→ 在 `extractCertificateFromApk` 增加 V1-only / 无签名兜底（克隆签名时用占位证书）
- [ ] （长期）官方 keystore 口令 → 官方同签名重打
