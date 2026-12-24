# LinkSync 项目交接文档 (HANDOFF)

> 最后更新：2026-12-24  
> 工作区：`c:\Users\Enrique\.gemini\antigravity\scratch\LinkSync`

---

## 1. 项目整体架构

LinkSync 是一个打通 **「手机刷到 → 保存链接与截图 → 云端存储 → 视觉看板复盘」** 的个人工具链，由三部分组成：

1. **Android 客户端（Kotlin + Jetpack Compose + Room）**：负责抓取/粘贴链接、Gemini Vision 截图识别、原图上传、本地管理与同步。
2. **后端接口（Google Apps Script Web App）**：接收 App 请求，读写 Google 表格（第 1~15 列），并将图片存入 Google Drive 的 `LinkSync_Images` 文件夹。
3. **网页端视觉看板（`web/index.html`）**：纯静态单文件 HTML，部署于 Cloudflare Pages，通过 Apps Script `pullAll` 接口拉取数据，以暗色卡片墙形式展示封面图与详情。

---

## 2. 已完成功能

### 2.1 Android App 端
- **数据模型与本地数据库**（[LinkRecord.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/data/model/LinkRecord.kt)、[AppDatabase.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/data/local/AppDatabase.kt)）：
  - Room 数据库已升级至 **version 6**（含 `MIGRATION_1_2` 至 `MIGRATION_5_6`）。
  - 新增 `imageUrl`（逗号分隔的多图云端 URL）和 `isFavorite`（收藏状态）。
- **首页**（[HomeScreen.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/ui/HomeScreen.kt)）：
  - **一键读取剪贴板并同步**：输入框为空时点击「粘贴并同步」自动读取剪贴板内容并提交。
  - **本地搜索**：支持按标题、博主、标签、备注、平台或链接实时过滤。
  - **收藏夹**：每条记录支持星标收藏/取消，首页支持「收藏夹 (N)」筛选。
  - **随机复盘**：点击「随机复盘」随机打开一条记录的详情页。
  - **「已传图」标签**：绑定了云端图片的记录在列表卡片上显示蓝色「已传图」徽章。
  - **新应用图标**：蓝紫粉渐变背景 + 白色链接标志自适应矢量图标（[ic_launcher.xml](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml)）。
- **详情页**（[DetailScreen.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/ui/DetailScreen.kt)）：
  - **链接交互**：短按直接跳转浏览器/原 App 打开，长按复制链接到剪贴板。
  - **多图上传与云端拉取预览**：支持「粘贴截图」和「相册选择」，**原图尺寸**（JPEG 92% 质量）上传至 Google Drive；支持多图横向预览、App 内弹窗查看大图、单张删除（同步将 Google Drive 原文件移入回收站）。
  - **右上角「自动保存」开关**：开启后，上传图片、识别博主主页截图、识别完整标题截图完成后均自动保存并同步，无需等待。
  - **博主搜索复用**：在「博主名字」输入框打字时自动按博主名/账号 ID 过滤历史博主并弹出下拉列表。
  - **返回键处理**：系统返回键与左上角返回按钮均直接回到主页，无弹窗确认。
- **链接解析**（[LinkParser.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/util/LinkParser.kt)）：
  - 支持自动识别抖音 `【...的图文作品】` 为 `IMAGE_TEXT`，并从标题中清理该标记、提取作者名。
- **设置页**（[SettingsScreen.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/ui/SettingsScreen.kt)）：
  - 支持「从云端拉取全部记录」和「一键清空本地历史记录」（带二次确认）。
- **最新 APK 路径**：`app/build/outputs/apk/debug/app-debug.apk`（最近一次 `assembleDebug` 构建通过）。

### 2.2 Google Apps Script 端（`代码.gs`）
- `doPost(e)` 已支持：`uploadImage`（存入 `LinkSync_Images` 并返回 `https://lh3.googleusercontent.com/d/<ID>`）、`deleteImage`（`setTrashed(true)`）、`pullAll`（拉取全表记录）、`append`、`update`（含第 15 列 `imageUrl`）、`markDone`、`delete`。

### 2.3 网页端视觉看板（[web/index.html](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/web/index.html)）
- 纯静态单文件，可上传至 Cloudflare Pages 托管。
- 支持连接配置（`localStorage` 持久化）、关键词搜索、平台筛选、只看有图、随机复盘、多图切换详情弹窗。

---

## 3. 关键技术决策

1. **存储方案**：因涉及 NSFW 内容与零成本考量，图片缩略图/截图存放在用户自己的 Google Drive（`LinkSync_Images` 文件夹），表格第 15 列（O 列「主页截图」）存逗号分隔的图片 URL。
2. **排序一致性**：[LinkRepository.kt](file:///c:/Users/Enrique/.gemini/antigravity/scratch/LinkSync/app/src/main/java/com/linksync/app/data/LinkRepository.kt) 中 `updateAndSync` 移除了覆写 `createdAt` 的逻辑，确保修改或上传图片后记录保持原创建时间与原排序位置，与云端表格一致。
3. **无构建前端**：网页端采用单文件 HTML + 原生 JS，避免构建工具链复杂度，方便直接拖拽上传至 Cloudflare Pages。

---

## 4. 踩过的坑与解决方案

1. **Apps Script 返回 `<!DOCTYPE html>` 报错**：
   - 原因：新增 `DriveApp` 权限后未手动触发授权，且未用 `try/catch` 捕获异常。
   - 解决：在 `代码.gs` 中加入 `testDrive()` 调用 `DriveApp.createFolder("LinkSync_Images")` 并手动运行一次完成完整 Drive 授权；同时在 `uploadImage` / `deleteImage` 中包裹 `try/catch` 返回 JSON 错误。
2. **Cloudflare Pages 搜索框点击卡片变空白**：
   - 原因：Edge/Chrome 密码管理器将 Apps Script URL 自动填充进了 `#searchInput`，导致按 URL 过滤后匹配数为 0。
   - 解决：为 `#searchInput` 添加 `type="search"`、`autocomplete="new-password"` 及 `readonly onfocus="this.removeAttribute('readonly')"`。
3. **Google Drive 图片外链在网页端加载失败**：
   - 解决：所有 `<img>` 标签统一添加 `referrerpolicy="no-referrer"`。

---

## 5. 下一步待办 (TODO)

- [ ] 如需进一步提升识图速度，可在详情页增加手机本地离线 OCR（如 Google ML Kit 中文文字识别）作为 Gemini Vision 的快速备选。
- [ ] 如需多端同步收藏状态，可将 `isFavorite` 字段同步写入 Google 表格新增列（目前仅 App 端本地标注）。
