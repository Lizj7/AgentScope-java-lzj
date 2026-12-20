/**
 * 格式化文件大小（B / KB / MB）
 * @param {number} bytes 文件字节数
 * @returns {string} 格式化后的大小字符串
 */
export function formatFileSize(bytes) {
  if (!bytes || bytes <= 0) {
    return ''
  }
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`
}

/**
 * 根据文件名/类别返回文件类型标签和样式类名
 * @param {Object} file 文件对象（含 fileName、category 字段）
 * @returns {{ text: string, cls: string }} 标签文本与样式类名
 */
export function fileBadge(file) {
  const name = (file?.fileName || '').toLowerCase()
  if (file?.category === 'SUPERVISOR_DOC') {
    return { text: '汇总', cls: 'is-sup' }
  }
  if (name.endsWith('.pdf')) {
    return { text: 'PDF', cls: 'is-pdf' }
  }
  if (name.endsWith('.md')) {
    return { text: 'MD', cls: 'is-md' }
  }
  if (name.endsWith('.png') || name.endsWith('.jpg') || name.endsWith('.jpeg')) {
    return { text: '图片', cls: 'is-img' }
  }
  if (name.endsWith('.xlsx') || name.endsWith('.xls')) {
    return { text: 'Excel', cls: 'is-excel' }
  }
  if (name.endsWith('.json') || name.endsWith('.csv')) {
    return { text: '数据', cls: 'is-data' }
  }
  return { text: '文本', cls: 'is-txt' }
}

/** 邮件发送时默认勾选的产物扩展名（报告 PDF 与名单 Excel，不含过程 Markdown） */
export const DEFAULT_MAIL_FILE_EXTS = ['.pdf', '.xlsx', '.xls']

/**
 * 生成工作区产物在邮件多选中的唯一标识（优先使用 target，避免多任务同名文件冲突）
 * @param {Object} file 文件对象
 * @returns {string}
 */
export function getMailFileKey(file) {
  return file?.target || file?.fileName || ''
}

/**
 * 判断文件是否属于邮件默认勾选范围（.pdf / .xlsx / .xls，忽略大小写）
 * @param {Object} file 文件对象
 * @returns {boolean}
 */
export function isDefaultMailFile(file) {
  const name = (file?.fileName || '').trim().toLowerCase()
  return DEFAULT_MAIL_FILE_EXTS.some((ext) => name.endsWith(ext))
}

/**
 * 从可选产物列表中筛选邮件默认勾选文件：
 * - 精准勾选排查报告 PDF 与排查名单 Excel，排除 .md 等其他文件
 * - 按 target（或 fileName）去重并保持原顺序
 * - 若不存在 PDF / Excel，则安全返回空数组（对齐手机端 SendMailDrawer 兜底逻辑）
 * @param {Array} files 可选工作区产物列表
 * @returns {Array}
 */
export function selectDefaultMailFiles(files) {
  if (!Array.isArray(files) || !files.length) {
    return []
  }
  const seen = new Set()
  const result = []
  for (const file of files) {
    const key = getMailFileKey(file)
    if (key && isDefaultMailFile(file) && !seen.has(key)) {
      seen.add(key)
      result.push(file)
    }
  }
  return result
}

/**
 * 将多选产物组装为 sendPdfReportMail 接口所需的多附件字段（兼容旧版单文件 fileName）
 * @param {Array} selectedFiles 已选文件列表
 * @param {string} fallbackSessionId 默认任务 sessionId
 * @returns {{ sessionId: string, fileName: string, fileNames: string[], files: Array }}
 */
export function buildMailAttachmentPayload(selectedFiles, fallbackSessionId = '') {
  const seen = new Set()
  const files = []
  for (const file of Array.isArray(selectedFiles) ? selectedFiles : []) {
    if (!file) {
      continue
    }
    const target = (file.target || '').trim()
    const fileName = file.fileName || ''
    const sessionId = file.sessionId || fallbackSessionId || ''
    const dedupeKey = target || `${sessionId}::${fileName}`
    if ((!target && !fileName) || seen.has(dedupeKey)) {
      continue
    }
    seen.add(dedupeKey)
    files.push({
      target,
      sessionId,
      fileName,
    })
  }
  const firstFile = files[0]
  return {
    sessionId: firstFile?.sessionId || fallbackSessionId || '',
    fileName: firstFile?.fileName || '',
    fileNames: files.map((item) => item.fileName).filter(Boolean),
    files,
  }
}
