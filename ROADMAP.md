# LinkSync 需求与开发路线图 (ROADMAP)

> 创建时间：2026-12-24  
> 工作区：`C:\Users\Enrique\.gemini\antigravity\scratch\LinkSync`  
> 说明：用于先集中记录新需求与优化点，确认后统一批量实现。

---

## 1. 待记录的新需求

<!-- 在此按模块补充你的新需求，例如：网页端看板、Android App、Apps Script 后端 -->

### 网页端视觉看板（`web/index.html`）
- [x] **网页端新建添加视频**：顶部新增「+ 新建记录」按钮与弹窗，支持直接新增记录/添加视频链接或自有素材，不必只能通过手机 App 添加。
- [x] **上传自有图片 / 视频**：新建记录支持留空原链接并多选上传本地图片；视频可通过右键绑定脚本或 `SUBIR` 自动扫描归档。
- [x] **图文链接高清大图归档**：支持在详情弹窗多图上传/粘贴/设为封面/删除，并将高清大图同步至 Google 云端硬盘（`LinkSync_Images`）。
- [x] **详情弹窗双向同步编辑**：支持在详情弹窗中直接编辑平台、博主、数据、简介等字段，重点支持编辑表格已有的 **M 列「备注」**；保存后调用 Apps Script `update` 接口写回 Google 表格，实现网页端与 App 端双向同步。
- [x] **复制原链接 / 复制 ID / 去水印下载按钮**：在详情弹窗「打开原链接」旁新增「复制原链接」「去水印下载」「复制 ID」按钮。
- [x] **已下载/已归档视频关联与播放**：自动扫描匹配 `SUBIR` 文件夹、卡片徽章与筛选、内嵌 Google Drive `/preview` 播放、上传/粘贴/设为封面/删除截图。

### Android 客户端（App）
- [x] **加强哔哩哔哩（Bilibili）视频链接支持**：已在 `LinkParser.kt` 中完善 B 站短链/链接（`b23.tv` / `bilibili.com` / `bili2233.cn`）识别、标题清理、UP 主提取与平台分类。

### 后端接口（Google Apps Script / 表格）
- [x] **表格新增列**：**P 列「收藏状态」**（对接 `isFavorite`）、**Q 列「云端视频」**（存储 Google Drive 视频 File ID 或预览链接）。
- [x] **新增 `scanVideos` 接口**：遍历 Google Drive `SUBIR` 文件夹，按文件名中包含的记录 `ID` 自动匹配写入 Q 列，并将 N 列「状态」更新为 `已归档`。

### 本地辅助脚本（Windows）
- [x] **视频重命名与上传脚本**：已实现右键菜单「绑定 LinkSync ID 并移入云端」脚本，自动重命名、移动并联动云端更新状态。

---

## 2. 已有待办（来自 HANDOFF.md）

- [ ] **离线 OCR**：在详情页增加手机本地离线 OCR（如 Google ML Kit 中文文字识别），作为 Gemini Vision 的快速备选。
- [x] **收藏状态多端同步**：App 端 `SyncApiClient.kt` / `LinkRepository.kt` 与网页端 `★` 收藏已全部打通 Google 表格 P 列双向同步。

---

## 3. 已完成

- [x] Room 数据库 v6（`imageUrl`、`isFavorite`）
- [x] 首页剪贴板一键同步、搜索、收藏夹、随机复盘、已传图徽章、新矢量图标
- [x] 详情页多图原图上传/预览/删除、自动保存开关、博主搜索复用、链接短按打开/长按复制
- [x] 抖音图文链接解析与设置页云端拉取/清空
- [x] Google Apps Script `doPost` 全接口与网页端视觉看板基础功能
