# Devlog — 2026-12-30 · 未签名APK证书兜底 + 损坏文件提示 + Shizuku授权自动弹起（v1.2.4）

> 实时归档。v1.2.3 的「失败显性化」已生效——用户截图直接亮出了真因。

## 1. 用户反馈（截图实证）

v1.2.3 显性化后，用户复测看到两条真实 Toast：

1. **「无法读取所选 APK：Failed to find end record」** — 导入阶段 `ZipFile(file)` 找不到 EOCD：所选文件**截断/损坏/根本不是 APK**（可能是 HTML 下载页、源码 zip、不完整下载）。
2. **「克隆未完成：Unable to extract X.509 certificate from 1798607053966_2196」** — 构建阶段 `extractCertificateFromApk` 失败：APK 有效但**未签名 / 仅 V1**，提不出证书，pipeline 直接中断。

另提新需求：**Shizuku 授权要自动弹起**（不用再去设置页手动点）。

## 2. 修复方案（PATCH v1.2.4，versionCode 8）

1. **未签名 APK 证书兜底**（修 #2）：`ApkIngestor.ingestApkFile` 中证书提取失败时，回退到 `ApkAlignAndSignEngine.generatePlaceholderCertificate()`（复用现有自签证书构建器生成的占位 DER），而不是抛异常中断。native 签名校验 hook 拿到一个 well-formed 占位 DER 即可，克隆继续。
2. **损坏/非APK文件提示**（修 #1）：`openContainer` 的 ZipFile 异常转成可执行文案——「所选文件不是可读 APK/XAPK（可能截断/损坏/非 APK），请重新完整下载或换一个文件」，不再只抛原始 `Failed to find end record`。
3. **Shizuku 授权自动弹起**（新需求）：三个克隆面板（APK/单应用/批量）的静默安装开关，现在只要 Shizuku **服务在跑**（`isShizukuAvailable`）就启用（不再要求已授权）；用户点开开关时若未授权，自动 `ShizukuInstaller.requestPermission(1001)` 弹起系统授权框。

## 3. 执行计划

1. [x] 证书兜底 + 损坏提示 + Shizuku 自动授权 + bump 1.2.4 (8)（快照 #1）
2. [ ] 推送 main → CI → tag v1.2.4 → release（产物 `CloniX-v1.2.4-trae.apk`）
3. [ ] 回填 SHA-256/尺寸（实测后）

## 4. 快照记录

| 快照 | 内容 | 提交 |
|---|---|---|
| #1 | 未签名证书兜底 + 损坏文件文案 + Shizuku自动授权 + bump 1.2.4 (8) | 本提交 |

## 5. 验证结论（最终回填）

- CI run [52684405630](https://github.com/longyun886/CloniX/actions/runs/52684405630)：✅ success（tag `v1.2.4`）。
- 产物 [`CloniX-v1.2.4-trae.apk`](https://github.com/longyun886/CloniX/releases/download/v1.2.4/CloniX-v1.2.4-trae.apk)：SHA-256 `a8f5d59a5c568679804eeece9253ef399e7f606af097a9d7ac37735874986e6b`，25,626,579 B（24.44 MB），APK Signing Block (v2) 在位 ✅。
- release 已发布（标题 `【trae·修复】`）：https://github.com/longyun886/CloniX/releases/tag/v1.2.4

## 6. 待办事项（滚动）

- [ ] 用户复测：未签名 APK 现在应能克隆；Shizuku 开关点开即弹授权框
- [ ] （长期）官方 keystore 口令 → 官方同签名重打
