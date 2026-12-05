import { latestStageResults } from './display'

export function resultText(item, keys) {
  for (const key of keys) {
    const value = item?.[key]
    if (['string', 'number'].includes(typeof value) && String(value).trim()) {
      return String(value)
    }
  }
  return ''
}

export function taskReport(task) {
  const stages = latestStageResults(task?.stageResults ?? [])
  const stage =
    stages.find(item => ['final_report_and_save', 'report_generation'].includes(item.stageCode)) ||
    stages[stages.length - 1]
  return resultText(stage, ['contentMarkdown']) || resultText(task, ['outputText', 'output_text'])
}

// An explicitly empty latest list is a result; never revive an older list in its place.
export function taskScreeningSource(task) {
  for (const stage of latestStageResults(task?.stageResults ?? []).reverse()) {
    const data = stage.dataJson
    if (!data || typeof data !== 'object') {
      continue
    }
    for (const key of ['screening_results', 'risk_assessments', 'risk_list', 'ratings', 'customers','customer_list']) {
      if (Array.isArray(data[key])) {
        const rows = data[key].filter(row => row && typeof row === 'object' && resultText(row, ['customer_name', 'entity_name', 'name','custName']))
        return { stage, rows }
      }
    }
  }
  return null
}

export function taskScreeningGetId(task) {
  if (!task?.stageResults) {
    return null;
  }
  
  for (let i = task.stageResults.length - 1; i >= 0; i--) {
    const uid = task.stageResults[i]?.dataJson?.uid;
    if (uid) {
      return uid;
    }
  }

  return null;
}