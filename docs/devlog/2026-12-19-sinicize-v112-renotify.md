# Devlog — 2026-12-19 · CloniX 汉化 + v1.1.2 官方签名发布 + ReNotify 汉化

> 实时归档：执行步骤、思考、bug、计划、待办随进展增量更新；每个里程碑「提交 + 推送」快照。

## 1. 任务背景（用户指令拆解）

1. 官方 keystore 已公开于 [v1.1.0 release](https://github.com/txorav/CloniX/releases/download/v1.1.0/CloniX-release.keystore) → 目标「官方同签名」构建。
2. CloniX 汉化，作为「增强」追加进 PR #3 分支。
3. 上游合并 PR #3 后用官方 keystore 重打 **v1.1.2** tag → 官方 Releases 页面发布同校验和流程修复包。
4. 盯 PR #3 的 CI 与合并状态。
5. 汉化 [ReNotify-App-OpenSource](https://github.com/Bahoz420/ReNotify-App-OpenSource) 并同步（fork 至 longyun886 + 上游 PR）。

## 2. 思考方向

- **签名**：`CloniX-release.keystore` 为 PKCS12，口令已穷尽全部文档化候选（`cloneforge-ci-pass`（CI 兜底）、`cloneforge`、`clonix`、空口令等，真实报错均为 `keystore password was incorrect`）；仓库/README/两版 release notes/CI 历史/issues 均无公开记录。→ 决策：汉化先行，v1.1.2 先以 fork 密钥发布并在 notes 中注明；口令到手后仅需替换 fork 的 4 个 secrets 重打 tag 即可复现官方签名，产物流程（校验和/构建/验证）完全一致。
- **汉化策略（PR 兼容）**：不粗暴覆盖默认英文，采用标准 Android 本地化——`values-zh-rCN/strings.xml` 全量翻译（简体中文系统自动生效，小米 14 国内场景全覆盖）+ 将 MainActivity 硬编码 UI 字符串抽取为资源（英文默认 + 中文翻译），上游合并无副作用。
- **版本**：v1.1.1 → v1.1.2 为 PATCH（修复发布 + 本地化补充），versionCode 2 → 3；同时纠正 About 页滞留的 "v1.0.0 Pro" 版本标签。

## 3. 执行计划

1. [x] 侦察：PR #3 OPEN/MERGEABLE（CI rollup 空，稍后盯）；keystore 口令检索（未果，见 §2 决策）
2. [x] 本 devlog 建立（快照 #1）
3. [ ] CloniX 汉化：strings.xml 增补动态字符串 key → `values-zh-rCN` 全量翻译 → MainActivity ~30 处字面量 → getString() → 布局 9 处字面量 → @string 引用（快照 #2）
4. [ ] v1.1.2 bump + tag → fork CI 构建签名 → release + 校验和（快照 #3）
5. [ ] ReNotify 勘察 → 汉化 → fork 同步 + 上游 PR（快照 #4）
6. [ ] 盯 PR #3 CI/合并；官方签名方案待口令（一次性 secrets 替换）

## 4. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 本 devlog 建立 | `2a8207b` |
| #2 | CloniX 汉化（zh-rCN 全量 + 字符串抽取） | `1e4a05d` |
| #3 | v1.1.2 bump/tag/release/验证回填 | 待生成 |
| #4 | ReNotify 汉化同步 | 待生成 |

## 5. 待办事项（滚动）

- [x] devlog 快照 #1 推送
- [x] CloniX 汉化完成并推送（PR #3 自动增强；CI run 50359186502 编译验证 ✅）
- [ ] v1.1.2 发布（fork CI + release notes 模板 + SHA-256）
- [ ] ReNotify 汉化 + fork + 上游 PR
- [ ] PR #3 CI 验证 + 合并跟踪
- [ ] （待口令）官方 keystore secrets 替换 → 官方同签名重打

## 6. 验证结论（待回填）

- 待 v1.1.2 CI 与 release 产物验证后回填。
