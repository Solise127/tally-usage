<p align="center">
  <img src="./assets/icon.png" alt="Tally logo" width="160">
</p>

<h1 align="center">Tally</h1>

<p align="center">
  本地优先的 AI 编程工具 Token 用量追踪工作台<br>
  零第三方账号绑定 · 私有 WebDAV 多端分片同步 · 订阅额度看板 · 会话小票 · 本地模型网关
</p>

<p align="center">
  <a href="https://github.com/Solise127/tally-usage/releases/latest">
    <img src="https://img.shields.io/github/v/release/Solise127/tally-usage?include_prereleases&style=flat-square" alt="release">
  </a>
  <a href="https://github.com/Solise127/tally-usage/releases">
    <img src="https://img.shields.io/github/downloads/Solise127/tally-usage/total?style=flat-square" alt="downloads">
  </a>
  <a href="https://github.com/Solise127/tally-usage/commits/tally">
    <img src="https://img.shields.io/github/last-commit/Solise127/tally-usage/tally?style=flat-square" alt="last-commit">
  </a>
  <a href="./LICENSE">
    <img src="https://img.shields.io/badge/license-MIT-blue?style=flat-square" alt="MIT License">
  </a>
</p>

<p align="center">
  <a href="https://github.com/Solise127/tally-usage/releases">下载安装包</a>
  ·
  <a href="#-webdav-多端同步">WebDAV 同步</a>
  ·
  <a href="#-跟进上游更新">跟进上游</a>
  ·
  <a href="./TALLY.md">架构与维护说明</a>
  ·
  <a href="https://github.com/Solise127/tally-usage/issues">问题反馈</a>
</p>

---

## ✨ 简介

**Tally**（`dev.solise.tally`）是基于 [juejin-cn/juejin-usage](https://github.com/juejin-cn/juejin-usage)（MIT 协议）构建的**本地优先（Local-First）**桌面分支。它在保留上游全部核心采集与看板能力的基础上，做了以下聚焦于个人隐私与长期可维护性的改造：

- **无账号弹窗、无第三方上报**：彻底移除启动自动弹出掘金登录页、顶栏「关联掘金」按钮及掘金云端上报逻辑，所有统计数据默认仅保存在本机 `~/.ai-usage/`。
- **私有 WebDAV 多端同步**：支持坚果云、Nextcloud、Alist / OpenList、群晖 NAS 等标准 WebDAV 服务，按设备 ID 分目录增量同步并在本地汇总。
- **独立品牌与图标**：专属 Tally 阶梯 T 图标、配套单色系统托盘矢量图标、改版 Tally 会话小票（展示本机设备名与热敏条形码），并默认禁用官方自动更新源，避免被上游包覆盖。
- **低冲突跟随上游**：新增模块全部外置，上游文件只保留极薄特性开关与挂钩；`main` 分支保持与上游一致，`tally` 分支承载个人定制。

## 📦 下载安装

前往 [Releases](https://github.com/Solise127/tally-usage/releases) 下载对应平台安装包：

- **Windows (x64)**：`Tally_*_x64-setup.exe`
- **Android (8.0+)**：`Tally_*_android.apk`（原生 Kotlin + Jetpack Compose 只读看板，直连同一 WebDAV 目录，支持离线缓存、设备筛选、趋势图、热力图与 Tally 小票）

> [!NOTE]
> Tally 与原版共用 `~/.ai-usage/` 数据目录，已有历史统计会自动保留；安装并启动 Tally 前，请先从系统托盘退出旧版客户端（同一时间仅运行一个桌面端实例）。

## 🧩 核心功能

- **多工具 Token 与费用追踪**：自动采集 Claude Code、Codex、Cursor、Antigravity、Trae、Gemini CLI、Copilot CLI、OpenCode、Qoder、DeepSeek Harness、WorkBuddy、CodeBuddy、Mimo、pi 等数十款 AI 编程工具的本地用量与费用估算。
- **订阅额度与趋势看板**：查看今日 / 7D / 30D / 90D / 全部时间的 Token 趋势、热力图、模型分布、项目分布及各渠道订阅剩余额度。
- **Tally 会话小票**：一键生成多纸张风格的用量小票（含热敏打印动画、条形码与设备名），支持复制剪贴板或导出 `tally-usage-*.png`。
- **本地 AI 模型网关 & 桌面宠物**：完整保留上游的本地模型路由网关、请求日志（仅本地保存）与自定义桌面宠物功能。

## ☁️ WebDAV 多端同步

在客户端打开 **设置 → WebDAV 同步** 即可配置：

1. 填写 **WebDAV 服务器地址**（例如坚果云 `https://dav.jianguoyun.com/dav/`）、**远端目录**（默认 `tally-usage`）、**本机设备名**、**用户名**与**密码**（坚果云请使用应用专用密码）。
2. 点击 **测试连接** 确认鉴权与目录正常。
3. 点击 **立即同步**，并可按需开启「本地采集后自动同步」与最小同步间隔。

### 多设备防冲突设计

```text
<WebDAV Root>/<remotePath>/
└── devices/
    ├── <device-id-A>/
    │   ├── meta.json
    │   └── 2026-12.jsonl
    └── <device-id-B>/
        ├── meta.json
        └── 2026-12.jsonl
```

- 每台设备**只写自己的 `<deviceId>` 目录**，绝不覆盖其他电脑的文件；
- 按月分片并通过 SHA-256 增量上传，未变动的历史月份不会重复传输；
- 本地 `cursors/`（与单机日志路径强绑定）绝不跨设备同步；
- 拉取远端其他设备的月度分片后，在本地聚合层自动**累加合并**（两台电脑在同一半小时内使用同一模型/项目也不会互相覆盖）。

## 🔄 跟进上游更新

`main` 分支始终与 `upstream/main` 保持一致，所有定制集中在 `tally` 分支：

```bash
# 拉取上游更新
git fetch upstream

# 快进更新本地 main
git checkout main
git merge --ff-only upstream/main

# 合并上游最新功能到 tally
git checkout tally
git merge upstream/main
```

> 若合并时仅 `README.md` 出现冲突，执行 `git checkout --ours README.md` 保留本仓库 README 即可。

## 🛠️ 本地开发与打包

需要 **Node.js >= 20**、**pnpm** 以及 **Rust（Windows 推荐 `stable-x86_64-pc-windows-msvc` + Visual Studio C++ Build Tools）**：

```powershell
# 1. 安装依赖（跳过未使用的 Electron 二进制下载）
$env:ELECTRON_SKIP_BINARY_DOWNLOAD = '1'
pnpm install

# 2. 启动桌面端开发预览
pnpm dev:desktop:tauri

# 3. 打包 Windows 安装包 (.exe)
$env:RUSTUP_TOOLCHAIN = 'stable-x86_64-pc-windows-msvc'
pnpm build:desktop:tauri

# 4. 打包原生 Android 安装包 (.apk)
cd apps/android
.\gradlew.bat assembleRelease
```

更多细节与目录清单见 [TALLY.md](./TALLY.md)。

## 🙏 致谢与协议

- 上游项目：[juejin-cn/juejin-usage](https://github.com/juejin-cn/juejin-usage)（MIT License）
- 本项目沿用 [MIT License](./LICENSE) 开源。
