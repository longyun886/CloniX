# 插件提取版备份与来源标注

本目录集中备份用户指定的 4 组插件提取版，逐项标明**来源仓库 / Release / SHA-256 / 适用场景 / 是否被取代**，便于 CloniX 克隆时按需注入，也便于溯源比对。

## 结论：哪个是最好的一版？

| 维度 | 结论 |
|---|---|
| **当前最完整可用的主线** | **FiiNote v2.0.31-k3**（本仓库 `main`）：已吸收并超越四插件的全部能力——原生 `Editable.replace` 写入 + 剔除录音占位动态文本的**正文骨架回读核验** + `U+FFFC`/obj 保护 + 原生保存落盘 + 剪贴板前台补读自动写入 + 游龙戏凤空格/换行真值表 + shortcuts 自适应 lab/`.cf001`。 |
| **独立提取版中最佳** | **插件3️⃣ `ModClip_Native_Write_Kit_v2.0.25.zip`**（SHA-256 `fd8043ad...`）：是 v2.0.24 的修复继任版，含完整 5 模块源码 + 已编译 smali + 5 处 `FiiNote.smali` 真实钩子 + 单测，可自包含迁移；`v2.0.24.zip` 存在已修复的写入/落盘缺陷，勿再使用。 |
| **其余插件定位** | 插件1️⃣为 DocumentsProvider 模板（与 v2.19.0 逐字节一致、v2.20.0 起内置）；插件2️⃣为图库插件历史与当前双版本；插件4️⃣为 v1.9.94 历史基线（空格换行按钮 + 增量还原索引合并），能力已被本仓库 v2.0.21+ 增量还原 / v2.0.30 真值表继任，仅作溯源参考。 |

## 逐项来源清单

### 插件1️⃣ Zip2Git 文件注入器 DocumentsProvider 模板

- 文件：`AppDataDocumentsProvider_template_v2.kt`
- SHA-256：`3778783b80b13ca834a38deac989393bca8473e170cebf35c3e3603ecc68a072`
- 来源：https://github.com/longyun886/zip2git-apks/releases/download/v2.18.0/AppDataDocumentsProvider_template_v2.kt
  - 同仓库 `v2.19.0` 附件同名文件**逐字节相同**（diff 为空），即最新独立提取版；`v2.20.0` 起未再单独附带该模板（已内置于 Zip2Git）。
- 用途：向目标 App 注入 `AppDataDocumentsProvider`，让 Zip2Git / SAF 文件选择器能读写应用私有目录（`AppData/Documents`）。
- 推荐：**当前独立提取版即用此份**；若目标 App 已由 Zip2Git v2.20.0+ 处理则无需重复注入。

### 插件2️⃣ 随手写图库插件 ModGallery.java

- 历史独立备份：`ModGallery_v1.9.44.java`，SHA-256 `52caa5e2623396806b22e931d065a30e972cafa65d80b62e4f0f1dd3ca112bfd`
  - 来源：https://github.com/longyun886/FiiNote/releases/tag/v1.9.44（独立备份路径 `source/java/com/fiistudio/fiinote/ModGallery.java`）
  - 本仓库 `plugin/src/...`、`plugin/legacy_java/src/...`、`plugin/legacy_java/...`、`addons/ModGallery_standalone.java` 四处副本均与此逐字节一致（2354 字节）。
- 当前增强版：`ModGallery_current.java`，SHA-256 `1133a3ad0f88f612873bd1a8b5fc308525525cfaccf718ab00280abb9c1d166f`
  - 来源：本仓库 `source/mod/java-ref/com/fiistudio/fiinote/ModGallery.java`（2876 字节）。
- 用途：给随手写增加图库读取/附件选择入口；CloniX 克隆随手写系 App 时可按需注入（需一并编译进 `classes2.dex`）。
- 推荐：新克隆优先 `ModGallery_current.java`；`v1.9.44` 版仅作历史回溯。

### 插件3️⃣ FooView / Texpand 等剪贴板辅助工具写入支持（Native Write Kit）

- 推荐版：`ModClip_Native_Write_Kit_v2.0.25.zip`，SHA-256 `fd8043adb376bd51c163135e9bd57c1cc316d1ba36e34ccaf9fdabe771b50fd0`
  - 来源：https://github.com/longyun886/FiiNote/releases/tag/v2.0.25-k3
  - 含 `ModClipBridge.java` / `ModClipLogic.java` / `ModStageSettings.java` / `ModStageArt.java` / `ModLog.java`、编译后的 `smali_classes2`、5 处 `FiiNote.smali` 真实钩子与迁移文档。
- 历史版：`ModClip_Native_Write_Kit_v2.0.24.zip`，SHA-256 `00afd2ac883e2d5584e32974d31f592059500fe2ec5f8ad368e4c9fb52b4a808`
  - 来源：https://github.com/longyun886/FiiNote/releases/tag/v2.0.24-k3
  - **已被取代**：存在写入/落盘缺陷（只写 `v()`、`z1.k` 的 `n=true` 抑制模型同步、外部 `ACTION_SET_TEXT` 写不进）。
- 后续：v2.0.26~v2.0.30-k3 未改 5 个桥模块写入逻辑，v2.0.31-k3 进一步把 `nativeReplace` 的全文严格核验升级为**正文骨架回读核验**（免疫录音占位动态刷新）。若目标是最新版随手写，直接安装主线包即可。
- 推荐：**提取版中用 v2.0.25.zip**；主线用 v2.0.31-k3。

### 插件4️⃣ 随手写 v1.9.94 补丁包（空格换行按钮 + 增量还原增强）

- 文件：`v1.9.94_IndexMerge.smali`（SHA-256 `f6ed53ff222bc6c95d34ae8f774733766ad96d045f87c8f99e7ac123ef4546b6`）、`v1.9.94_空格换行按钮与增量还原增强.md`（SHA-256 `4776675de63339f241e10e50879cc3789d70b0c526271740d57dec102608587e`）
- 来源：https://github.com/longyun886/fiinote-mod/releases/tag/v1.9.94-patch-pack（资产 `IndexMerge.smali`、`v1.9.94._.+.md`；仓库 `docs/随手写v1.9.94补丁_空格换行按钮+增量还原增强.md`）
- 定位：早期「空格换行按钮 + 增量还原索引合并」补丁基线。其增量还原能力已由本仓库 v2.0.21+ 真并集合并 / `IndexMerge` / 跨 scope 索引对齐演进替代；空格换行按钮已在 v2.0.30-k3 按 `Stage.hit` 真值表重写并在 v2.0.31-k3 修补写入核验。
- 推荐：**仅作历史溯源，不要覆盖现版**。

## 与 CloniX 的关系

CloniX 克隆时可按目标应用类型酌情选择注入上述插件（见 `https://github.com/longyun886/CloniX.git`）；插件文件保持原来源与哈希不变，便于核对注入前后一致性。
