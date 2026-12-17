<script setup>
import { ref, computed, watch } from 'vue';
import MarkdownContent from '../common/MarkdownContent.vue'
import UiIcon from '../common/UiIcon.vue'
import { resultText as text, taskReport, taskScreeningSource, taskScreeningGetId } from '@/utils/task-results'
import { agentListReports as listReport } from "@/apis/agent";
import { isSimulatedPayload } from '@/utils/review'
const props = defineProps({ task: { type: Object, required: true }, mode: { type: String, required: true } })
const report = computed(() => taskReport(props.task))
const reportData = ref('');
const isLoading = ref(false);
const listSourceId = computed(() => taskScreeningGetId(props.task));
const listSource = computed(() => taskScreeningSource(props.task))
const risk = row => {
  const value = text(row, ['risk_level', 'risk_grade', 'level', 'rating'])
  return ({ low: ['low', '低风险'], medium: ['medium', '中风险'], high: ['high', '高风险'], '低风险': ['low', value], '中风险': ['medium', value], '高风险': ['high', value] })[value.toLowerCase()] || ['unknown', value || '未定级']
}
const lines = value => Array.isArray(value) ? value.filter(item => typeof item === 'string') : typeof value === 'string' ? [value] : []
const simulated = computed(() => isSimulatedPayload(listSource.value?.stage.data_json ?? {}))
const assessmentDate = row => text(row, ['warning_date', 'assessment_date']) || text(listSource.value?.stage.data_json ?? {}, ['as_of_date', 'primary_date']) || '未提供'

/** 组装报告展示 Markdown：顶部拼入「一、排查摘要」，正文衔接「二、分析总结」（兼顾历史报告防重复）。 */
const composeReportMarkdown = (record) => {
    if (!record) {
return '';
}
    const summary = typeof record.reportSummary === 'string' ? record.reportSummary.trim() : '';
    const markdown = typeof record.reportMarkdown === 'string' ? record.reportMarkdown.trim() : '';
    if (!summary && !markdown) {
return '';
}
    if (markdown && /(?:^|\n)\s*#{1,6}\s*一、排查摘要/.test(markdown)) {
        return markdown;
    }
    const sections = [];
    if (summary) {
        sections.push(`## 一、排查摘要\n\n${summary}`);
    }
    if (markdown) {
        const hasAnalysisHeading = /(?:^|\n)\s*#{1,6}\s*二、分析总结/.test(markdown);
        sections.push(hasAnalysisHeading ? markdown : `## 二、分析总结\n\n${markdown}`);
    }
    return sections.join('\n\n');
};

const fetchReportList = async () => {
    const uid = listSourceId.value;
    if (!uid) {
        reportData.value = '';
        console.warn('任务 ID 不存在');
        return;
    }

    isLoading.value = true;
    
    try {
        const res = await listReport({uid});
        const rawList = res.result || [];
        reportData.value = composeReportMarkdown(rawList[0]);
    } catch (error) {
        console.error('获取报告失败:', error);
    } finally {
        isLoading.value = false;
    }
};

watch(listSourceId, () => {
  fetchReportList()
}, { immediate: true })
</script>

<template>
  <section v-if="mode === 'report'" class="task-report-view" aria-label="分析报告">
    <MarkdownContent v-if="reportData" :content="reportData" />
    <div v-else class="empty"><UiIcon name="report" /><p>分析报告尚未生成，完成后将在这里展示。</p></div>
  </section>
  <section v-else class="task-screening-view" aria-label="排查名单">
    <header class="screening-heading"><h2>{{ task.title || '任务' }} · 排查名单</h2><p>{{ listSource ? `来源：${listSource.stage.stage_name || listSource.stage.stage_code}` : '根据已保存的阶段产物展示排查结果' }}</p></header>
    <div v-if="simulated" class="simulation-banner">演示模拟数据：以下关系、风险与金额仅用于功能演示，不代表真实业务结论。</div>
    <p v-if="listSource && text(listSource.stage.data_json, ['confidence_note', 'evidence_notice', 'evidence_boundary'])" class="screening-evidence-note">{{ text(listSource.stage.data_json, ['confidence_note', 'evidence_notice', 'evidence_boundary']) }}</p>
    <details v-if="listSource?.stage.data_json.data_gaps?.length" class="evidence-gap"><summary>本阶段存在证据缺口（{{ listSource.stage.data_json.data_gaps.length }} 项）</summary><ul><li v-for="(gap, index) in listSource.stage.data_json.data_gaps" :key="index">{{ typeof gap === 'string' ? gap : text(gap || {}, ['message', 'reason', 'code']) }}</li></ul></details>
    <div v-if="listSource?.rows.length" class="screening-grid">
      <article v-for="(row, index) in listSource.rows" :key="index" class="screening-card" :class="risk(row)[0]">
        <header><UiIcon name="building" /><strong>{{ text(row, ['customer_name', 'entity_name', 'name']) }}</strong><span class="risk-label">{{ risk(row)[1] }}</span></header>
        <div class="screening-card-body">
          <p v-if="row.human_excluded === true || row.excluded_by_human === true" class="screening-excluded-note">该企业已由人工排除，以下为已保存的评估记录。</p>
          <dl><div><dt>行业</dt><dd>{{ text(row, ['industry', 'industry_name']) || '未提供' }}</dd></div><div><dt>编码</dt><dd>{{ text(row, ['customer_code', 'entity_code', 'code']) || '未提供' }}</dd></div><div><dt>敞口金额</dt><dd class="exposure-value">{{ text(row, ['exposure_amount', 'total_exposure']) || '未提供' }} {{ text(row, ['currency']) }}</dd></div><div><dt>{{ row.warning_date ? '预警日期' : row.assessment_date ? '评估日期' : '业务日期' }}</dt><dd>{{ assessmentDate(row) }}</dd></div></dl>
          <section><h4><UiIcon name="spark" />命中原因</h4><div class="screening-reasons"><span v-for="(reason, i) in lines(row.risk_reasons || row.reasons || row.reason)" :key="i">{{ reason }}</span><p v-if="!lines(row.risk_reasons || row.reasons || row.reason).length">未提供命中原因</p></div></section>
          <section><h4><UiIcon name="report" />建议措施</h4><ul v-if="lines(row.recommendations).length"><li v-for="(item, i) in lines(row.recommendations)" :key="i">{{ item }}</li></ul><p v-else>未提供建议措施</p></section>
          <p v-if="text(row, ['exposure_note', 'note'])" class="screening-evidence-note">{{ text(row, ['exposure_note', 'note']) }}</p>
        </div>
      </article>
    </div>
    <div v-else class="empty"><UiIcon name="building" /><p>{{ listSource ? '当前阶段排查名单为空。' : '当前阶段产物未提供结构化排查名单，请查看执行阶段或分析报告。' }}</p></div>
    <details v-if="listSource" class="screening-source"><summary>查看原始阶段数据</summary><pre>{{ JSON.stringify(listSource.stage.data_json, null, 2) }}</pre></details>
  </section>
</template>
