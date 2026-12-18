# Devlog — 2026-12-18 · Xiaomi 14 启动崩溃修复（v1.1.1）

> 本日志为实时归档：执行步骤、思考方向、bug 挖掘、执行计划、待办事项随进展增量更新，
> 每个里程碑做「提交 + 推送」快照，防止环境回收导致信息丢失。

## 1. 任务背景

用户在小米 14 上安装 [CloniX Releases](https://github.com/txorav/CloniX/releases) 最新包后启动即闪退，logcat 报：

```
FATAL EXCEPTION: main
Process: dev.cloneforge, PID: 27665
java.lang.RuntimeException: Unable to instantiate activity
  ComponentInfo{dev.cloneforge/dev.cloneforge.app.MainActivity}
Caused by: NullPointerException: Attempt to invoke virtual method
  'android.content.Context android.content.Context.getApplicationContext()'
  on a null object reference
  at android.content.ContextWrapper.getApplicationContext(ContextWrapper.java:163)
  at dev.cloneforge.app.CloneHistoryStore.<init>(CloneHistoryStore.kt:22)
  at dev.cloneforge.app.MainActivity.<init>(MainActivity.kt:51)
  at java.lang.Class.newInstance(Native Method)
```

## 2. 思考方向

- 崩溃发生在 `Class.newInstance → MainActivity.<init>`：这是 Activity **实例化阶段**（`performLaunchActivity` 第一步），早于 `attach()`。
- 此阶段 `ContextWrapper.mBase == null`，任何在**构造函数/字段初始化器**里对 Activity 上下文调用 `getApplicationContext()` 都必然 NPE。
- 栈轨迹精确指向两个文件行号：`MainActivity.kt:51`（构造处）与 `CloneHistoryStore.kt:22`（触发处）——这是**eager 初始化 + 构造期访问 Context** 的教科书式组合。
- 关键疑问：该崩溃**与小米 14 无关**，任何设备装同一 APK 都会 100% 闪退；若真有其他设备能跑，说明线上存在多个构建来源。

## 3. Bug 挖掘与根因分析

| 位置 | v1.1.0（发布的 APK） | main HEAD（未发布） |
|---|---|---|
| `MainActivity.kt:51` | `private val history = CloneHistoryStore(this)` ← 构造期 eager 初始化 | `private val history by lazy { CloneHistoryStore(this) }`（36b68cc 已改） |
| `CloneHistoryStore.kt:22` | `private val prefs = context.applicationContext.getSharedPreferences(...)` ← 构造期解引用 | 同代码，但只在首次 `history` 访问时执行（onResume 之后，mBase 已就绪） |

- 逐行核对：`git show v1.1.0:...MainActivity.kt` 第 51 行确认为 eager 字段初始化，与崩溃栈行号**完全吻合**。
- 修复提交为 **36b68cc**（`feat: engine hardening phase 3 ...`，2026-10-25 之后入库）→ **修复早已存在于源码，但从未发布**：v1.1.0 tag 早于修复，此后仅推送了 main，未再发版。
- 排查同类隐患：全仓 grep 构造期 `CloneHistoryStore(this)` / `PreferencesManager(this)`：
  - `MainActivity.kt:74/75` → `by lazy`，安全。
  - `CloneService.kt:88` → 位于 `runClones()` 方法体内（Service attach 后调用），安全。
  - 结论：**HEAD 无残留同类缺陷，无需改代码**，任务收敛为「把修复发布出去」。
- 旁证：main HEAD（da50e8a）CI 绿灯 → HEAD 可正常构建签名 APK。

## 4. 执行计划（SemVer：bug 修复 → PATCH v1.1.1）

1. [x] 克隆仓库，勘察结构与 CI（build.yml：tag 触发构建 + 自动创建 release）
2. [x] 根因分析：v1.1.0 构造期 Context NPE，修复已在 HEAD（36b68cc）
3. [x] 归档本日志（快照 #1）
4. [ ] 版本号 bump：`app/build.gradle.kts` versionCode 1→2、versionName "1.0.0"→"1.1.1"（同时纠正 v1.1.0 tag 未同步 versionName 的欠账）
5. [ ] 推送 main（快照 #2），打 tag `v1.1.1` 触发 CI 构建签名 APK 并自动建 release
6. [ ] 盯 CI → 验证产物：下载 release APK、计算 SHA-256 与文件大小
7. [ ] 按 AGENTS.md 统一模板改写 release notes（元数据表 / 概述 / 分类 changelog / 维护者 / 校验和与产物链接）
8. [ ] 回填验证结论（快照 #3，最终）

## 5. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 本 devlog 建立（根因分析 + 计划） | `f615859` |
| #2 | versionCode/versionName bump 至 1.1.1 (2) | 回填于推送后 |
| #3 | 验证结论回填、release 链接与校验和 | 待生成 |

## 6. 待办事项（滚动）

- [ ] devlog 快照 #1 推送
- [ ] 版本 bump + 快照 #2 推送
- [ ] tag `v1.1.1` 触发 CI
- [ ] CI 构建成功、release 产物验证（APK 签名/SHA-256/大小）
- [ ] release notes 按 AGENTS.md 模板补全（含校验和）

## 7. 验证结论（待回填）

- CI run：待构建触发后回填。
- 产物 SHA-256 / 大小：待下载 release APK 后回填。
- release notes：待按 AGENTS.md 统一模板改写后回填链接。
- 根因与修复映射：v1.1.1 将包含 36b68cc 的 lazy 初始化修复（v1.1.0 与 HEAD 之间唯一触及该文件的提交），小米 14 上的启动 NPE 随此版本消除；崩溃本身与机型无关，属于「修复未发布」的历史欠账，本次一并清偿。
