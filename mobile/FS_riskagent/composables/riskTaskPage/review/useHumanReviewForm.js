import { computed, ref, watch } from 'vue';
import { percent } from '@/pages/FS_riskagent/utils/display';
import {
  buildReviewResponse,
  candidateKey,
  customerCode,
  customerName,
  isBlockedReview,
  parseRelationshipReview,
  reviewIssues,
  reviewText,
} from '@/pages/FS_riskagent/utils/review';

/**
 * 人工确认表单状态与编辑逻辑（单一职责）：
 * - 解析关系审核载荷（主体/关联企业/关系路径/证据缺口/工具阻塞）
 * - 管理结构化编辑与 JSON 高级编辑切换、勾选/增删改、校验与响应载荷构造
 */
export function useHumanReviewForm(props, emit) {
  const interaction = computed(() => props.task?.pendingInteraction || null);
  const mode = ref('structured');
  const advanced = ref(false);
  const data = ref(null);
  const excluded = ref(new Set());
  const selectedSubjectIndex = ref(0);
  const comment = ref('');
  const jsonText = ref('');
  const error = ref('');
  const modified = ref(false);

  const blocked = computed(() =>
    interaction.value ? isBlockedReview(interaction.value.requestJson) : false
  );

  const payload = computed(() => {
    const req = interaction.value?.requestJson || {};
    const raw = req.data;
    return raw && typeof raw === 'object' && !Array.isArray(raw) ? raw : req;
  });

  const targetSearch = computed(() => {
    const value = payload.value?.target_institution_search;
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {};
  });

  const issues = computed(() =>
    interaction.value
      ? reviewIssues(interaction.value.requestJson)
      : { failures: [], gaps: [] }
  );
  const toolErrors = computed(() => issues.value.failures);
  const dataGaps = computed(() => issues.value.gaps);

  const includedCompanyCount = computed(() => {
    if (!data.value?.companies) return 0;
    return data.value.companies.filter(
      (item, idx) => !excluded.value.has(candidateKey(item, idx))
    ).length;
  });

  watch(
    () => interaction.value?.id,
    (id) => {
      if (!id || !interaction.value) return;
      data.value = parseRelationshipReview(interaction.value.requestJson);
      excluded.value = new Set();
      selectedSubjectIndex.value = 0;
      comment.value = '';
      jsonText.value = JSON.stringify(payload.value, null, 2);
      error.value = '';
      modified.value = false;
      advanced.value = false;
      mode.value = data.value ? 'structured' : 'json';
    },
    { immediate: true }
  );

  const companyConfidence = (item) => {
    const code = customerCode(item);
    const name = customerName(item);
    const relation = data.value?.relations?.find(
      (v) =>
        (code && v.target_customer_code === code) ||
        (name && v.target_customer_name === name)
    );
    return relation ? percent(relation.confidence) : '';
  };

  const selectSubject = (index) => {
    selectedSubjectIndex.value = index;
    modified.value = true;
  };

  const includeAllCompanies = () => {
    excluded.value = new Set();
    modified.value = true;
  };

  const toggleCompany = (item, index) => {
    const key = candidateKey(item, index);
    const next = new Set(excluded.value);
    if (next.has(key)) next.delete(key);
    else next.add(key);
    excluded.value = next;
    modified.value = true;
  };

  const update = (item, key, value) => {
    const index = data.value?.companies?.indexOf(item) ?? -1;
    const oldKey = index >= 0 ? candidateKey(item, index) : '';
    item[key] = value;
    if (index >= 0 && excluded.value.has(oldKey)) {
      const next = new Set(excluded.value);
      next.delete(oldKey);
      next.add(candidateKey(item, index));
      excluded.value = next;
    }
    modified.value = true;
  };

  const add = (kind) => {
    if (!data.value) return;
    if (kind === 'subject') {
      data.value.subjects.push({ customer_name: '', customer_code: '' });
    } else if (kind === 'company') {
      data.value.companies.push({ customer_name: '', customer_code: '' });
    } else if (kind === 'relation') {
      data.value.relations.push({
        source_customer_name: '',
        target_customer_name: '',
        relation_type: '',
      });
    }
    modified.value = true;
  };

  const remove = (collection, index) => {
    const item = collection[index];
    if (collection === data.value?.companies && item) {
      excluded.value.delete(candidateKey(item, index));
    }
    collection.splice(index, 1);
    if (collection === data.value?.subjects) {
      if (index < selectedSubjectIndex.value) {
        selectedSubjectIndex.value -= 1;
      } else if (selectedSubjectIndex.value >= collection.length) {
        selectedSubjectIndex.value = Math.max(0, collection.length - 1);
      }
    }
    modified.value = true;
  };

  const switchMode = (nextMode) => {
    error.value = '';
    if (nextMode === mode.value) return;
    if (nextMode === 'json' && data.value) {
      jsonText.value = JSON.stringify(
        {
          ...data.value.payload,
          subject_candidates: data.value.subjects,
          related_companies: data.value.companies,
          relation_candidates: data.value.relations,
          relation_paths: data.value.paths,
        },
        null,
        2
      );
      mode.value = 'json';
      return;
    }
    try {
      const parsed = JSON.parse(jsonText.value);
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        throw new Error();
      }
      const nextData = parseRelationshipReview(parsed);
      if (!nextData) throw new Error();
      data.value = nextData;
      modified.value = true;
      mode.value = 'structured';
    } catch {
      error.value = 'JSON 内容无法转换为结构化关系审核数据';
    }
  };

  const submit = (action) => {
    if (props.submitting || !props.task) return;
    error.value = '';
    if (comment.value.trim().length > 2000) {
      error.value = '审核意见不能超过 2000 个字符';
      return;
    }
    if (action === 'retry') {
      emit('submit', {
        task: props.task,
        response: { schema_version: 1, action, comment: comment.value },
      });
      return;
    }
    try {
      let review = data.value;
      if (mode.value === 'json' || !review) {
        const parsed = JSON.parse(jsonText.value);
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
          throw new Error('高级编辑内容必须是合法 JSON 对象');
        }
        review = parseRelationshipReview(parsed);
        if (!review) {
          throw new Error('JSON 内容无法转换为结构化关系审核数据');
        }
      }
      const effectiveAction =
        action === 'confirmed' && (modified.value || mode.value === 'json')
          ? 'amended'
          : action;
      const keys =
        action === 'excluded'
          ? new Set(review.companies.map((item, idx) => candidateKey(item, idx)))
          : excluded.value;
      const responsePayload = buildReviewResponse(
        review,
        keys,
        selectedSubjectIndex.value,
        effectiveAction,
        comment.value
      );
      emit('submit', { task: props.task, response: responsePayload });
    } catch (reason) {
      error.value =
        reason instanceof SyntaxError
          ? '高级编辑内容必须是合法 JSON 对象'
          : reason.message;
    }
  };

  return {
    interaction,
    mode,
    advanced,
    data,
    excluded,
    selectedSubjectIndex,
    comment,
    jsonText,
    error,
    blocked,
    payload,
    targetSearch,
    toolErrors,
    dataGaps,
    includedCompanyCount,
    candidateKey,
    customerCode,
    customerName,
    reviewText,
    companyConfidence,
    selectSubject,
    includeAllCompanies,
    toggleCompany,
    update,
    add,
    remove,
    switchMode,
    submit,
  };
}
