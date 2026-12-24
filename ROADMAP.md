# LinkSync 需求与开发路线图 (ROADMAP)

> 创建时间：2026-12-24  
> 工作区：`C:\Users\Enrique\.gemini\antigravity\scratch\LinkSync`  
> 说明：用于先集中记录新需求与优化点，确认后统一批量实现。

---

## 1. 待记录的新需求

<!-- 在此按模块补充你的新需求，例如：网页端看板、Android App、Apps Script 后端 -->

### 网页端视觉看板（`web/index.html`）
- [ ] **详情弹窗双向同步编辑**：支持在详情弹窗中直接编辑平台、博主、数据、简介等字段，重点支持编辑表格已有的 **M 列「备注」**；保存后调用 Apps Script `update` 接口写回 Google 表格，实现网页端与 App 端双向同步。
- [ ] **复制原链接 / 复制 ID 按钮**：在详情弹窗「打开原链接」旁新增「复制原链接」和「复制 ID」按钮，方便复制链接下载视频及后续关联。
- [ ] **已下载视频关联与播放**：
  - 看板顶部新增「扫描匹配视频」按钮，触发后端自动关联云端视频。
  - 卡片展示「已下载」徽章，支持按「已下载 / 待下载」筛选。
  - 详情弹窗支持「播放已存视频」（或内嵌 Google Drive `/preview` 预览播放）。

### Android 客户端（App）
- [ ] *（待补充）*

### 后端接口（Google Apps Script / 表格）
- [ ] **表格新增列**：**P 列「收藏状态」**（对接 `isFavorite`）、**Q 列「云端视频」**（存储 Google Drive 视频 File ID 或预览链接）。
- [ ] **新增 `scanVideos` 接口**：遍历 Google Drive 指定文件夹（如 `LinkSync_Videos` / `视频数据库`），按文件名中包含的记录 `ID` 自动匹配写入 Q 列，并将 N 列「状态」更新为 `已下载`。

### 本地辅助脚本（Windows）
- [ ] **视频重命名与上传脚本**：输入视频文件和复制的记录 `ID`，自动将 ID 写入文件名，并上传/移动至 Google Drive 指定视频文件夹（`LinkSync_Videos` / `视频数据库`）。

---

## 2. 已有待办（来自 HANDOFF.md）

- [ ] **离线 OCR**：在详情页增加手机本地离线 OCR（如 Google ML Kit 中文文字识别），作为 Gemini Vision 的快速备选。
- [ ] **收藏状态多端同步**：目前仅在 Android App 端支持收藏标注，尚未同步至 Google 表格；后续需将 `isFavorite` 字段同步写入 Google 表格新增列。

---

## 3. 已完成

- [x] Room 数据库 v6（`imageUrl`、`isFavorite`）
- [x] 首页剪贴板一键同步、搜索、收藏夹、随机复盘、已传图徽章、新矢量图标
- [x] 详情页多图原图上传/预览/删除、自动保存开关、博主搜索复用、链接短按打开/长按复制
- [x] 抖音图文链接解析与设置页云端拉取/清空
- [x] Google Apps Script `doPost` 全接口与网页端视觉看板基础功能
