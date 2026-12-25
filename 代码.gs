// LinkSync Google Apps Script 后端（支持 1~17 列 + 自动扫描关联云端视频）
// 使用前请检查 CONFIG 中的 SHEET_NAME、TOKEN、IMAGE_FOLDER_NAME、VIDEO_FOLDER_NAME

const CONFIG = {
  SHEET_NAME: "链接队列",
  TOKEN: "REPLACE_WITH_YOUR_NEW_TOKEN", // ← 改成你自己的新 Token（不要提交到公开仓库）
  IMAGE_FOLDER_NAME: "LinkSync_Images",
  VIDEO_FOLDER_NAME: "SUBIR"
};

function jsonResponse(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}

function getSheet() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const sheet = ss.getSheetByName(CONFIG.SHEET_NAME);
  if (!sheet) throw new Error("找不到工作表: " + CONFIG.SHEET_NAME);
  return sheet;
}

function getOrCreateFolder(name) {
  const iter = DriveApp.getFoldersByName(name);
  if (iter.hasNext()) return iter.next();
  return DriveApp.createFolder(name);
}

// 第一次新增 Drive 权限时可手动运行一次此函数完成授权
function testDrive() {
  const imgFolder = getOrCreateFolder(CONFIG.IMAGE_FOLDER_NAME);
  const vidFolder = getOrCreateFolder(CONFIG.VIDEO_FOLDER_NAME);
  Logger.log("图片文件夹: " + imgFolder.getUrl());
  Logger.log("视频文件夹: " + vidFolder.getUrl());
}

function doPost(e) {
  try {
    const body = JSON.parse(e.postData.contents || "{}");
    if (body.token !== CONFIG.TOKEN) {
      return jsonResponse({ ok: false, error: "Token 错误" });
    }

    const action = body.action;
    if (action === "pullAll") return handlePullAll();
    if (action === "append") return handleAppend(body);
    if (action === "update") return handleUpdate(body);
    if (action === "markDone") return handleMarkDone(body);
    if (action === "delete") return handleDelete(body);
    if (action === "uploadImage") return handleUploadImage(body);
    if (action === "deleteImage") return handleDeleteImage(body);
    if (action === "scanVideos") return handleScanVideos();

    return jsonResponse({ ok: false, error: "未知 action: " + action });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  }
}

function handlePullAll() {
  const sheet = getSheet();
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return jsonResponse({ ok: true, items: [] });

  const tz = sheet.getParent().getSpreadsheetTimeZone() || "GMT-03:00";
  const values = sheet.getRange(2, 1, lastRow - 1, 17).getValues();
  const items = values.map(r => {
    let ts = r[1];
    if (ts instanceof Date) {
      ts = Utilities.formatDate(ts, tz, "yyyy-MM-dd HH:mm:ss");
    } else {
      ts = String(ts || "");
    }
    return {
      id: String(r[0] || ""),
      timestamp: ts,
      platform: String(r[2] || ""),
      url: String(r[3] || ""),
      title: String(r[4] || ""),
      author: String(r[5] || ""),
      accountId: String(r[6] || ""),
      fansCount: String(r[7] || ""),
      worksCount: String(r[8] || ""),
      ipLocation: String(r[9] || ""),
      bio: String(r[10] || ""),
      tags: String(r[11] || ""),
      note: String(r[12] || ""),
      status: String(r[13] || ""),
      imageUrl: String(r[14] || ""),
      isFavorite: String(r[15] || ""),
      videoUrl: String(r[16] || "")
    };
  }).filter(it => it.id || it.url);

  return jsonResponse({ ok: true, items });
}

function handleAppend(body) {
  const sheet = getSheet();
  const row = [
    body.id || Utilities.getUuid(),
    body.timestamp || new Date().toISOString().replace("T", " ").slice(0, 19),
    body.platform || "",
    body.url || "",
    body.title || "",
    body.author || "",
    body.accountId || "",
    body.fansCount || "",
    body.worksCount || "",
    body.ipLocation || "",
    body.bio || "",
    body.tags || "",
    body.note || "",
    body.status || "待下载",
    body.imageUrl || "",
    body.isFavorite ? "true" : "",
    body.videoUrl || ""
  ];
  sheet.appendRow(row);
  return jsonResponse({ ok: true, id: row[0] });
}

