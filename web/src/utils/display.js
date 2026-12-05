const stageLabels = {
  news_truth_verification: '舆情真实性校验',
  event_analyze: '事件理解',
  transmission: '传导分析',
  final_report_packaging: '排查名单生成',
  save_data: '任务状态回收',
  final_report_and_save: '结果产出与落库',
  event_understanding: '事件理解',
  entity_resolution: '主体客户与关联企业定位',
  risk_propagation: '风险传导分析',
  risk_assessment: '风险定级',
  risk_rating: '风险定级',
  report_generation: '报告生成',
  identify_subject: '识别分析主体',
  relationship_review: '确认客户关系',
  analyze_risk: '分析风险',
  generate_report: '生成报告',
}
const relationLabels = {
  shareholder: '股东关系',
  subsidiary: '子公司',
  supplier: '供应商',
  customer: '客户',
  guarantor: '担保关系',
  affiliate: '关联方',
  ACTUAL_CONTROLLER: '实际控制',
  EQUITY_HOLDING: '股权持有',
  CONTROLS: '控制',
  HISTORICAL_EQUITY: '历史股权',
  SUPPLIER_TO: '供应商',
  SERVICE_PROVIDER_TO: '服务提供方',
  FUNDS_TO: '资金流向',
  FINANCES: '融资',
  CREDITOR_OF: '债权人',
  CONTRACTOR_TO: '承包商',
  INDUSTRY_PEER: '同行企业',
}
export function latestPublishedVersion(skill) {
  return skill.versions.find((version) => version.id === skill.latest_version_id)
    ?? [...skill.versions].reverse().find((version) => version.status === 'published')
    ?? skill.versions.at(-1)
    ?? null
}
export function formatTime(value) {
  if (!value) {
  return '—'
  }
    const normalized = /(?:Z|[+-]\d\d:\d\d)$/.test(value) ? value : `${value}Z`
    const date = new Date(normalized)
    if (Number.isNaN(date.getTime())) {
  return value
}
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit',
    hour12: false, timeZone: 'Asia/Shanghai',
  }).format(date)
}
export function percent(value) {
  return typeof value === 'number' ? `${Math.round(value * 100)}%` : '—'
}
export function stageLabel(value) {
  return value ? stageLabels[value] ?? value : '尚未开始'
}
export function relationLabel(value) {
  return relationLabels[value] ?? value
}
export function isLegacyMcpSnapshotError(value) {
  return Boolean(value?.includes('Unsupported MCP placeholder {python}'))
}
export function workflowErrorText(value) {
  if (isLegacyMcpSnapshotError(value)) {
    return '该历史任务固定了旧版 Python MCP 配置，无法在 Java 运行时继续。请使用当前配置新建任务。'
  }
  try {
    const parsed = JSON.parse(value)
    if (parsed.code === 'premature_completion') {
      return '工作流守卫阻止了提前结束。请检查当前阶段所需产物或人工审核是否已完成。'
    }
    if (typeof parsed.detail === 'string') {
return parsed.detail
}
    if (typeof parsed.message === 'string') {
return parsed.message
}
  } catch {
    // Plain-text runtime errors are expected too.
  }
  return value
}
export function latestStageResults(items) {
  const latest = new Map()
  for (const item of items) {
    latest.set(item.stageCode, item)
  }
  return [...latest.values()].sort((left, right) => left.sequenceNo - right.sequenceNo)
}
