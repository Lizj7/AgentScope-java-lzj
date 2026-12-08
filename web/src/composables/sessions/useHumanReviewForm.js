import { computed, ref, watch } from 'vue'
import { percent } from '@/utils/display'
import {
  buildReviewResponse,
  candidateKey,
  customerCode,
  customerName,
  isBlockedReview,
  parseRelationshipReview,
  reviewIssues,
  reviewText
} from '@/utils/review'

/**
 * PC 端人工关系审核表单状态与提交逻辑（单一职责）：
 * - 解析审核请求载荷（主体/关联企业/关系明细/证据缺口/工具阻塞）
 * - 管理结构化编辑与 JSON 高级编辑切换、增删改及提交载荷构造
 */
export function useHumanReviewForm(props, emit) {
  const mode = ref('structured')
  const advanced = ref(false)
  const data = ref(null)
  const excluded = ref(new Set())
  const selectedSubjectIndex = ref(0)
  const comment = ref('')
  const jsonText = ref('')
  const error = ref('')
  const modified = ref(false)

  const blocked = computed(() => isBlockedReview(props.interaction.requestJson))
  const payload = computed(() => {
    const raw = props.interaction.requestJson.data
    return raw && typeof raw === 'object' && !Array.isArray(raw)
      ? raw
      : props.interaction.requestJson
  })
  const targetSearch = computed(() => {
    const value = payload.value.target_institution_search
    return value && typeof value === 'object' && !Array.isArray(value) ? value : {}
  })
  const issues = computed(() => reviewIssues(props.interaction.requestJson))
  const toolErrors = computed(() => issues.value.failures)
  const dataGaps = computed(() => issues.value.gaps)

  function submit(action) {
    if (props.busy) {
      return
    }
    error.value = ''
    if (comment.value.trim().length > 2000) {
      error.value = '审核意见不能超过 2000 个字符'
      return
    }
    if (action === 'retry') {
      emit('submit', { schema_version: 1, action, comment: comment.value })
      return
    }
    try {
      let review = data.value
      if (mode.value === 'json' || !review) {
        const parsed = JSON.parse(jsonText.value)
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
          throw new Error('高级编辑内容必须是合法 JSON 对象')
        }
        review = parseRelationshipReview(parsed)
        if (!review) {
          throw new Error('JSON 内容无法转换为结构化关系审核数据')
        }
      }
      const effectiveAction =
        action === 'confirmed' && (modified.value || mode.value === 'json')
          ? 'amended'
          : action
      const keys =
        action === 'excluded'
          ? new Set(review.companies.map((item, index) => candidateKey(item, index)))
          : excluded.value
      emit(
        'submit',
        buildReviewResponse(
          review,
          keys,
          selectedSubjectIndex.value,
          effectiveAction,
          comment.value
        )
      )
    } catch (reason) {
      error.value =
        reason instanceof SyntaxError
          ? '高级编辑内容必须是合法 JSON 对象'
          : reason.message
    }
  }

  watch(
    () => props.interaction.id,
    () => {
      data.value = parseRelationshipReview(props.interaction.requestJson)
      excluded.value = new Set()
      selectedSubjectIndex.value = 0
      comment.value = ''
      jsonText.value = JSON.stringify(payload.value, null, 2)
      error.value = ''
      modified.value = false
      mode.value = data.value ? 'structured' : 'json'
      submit('confirmed')
    },
    { immediate: true }
  )

  function companyConfidence(item) {
    const code = customerCode(item)
    const name = customerName(item)
    const relation = data.value.relations.find(
      (value) =>
        (code && value.target_customer_code === code) ||
        (name && value.target_customer_name === name)
    )
    return relation ? percent(relation.confidence) : ''
  }

  function update(item, key, value) {
    const index = data.value?.companies.indexOf(item) ?? -1
    const oldKey = index >= 0 ? candidateKey(item, index) : ''
    item[key] = value
    if (index >= 0 && excluded.value.has(oldKey)) {
      const next = new Set(excluded.value)
      next.delete(oldKey)
      next.add(candidateKey(item, index))
      excluded.value = next
    }
    modified.value = true
  }

  function add(kind) {
    if (!data.value) {
      return
    }
    if (kind === 'subject') {
      data.value.subjects.push({ customer_name: '', customer_code: '' })
    }
    if (kind === 'company') {
      data.value.companies.push({ customer_name: '', customer_code: '' })
    }
    if (kind === 'relation') {
      data.value.relations.push({
        source_customer_name: '',
        target_customer_name: '',
        relation_type: ''
      })
    }
    modified.value = true
  }

  function remove(collection, index) {
    const item = collection[index]
    if (collection === data.value?.companies && item) {
      excluded.value.delete(candidateKey(item, index))
    }
    collection.splice(index, 1)
    if (collection === data.value?.subjects) {
      if (index < selectedSubjectIndex.value) {
        selectedSubjectIndex.value -= 1
      } else if (selectedSubjectIndex.value >= collection.length) {
        selectedSubjectIndex.value = Math.max(0, collection.length - 1)
      }
    }
    modified.value = true
  }

  function toggleCompany(item, index) {
    const key = candidateKey(item, index)
    const next = new Set(excluded.value)
    if (next.has(key)) {
      next.delete(key)
    } else {
      next.add(key)
    }
    excluded.value = next
    modified.value = true
  }

  function switchMode(nextMode) {
    error.value = ''
    if (nextMode === mode.value) {
      return
    }
    if (nextMode === 'json' && data.value) {
      jsonText.value = JSON.stringify(
        {
          ...data.value.payload,
          subject_candidates: data.value.subjects,
          related_companies: data.value.companies,
          relation_candidates: data.value.relations,
          relation_paths: data.value.paths
        },
        null,
        2
      )
      mode.value = 'json'
      return
    }
    try {
      const parsed = JSON.parse(jsonText.value)
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
        throw new Error('invalid')
      }
      const nextData = parseRelationshipReview(parsed)
      if (!nextData) {
        throw new Error('invalid')
      }
      data.value = nextData
      modified.value = true
      mode.value = 'structured'
    } catch (e) {
      error.value = 'JSON 内容无法转换为结构化关系审核数据'
    }
  }

  return {
    mode,
    advanced,
    data,
    excluded,
    selectedSubjectIndex,
    comment,
    jsonText,
    error,
    modified,
    blocked,
    payload,
    targetSearch,
    toolErrors,
    dataGaps,
    candidateKey,
    customerCode,
    customerName,
    reviewText,
    companyConfidence,
    update,
    add,
    remove,
    toggleCompany,
    switchMode,
    submit
  }
}
