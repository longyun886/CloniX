# CloniX

[![CI](https://github.com/txorav/CloniX/actions/workflows/build.yml/badge.svg)](https://github.com/txorav/CloniX/actions/workflows/build.yml)

**True multi-instance app cloning for Android 9+ (API 28 – 36).** CloniX (the CloneForge engine, GPL-3.0)
is an open-source Android application that clones installed apps into *real* APK installs — every clone gets its own
Linux UID, SELinux domain, storage sandbox, runtime permissions, and launcher icon — powered by
static binary package mutation and an injected in-process compatibility runtime.

CloniX avoids the fatal on modern Android (12–16) limits of legacy virtual-container cloners
(VirtualApp-style Binder UID mismatches, phantom process killing, keystore2 alias collisions,
shared storage): each clone is a **first-class citizen of the OS itself**.

## 🇨🇳 简体中文汉化版 / Sinicized Fork (maintained by [longyun886](https://github.com/longyun886))

**中文** — 本 fork 在上游基础上发布修复/汉化版：

- **v1.1.1**：修复启动崩溃（Activity 构造期 Context NPE——任何设备安装官方 v1.1.0 均 100% 闪退，小米 14 为首批报告。根因分析与修复时间线见 [devlog](docs/devlog/2026-12-18-xiaomi14-crash-fix.md)）。
- **v1.1.2**：**全量简体中文界面**——139 条字符串资源翻译 + 40 处硬编码 UI 文案资源化（Toast/对话框/批量操作全覆盖），中文系统开箱即用。过程见 [devlog](docs/devlog/2026-12-19-sinicize-v112-renotify.md)。
- **v1.2.0**：**支持从未安装的 APK / XAPK / APKS 文件直接克隆**，并在克隆面板中**按需勾选插件载荷**（SHA-256 校验后嵌入克隆包 `assets/cloneforge/plugins/`）。见下方「APK 文件克隆与插件载荷」章节。
- **v1.2.1**：修复「选好 APK 后没有安装确认」——确认意图挂载到通知（contentIntent + 「立即安装」按钮），手动安装补「安装未知应用」权限门。见 [devlog](docs/devlog/2026-12-30-install-confirm-fix.md)。
- **v1.2.2**：修复「确认按钮不可见」的真正根因——v1.2.0 插件区撑爆面板导致「开始克隆」被裁出屏幕：面板改为可滚动 + 插件区默认折叠；并修正确认通知 extras 键与高优先级渠道。见 [devlog](docs/devlog/2026-12-30-sheet-scroll-confirm-fix.md)。

**English** — this fork ships the startup-crash fix (v1.1.1: constructor-time Context NPE, 100% crash on the official v1.1.0 build on any device), a **full Simplified Chinese UI** (v1.1.2: 139 translated string resources + 40 hardcoded UI strings extracted to resources), **APK/XAPK/APKS file ingestion with SHA-256-verified optional plugin payloads** (v1.2.0), the install-confirmation fix (v1.2.1), and the reachable-confirm-button fix (v1.2.2: scrollable clone sheet + collapsible plugin section + fixed confirm extras/channel).

| 下载 / Download | 内容 / Contents | SHA-256 |
|---|---|---|
| [CloniX v1.1.1 APK](https://github.com/longyun886/CloniX/releases/download/v1.1.1/app-release.apk) | 启动崩溃修复 / startup-crash fix | `707d97d6…05087e`（完整值见 [release notes](https://github.com/longyun886/CloniX/releases/tag/v1.1.1)） |
| [CloniX v1.1.2 APK](https://github.com/longyun886/CloniX/releases/download/v1.1.2/app-release.apk) | 崩溃修复 + 简体中文 / fix + zh-CN UI | `9b09a5eb…4ae93`（完整值见 [release notes](https://github.com/longyun886/CloniX/releases/tag/v1.1.2)） |
| [CloniX v1.2.1 APK](https://github.com/longyun886/CloniX/releases/download/v1.2.1/app-release.apk) | 安装确认修复 / install-confirm fix | `c1177bfb…07291`（完整值见 [release notes](https://github.com/longyun886/CloniX/releases/tag/v1.2.1)） |
| [CloniX v1.2.2 APK](https://github.com/longyun886/CloniX/releases/download/v1.2.2/app-release.apk) | 确认按钮可达（面板滚动+插件折叠）/ reachable Start button | `69da965c…ca01d5`（完整值见 [release notes](https://github.com/longyun886/CloniX/releases/tag/v1.2.2)） |

- **Release 溯源标记约定 / Provenance markers**: 本 fork 由 **trae**（AI 构建流水线）发布的 release 标题统一带标记——`【trae·修复】`（bug 修复类）、`【trae·汉化】`（本地化类）、产物文件名形如 `CloniX-v<版本>-trae.apk`。早期发布（v1.1.1 / v1.1.2 / v1.2.1 / v1.2.2）沿用 `【longyun886·修复/汉化】` 历史标记。无标记的 release（如 v1.1.3「密钥 上游签名文件」、v1.2.0）为上游/并行会话产物。
- 全部发布与校验和 / All releases & checksums: **<https://github.com/longyun886/CloniX/releases>**
- 上游同步 PR / Upstream sync PR: **[txorav/CloniX#3](https://github.com/txorav/CloniX/pull/3)**
- 系统要求 / Requirements: Android 9.0+（API 28）· `arm64-v8a` / `armeabi-v7a`
- ⚠️ 签名说明 / Signature: fork 使用自有密钥签名 / fork-signed with its own key —— 与官方包互升级需先卸载 / uninstall required when switching between official and fork builds。官方 `CloniX-release.keystore` 口令未公开；公开后本 fork 将以官方密钥重打 tag，产出与官方同签名的构建。

## APK 文件克隆与插件载荷（v1.2.0）

### 从未安装的 APK / XAPK / APKS 克隆
在「应用」标签点击 **「从 APK 克隆」**，选择本地 APK、XAPK 或 APKS：

1. `ApkIngestor.copyUriToCache()` 将 Uri 复制到应用私有缓存，避免授权过期。
2. `ApkIngestor.peekApkFile()` 用 ARSCLib 直接解析二进制 `AndroidManifest.xml` 得到包名、版本与应用名；XAPK/APKS 容器还会读取 `manifest.json` 的名称。
3. 克隆面板按该包名**自动预选推荐插件**；确认后 `CloneService` 将源路径传给 `CloneForgePipeline`。
4. `ApkIngestor.ingestApkFile()` 解包 base + split APK，从 V2/V3/V3.1 APK Signing Block 提取原始 X.509 DER 证书（回退 V1 PKCS#7 CMS），并保留原始签名块。
5. 若单 APK 无 split 却残留 `requiredSplitTypes` / `splitTypes`，`ManifestAndArscMutator.stripSplitRequirementsIfNoSplits()` 会清除该属性，避免 `INSTALL_FAILED_MISSING_SPLIT`。

### 可选插件载荷（克隆时酌情勾选）
设备端克隆无法运行 apktool/javac 编译任意 smali/Java，因此所选插件的**原文与来源**经 SHA-256 逐文件校验后打包进克隆 APK 的 `assets/cloneforge/plugins/<id>/`，并同步写入 `selected_plugins.json` 与 `config.json` 的 `selected_plugins` 字段，供 Zip2Git / MT / FiiNote 补丁脚本离线调用。

| 插件 ID | 名称 | 适用包名（自动推荐） | 来源 |
|---|---|---|---|
| `documents_provider_v2` | AppDataDocumentsProvider v2 文件注入器 | Zip2Git / GitPush | [zip2git-apks v2.18.0](https://github.com/longyun886/zip2git-apks/releases/tag/v2.18.0) |
| `mod_gallery` | 随手写图库插件 ModGallery（v1.9.44 + 当前增强版） | FiiNote 系 | [FiiNote v1.9.44](https://github.com/longyun886/FiiNote/releases/tag/v1.9.44) |
| `clip_native_write_v2025` | 剪贴板原生写入 Kit v2.0.25（推荐） | FiiNote 系 | [FiiNote v2.0.25-k3](https://github.com/longyun886/FiiNote/releases/tag/v2.0.25-k3) |
| `clip_native_write_v2024` | 剪贴板原生写入 Kit v2.0.24（历史基线，默认不选） | — | [FiiNote v2.0.24-k3](https://github.com/longyun886/FiiNote/releases/tag/v2.0.24-k3) |
| `fiinote_v1994_patch` | 随手写 v1.9.94 补丁包（历史基线，默认不选） | — | [fiinote-mod v1.9.94-patch-pack](https://github.com/longyun886/fiinote-mod/releases/tag/v1.9.94-patch-pack) |

插件原文存放在仓库 `plugins/` 目录，由 `ci/prepare_payload.sh` 打包进宿主 APK 的 `assets/cloneforge/plugins/`；哈希清单见 [`plugins/README.md`](plugins/README.md)。

## How it works

### Builder pipeline (runs inside CloniX)
1. **Ingest** the installed app (base + split APKs), extract the original X.509 certificate and
   the raw V2/V3 APK Signing Block.
2. **Mutate the binary AndroidManifest.xml** with [ARSCLib]: rename the package
   (`com.target.app → com.target.app.cf001`), expand relative class names, rewrite
   process/taskAffinity prefixes, re-authority every `<provider>`
   (`authority → authority.cf001`), remap declared permissions, strip `sharedUserId`, and record
   the original `Application`/`AppComponentFactory` in injected `<meta-data>`.
3. **Patch `resources.arsc`**: rewrite `app_name` per locale and recolor launcher icons
   (HSL hue shift) so clones are visually distinguishable.
4. **Inject the compatibility runtime**: append `runtime-payload.dex` as `classes<N+1>.dex`,
   pack the native hook engine (`lib/<abi>/libcloneforge_core.so`, 16 KB-aligned), and embed
   `assets/cloneforge/{config.json, origin_cert.der, origin_apk.bin}`.
5. **Align & sign** (V1 + V2 + V3 schemes, 16 KB page-size alignment for Android 15/16) with a
   per-device persistent key so clone updates install in place.
6. **Install** atomically via `android.content.pm.PackageInstaller` sessions (multi-APK safe).

### Runtime engine (runs inside the clone)
The payload dex executes before `Application.attachBaseContext()` via `AppComponentFactory`
(API 28+) and installs:

| Subsystem | Purpose |
|---|---|
| `SignatureSpoofHook` | `IPackageManager` proxy — clone sees the **original app's** certificates, install source shows Play Store |
| `IntentRouterHook` | explicit `ComponentName`/`setPackage(orig)` traffic is re-routed inside the clone; Android 14+ receiver export flags auto-fixed |
| `ProviderUriHook` | `content://` authority translation table so providers/FileProvider survive re-authority |
| `PackageNameRouter` | stack-aware `getPackageName()` — system Binder calls get the clone package, app-level checks get the original |
| `DeviceIdentityHook` | per-clone persistent synthetic `ANDROID_ID`, Widevine ID, GAID, IMEI, ICCID, MAC |
| `AccountManagerHook` | isolates `AccountAuthenticator` & `SyncAdapter` XMLs and proxies AccountManager/ContentResolver queries without system account collisions |
| Native `libcloneforge_core.so` | `openat/faccessat/fstatat64` (PLT/Symbol hook via ShadowHook): pristine original APK served to integrity checkers, hardcoded `/data/data/<orig>` paths redirected, `/proc/self/maps` scrubbed through a filtered `memfd` |

## Modules

```
app/             CloniX UI (Material 3): app picker, clone options, history, installer flow
patcher/         Mirror binary engine: ingest, AXML/ARSC mutation, dex+libs injection, signing, installer
runtime-payload/ Pure-Java payload dex injected into clones (CFComponentFactory, hooks)
native-bridge/   NDK hook engine (ShadowHook), 16 KB page-aligned, arm64-v7a/arm64-v8a
ci/prepare_payload.sh   CI step: dexifies the payload AAR and packs assets before the app build
```

## Build

Releases are built automatically by GitHub Actions (`.github/workflows/build.yml`) on every push
and tag (`v*` creates a GitHub release with the signed APK). To build locally:

```bash
# 1. Build the runtime payload + native bridge AARs
gradle :runtime-payload:assembleRelease :native-bridge:assembleRelease

# 2. Pack the payload dex + native libs into app assets
ci/prepare_payload.sh        # requires ANDROID_HOME with platforms + build-tools

# 3. Build the app
gradle :app:assembleRelease
```

Release signing already works out of the box: CI resolves repository secrets
`CF_KEYSTORE_BASE64`, `CF_KEYSTORE_PASS`, `CF_KEY_ALIAS`, `CF_KEY_PASS` (the project's stable
RSA-2048 key, so successive release APKs upgrade in place without "signature mismatch").
If no secrets are set, CI falls back to an ephemeral keystore (fresh key per run). To use your
own key, generate one and set the four secrets yourself:

```bash
keytool -genkeypair -v -keystore my.rks -alias cloneforge -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=CloniX Release"
base64 -w0 my.rks | gh secret set CF_KEYSTORE_BASE64 -R OWNER/CloniX --body "$(cat -)"
gh secret set CF_KEYSTORE_PASS -R OWNER/CloniX
gh secret set CF_KEY_ALIAS   -R OWNER/CloniX
gh secret set CF_KEY_PASS    -R OWNER/CloniX
```

## Install requirements
- Android 9.0+ (API 28)
- Grant **"Install unknown apps"** for CloniX (standard `REQUEST_INSTALL_PACKAGES` flow).
- arm64-v8a / armeabi-v7a devices (the native engine only hooks thumb/arm32 + arm64).

## Roadmap
- ✅ LSPlant-based ART hooks (package router, device-identity spoofing, ContentResolver/FileProvider
  interception) — active since v1.1.0 via the shadowhook-backed C++ bridge in `native-bridge`.
- ✅ Account-authenticator & SyncAdapter XML rewriting and runtime virtualization (spec §8).
- ✅ Shizuku/ADB silent installer bridge (`USER_ACTION_NOT_REQUIRED` without being a device owner; streamed stdin session pipelining via `pm install-write -S`).

## Language & contributing
PRs welcome. For design changes, please open an issue first so the architecture direction is
discussed before implementation.

## Legal / ethical notice
CloniX is a technical research tool for legitimate multi-account use of apps **you are
entitled to use** — a personal productivity need, QA testing, accessibility, or recovering from
vendor account limits, for example. You are responsible for complying with the terms of service
of the apps you clone, applicable law, and intellectual property. The tool does not distribute
copyrighted applications and does not assist with piracy, license bypass, cheating, or fraud.
The project is distributed under **GPL-3.0**.
