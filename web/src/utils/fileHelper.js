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
