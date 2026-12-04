import { latestStageResults } from './display'

export function resultText(item, keys) {
  for (const key of keys) {
    const value = item?.[key]
    if (['string', 'number'].includes(typeof value) && String(value).trim()) return String(value)
  }
  return ''
}

export function taskReport(task) {
  const stage = latestStageResults(task?.stage_results ?? []).find(item => item.stage_code === 'report_generation')
  return resultText(stage, ['content_markdown']) || resultText(task, ['output_text'])
}

// An explicitly empty latest list is a result; never revive an older list in its place.
export function taskScreeningSource(task) {
  for (const stage of latestStageResults(task?.stage_results ?? []).reverse()) {
    const data = stage.data_json
    if (!data || typeof data !== 'object') continue
    for (const key of ['screening_results', 'risk_assessments', 'risk_list', 'ratings', 'customers']) {
      if (Array.isArray(data[key])) {
        const rows = data[key].filter(row => row && typeof row === 'object' && resultText(row, ['customer_name', 'entity_name', 'name']))
        return { stage, rows }
      }
    }
  }
  return null
}