function handleUpdate(body) {
  const sheet = getSheet();
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return jsonResponse({ ok: false, error: "表格为空" });

  const ids = sheet.getRange(2, 1, lastRow - 1, 1).getValues();
  let targetRow = -1;
  for (let i = 0; i < ids.length; i++) {
    if (String(ids[i][0]) === String(body.id)) {
      targetRow = i + 2;
      break;
    }
  }
  if (targetRow === -1) return jsonResponse({ ok: false, error: "未找到 ID: " + body.id });

  const current = sheet.getRange(targetRow, 1, 1, 17).getValues()[0];
  const updated = [
    current[0],
    current[1], // 保留原收集时间，确保排序一致
    body.platform !== undefined ? body.platform : current[2],
    body.url !== undefined ? body.url : current[3],
    body.title !== undefined ? body.title : current[4],
    body.author !== undefined ? body.author : current[5],
    body.accountId !== undefined ? body.accountId : current[6],
    body.fansCount !== undefined ? body.fansCount : current[7],
    body.worksCount !== undefined ? body.worksCount : current[8],
    body.ipLocation !== undefined ? body.ipLocation : current[9],
    body.bio !== undefined ? body.bio : current[10],
    body.tags !== undefined ? body.tags : current[11],
    body.note !== undefined ? body.note : current[12],
    body.status !== undefined ? body.status : current[13],
    body.imageUrl !== undefined ? body.imageUrl : current[14],
    body.isFavorite !== undefined ? (body.isFavorite ? "true" : "") : current[15],
    body.videoUrl !== undefined ? body.videoUrl : current[16]
  ];
  sheet.getRange(targetRow, 1, 1, 17).setValues([updated]);
  return jsonResponse({ ok: true, id: current[0] });
}

function handleMarkDone(body) {
  body.status = body.status || "已下载";
  return handleUpdate(body);
}

function handleDelete(body) {
  const sheet = getSheet();
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return jsonResponse({ ok: false, error: "表格为空" });

  const ids = sheet.getRange(2, 1, lastRow - 1, 1).getValues();
  for (let i = 0; i < ids.length; i++) {
    if (String(ids[i][0]) === String(body.id)) {
      sheet.deleteRow(i + 2);
      return jsonResponse({ ok: true });
    }
  }
  return jsonResponse({ ok: false, error: "未找到 ID" });
}

function handleUploadImage(body) {
  try {
    const folder = getOrCreateFolder(CONFIG.IMAGE_FOLDER_NAME);
    const bytes = Utilities.base64Decode(body.base64);
    const blob = Utilities.newBlob(bytes, body.mimeType || "image/jpeg", body.fileName || ("img_" + Date.now() + ".jpg"));
    const file = folder.createFile(blob);
    file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
    const url = "https://lh3.googleusercontent.com/d/" + file.getId();
    return jsonResponse({ ok: true, url, fileId: file.getId() });
  } catch (err) {
    return jsonResponse({ ok: false, error: "上传图片失败: " + err });
  }
}

function handleDeleteImage(body) {
  try {
    const m = String(body.url || "").match(/\/d\/([a-zA-Z0-9_-]+)/);
    const fileId = body.fileId || (m ? m[1] : "");
    if (!fileId) return jsonResponse({ ok: false, error: "缺少 fileId" });
    DriveApp.getFileById(fileId).setTrashed(true);
    return jsonResponse({ ok: true });
  } catch (err) {
    return jsonResponse({ ok: false, error: "删除图片失败: " + err });
  }
}

// 遍历云端视频文件夹，按文件名包含的记录 ID 自动匹配写入 Q 列，并更新状态为「已下载」
function handleScanVideos() {
  try {
    const folder = getOrCreateFolder(CONFIG.VIDEO_FOLDER_NAME);
    const sheet = getSheet();
    const lastRow = sheet.getLastRow();
    if (lastRow <= 1) return jsonResponse({ ok: true, scanned: 0, matched: 0 });

    const rows = sheet.getRange(2, 1, lastRow - 1, 17).getValues();
    const files = folder.getFiles();
    let scanned = 0;
    let matched = 0;

    const matchedMap = {}; // rowIndex -> [fileUrl, ...]
    while (files.hasNext()) {
      const f = files.next();
      if (f.isTrashed()) continue;
      scanned++;
      const name = f.getName();
      const fileUrl = "https://drive.google.com/file/d/" + f.getId() + "/view";

      for (let i = 0; i < rows.length; i++) {
        const id = String(rows[i][0] || "").trim();
        if (!id) continue;
        // 支持完整 ID 或前 8 位短 ID 匹配，允许同一 ID 绑定多个视频
        const shortId = id.slice(0, 8);
        if (name.includes(id) || (shortId.length >= 8 && name.includes(shortId))) {
          if (!matchedMap[i]) matchedMap[i] = [];
          if (!matchedMap[i].includes(fileUrl)) {
            matchedMap[i].push(fileUrl);
          }
          break;
        }
      }
    }

    Object.keys(matchedMap).forEach(k => {
      const i = Number(k);
      const joined = matchedMap[i].join(",");
      if (String(rows[i][16] || "") !== joined || String(rows[i][13] || "") !== "已归档") {
        sheet.getRange(i + 2, 17).setValue(joined); // Q 列：云端视频（逗号分隔多视频）
        sheet.getRange(i + 2, 14).setValue("已归档"); // N 列：状态
        matched += matchedMap[i].length;
      }
    });

    return jsonResponse({ ok: true, scanned, matched, folderName: CONFIG.VIDEO_FOLDER_NAME });
  } catch (err) {
    return jsonResponse({ ok: false, error: "扫描视频失败: " + err });
  }
}
