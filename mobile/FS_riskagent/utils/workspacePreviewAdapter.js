/**
 * 移动端工作区产物 Base64 预览适配层
 *
 * 统一从后端 `/api/v1/conversations/{id}/workspace/file/mobile` 获取
 * `{ target, fileName, mediaType, sizeBytes, base64, dataUrl, textContent }`。
 * 后续接入内网文档中台文件预览接口时，只需实现下方 `openWithExternalDocPreview` 钩子即可无缝切换。
 */

/**
 * 按文件名与 MIME 类型分类前端预览形态
 * @param {string} fileName
 * @param {string} mediaType
 * @returns {'pdf' | 'image' | 'markdown' | 'text' | 'binary'}
 */
export function classifyPreviewKind(fileName = '', mediaType = '') {
  const lowerName = String(fileName).toLowerCase();
  const ct = String(mediaType).toLowerCase();
  if (lowerName.endsWith('.pdf') || ct.includes('pdf')) {
    return 'pdf';
  }
  if (
    lowerName.endsWith('.png') ||
    lowerName.endsWith('.jpg') ||
    lowerName.endsWith('.jpeg') ||
    lowerName.endsWith('.gif') ||
    lowerName.endsWith('.webp') ||
    ct.startsWith('image/')
  ) {
    return 'image';
  }
  if (lowerName.endsWith('.md') || ct.includes('markdown')) {
    return 'markdown';
  }
  if (
    lowerName.endsWith('.txt') ||
    lowerName.endsWith('.json') ||
    lowerName.endsWith('.csv') ||
    lowerName.endsWith('.log') ||
    lowerName.endsWith('.xml') ||
    lowerName.endsWith('.yaml') ||
    lowerName.endsWith('.yml') ||
    ct.startsWith('text/') ||
    ct.includes('json')
  ) {
    return 'text';
  }
  return 'binary';
}

/**
 * 将 Base64 字符串解码为 UTF-8 文本（后端未返回 textContent 时的兜底解码）
 * @param {string} base64
 * @returns {string}
 */
export function decodeBase64Utf8(base64 = '') {
  if (!base64) return '';
  try {
    const binary = window.atob(base64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    return new TextDecoder('utf-8').decode(bytes);
  } catch (err) {
    console.warn('Base64 UTF-8 解码失败:', err);
    return '';
  }
}

/**
 * 将 Base64 字符串转为临时 Blob URL（使用后请调用 URL.revokeObjectURL 释放）
 * @param {string} base64
 * @param {string} mediaType
 * @returns {string}
 */
export function base64ToBlobUrl(base64 = '', mediaType = 'application/octet-stream') {
  if (!base64) return '';
  try {
    const binary = window.atob(base64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    const blob = new Blob([bytes], { type: mediaType || 'application/octet-stream' });
    return URL.createObjectURL(blob);
  } catch (err) {
    console.warn('Base64 转 Blob URL 失败:', err);
    return '';
  }
}

/**
 * 预留内网文档中台文件预览钩子
 *
 * 接入方式示例：
 *   1. 对接文档中台上传/临时预览接口，提交 `{ fileName, mediaType, base64 }` 获取文档中台预览链接；
 *   2. 或调用宿主容器 JSAPI 打开文档中台预览页；
 *   3. 接管成功后返回 `true` 跳过内置弹层预览；未接入时默认返回 `false` 走内置预览。
 *
 * @param {Object} payload
 * @param {string} payload.conversationId
 * @param {string} payload.target
 * @param {string} payload.fileName
 * @param {string} payload.mediaType
 * @param {string} payload.base64
 * @param {string} payload.dataUrl
 * @returns {Promise<boolean>}
 */
export async function openWithExternalDocPreview(payload) {
  // 默认未接入文档中台，由内置移动端预览弹层展示
  if (typeof window !== 'undefined' && typeof window.__RISK_AGENT_DOC_PREVIEW__ === 'function') {
    const handled = await window.__RISK_AGENT_DOC_PREVIEW__(payload);
    return Boolean(handled);
  }
  return false;
}
