<script setup>
import ErrorNotice from '../common/ErrorNotice.vue'
import UiIcon from '../common/UiIcon.vue'
import { useHumanReviewForm } from '@/composables/sessions/useHumanReviewForm'

const props = defineProps({
  interaction: { type: Object, required: true },
  busy: { type: Boolean, required: true },
  validationError: String,
  compact: { type: Boolean, default: false }
})
const emit = defineEmits(['submit'])

const {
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
} = useHumanReviewForm(props, emit)
</script>

<template>
  <section
    class="human-review"
    :class="{ 'compact-review': compact, 'review-expanded': advanced }"
  >
    <div class="review-heading">
      <div>
        <small>HUMAN IN THE LOOP</small>
        <h3>
          {{
            interaction.requestJson.title ||
            (blocked ? "阶段执行受阻" : "请确认关系数据")
          }}
        </h3>
      </div>
      <span class="status-badge waiting_human">等待审核</span>
    </div>
    <p v-if="interaction.requestJson.instruction">
      {{ interaction.requestJson.instruction }}
    </p>
    <p>
      {{
        reviewText(
          payload,
          ["prompt", "message", "description"],
          "请检查模型和工具返回的数据，再决定是否继续工作流。"
        )
      }}
    </p>
    <div v-if="data && (!compact || advanced)" class="review-mode-switch">
      <button
        type="button"
        :class="{ active: mode === 'structured' }"
        @click="switchMode('structured')"
      >
        结构化审核
      </button
      ><button
        type="button"
        :class="{ active: mode === 'json' }"
        @click="switchMode('json')"
      >
        JSON 高级编辑
      </button>
    </div>
    <p v-if="payload.evidence_notice">{{ payload.evidence_notice }}</p>
    <ul v-if="Array.isArray(payload.questions)">
      <li v-for="(question, index) in payload.questions" :key="index">
        {{ question }}
      </li>
    </ul>
    <section
      v-if="targetSearch.result || targetSearch.relation_path_result"
      class="review-section"
    >
      <h4>目标机构检索</h4>
      <p>{{ targetSearch.result }}</p>
      <p>{{ targetSearch.relation_path_result }}</p>
    </section>
    <section v-if="data?.paths.length" class="review-section">
      <h4>关系路径</h4>
      <article v-for="(path, index) in data.paths" :key="index">
        <strong>{{ path.path }}</strong>
        <p>{{ path.note || path.description }}</p>
      </article>
    </section>
    <div v-if="dataGaps.length" class="evidence-gap">
      <strong>查询已完成，但当前数据未匹配到关系或记录</strong>
      <p>
        这是证据缺口，不代表工具故障，也不能据此判断客户无风险。可核对范围后继续，或补充数据。
      </p>
      <article v-for="(item, index) in dataGaps" :key="index">
        <b>{{ item.tool || item.name || "数据查询" }}</b
        ><span>{{ item.message || item.error }}</span>
      </article>
    </div>
    <div v-if="blocked" class="blocked-review">
      <strong>外部工具或数据源未能完成当前阶段</strong>
      <article v-for="(item, index) in toolErrors" :key="index">
        <b>{{ item.tool || item.name || `错误 ${index + 1}` }}</b
        ><span>{{ item.error || item.message || JSON.stringify(item) }}</span>
      </article>
    </div>
    <template v-if="mode === 'structured' && data">
      <div v-if="data.simulated" class="simulation-banner">
        当前审核数据包含模拟数据，仅用于演示。确认表示你已知悉其模拟来源。
      </div>
      <div v-if="compact && !advanced" class="review-scope-list">
        <label
          v-for="(item, index) in data.subjects"
          :key="`subject-${index}`"
          class="scope-subject"
          ><input
            v-model="selectedSubjectIndex"
            type="radio"
            :value="index"
            @change="modified = true"
          /><strong>{{ customerName(item) || customerCode(item) }}</strong
          ><span>分析主体</span></label
        >
        <div class="company-list">
          <article
            v-for="(item, index) in data.companies"
            :key="index"
            :class="{ excluded: excluded.has(candidateKey(item, index)) }"
          >
            <label class="include-toggle"
              ><input
                type="checkbox"
                :checked="!excluded.has(candidateKey(item, index))"
                @change="toggleCompany(item, index)"
              />{{ customerName(item) || customerCode(item) }}</label
            ><span>{{ item.description || item.candidate_type }}</span
            ><span>{{ companyConfidence(item) }}</span>
          </article>
        </div>
      </div>
      <div v-if="!compact || advanced">
        <section class="review-section">
          <div class="review-section-title">
            <h4>分析主体</h4>
            <button type="button" @click="add('subject')">＋ 添加</button>
          </div>
          <div class="subject-grid">
            <article
              v-for="(item, index) in data.subjects"
              :key="index"
              class="subject-card"
              :class="{ primary: selectedSubjectIndex === index }"
            >
              <div class="subject-card-head">
                <label
                  ><input
                    v-model="selectedSubjectIndex"
                    type="radio"
                    :value="index"
                    @change="modified = true"
                  />主分析主体</label
                ><button type="button" @click="remove(data.subjects, index)">
                  移除
                </button>
              </div>
              <label
                >名称<input
                  :value="customerName(item)"
                  @input="
                    update(item, 'customer_name', $event.target.value)
                  " /></label
              ><label
                >编码<input
                  :value="customerCode(item)"
                  @input="update(item, 'customer_code', $event.target.value)"
              /></label>
            </article>
          </div>
        </section>
        <section class="review-section">
          <div class="review-section-title">
            <h4>关联企业</h4>
            <div>
              <button
                type="button"
                @click="
                  excluded = new Set();
                  modified = true;
                "
              >
                全部纳入
              </button
              ><button type="button" @click="add('company')">＋ 添加</button>
            </div>
          </div>
          <div class="company-list">
            <article
              v-for="(item, index) in data.companies"
              :key="index"
              :class="{ excluded: excluded.has(candidateKey(item, index)) }"
            >
              <label class="include-toggle"
                ><input
                  type="checkbox"
                  :checked="!excluded.has(candidateKey(item, index))"
                  @change="toggleCompany(item, index)"
                />纳入</label
              ><input
                :value="customerName(item)"
                placeholder="企业名称"
                @input="update(item, 'customer_name', $event.target.value)"
              /><input
                :value="customerCode(item)"
                placeholder="客户编码"
                @input="update(item, 'customer_code', $event.target.value)"
              /><button type="button" @click="remove(data.companies, index)">
                移除
              </button>
            </article>
          </div>
        </section>
        <section class="review-section">
          <div class="review-section-title">
            <h4>关系明细</h4>
            <button type="button" @click="add('relation')">＋ 添加</button>
          </div>
          <div class="relation-edit-list">
            <article v-for="(item, index) in data.relations" :key="index">
              <input
                :value="
                  reviewText(item, [
                    'source_customer_name',
                    'from',
                    'source_name',
                  ])
                "
                placeholder="关系源"
                @input="
                  update(item, 'source_customer_name', $event.target.value)
                "
              /><span>→</span
              ><input
                :value="
                  reviewText(item, [
                    'target_customer_name',
                    'to',
                    'target_name',
                  ])
                "
                placeholder="关系目标"
                @input="
                  update(item, 'target_customer_name', $event.target.value)
                "
              /><input
                :value="reviewText(item, 'relation_type')"
                placeholder="关系类型"
                @input="update(item, 'relation_type', $event.target.value)"
              /><button type="button" @click="remove(data.relations, index)">
                移除
              </button>
            </article>
          </div>
        </section>
      </div>
    </template>
    <label v-else
      >完整审核载荷<textarea v-model="jsonText" class="code-input" rows="18" />
    </label>
    <label v-if="!compact || advanced"
      >审核意见<textarea v-model="comment" rows="3" maxlength="2000" />
    </label>
    <ErrorNotice :message="error || validationError || ''" />
    <div class="review-actions">
      <button
        v-if="compact"
        type="button"
        class="review-advanced-button"
        :aria-expanded="advanced"
        @click="advanced = !advanced"
      >
        <UiIcon name="settings" />{{
          advanced ? "收起高级编辑" : "高级编辑"
        }}
</button
      ><button
        v-if="blocked"
        type="button"
        :disabled="busy"
        @click="submit('retry')"
      >
        数据源修复后重试
</button
      ><button type="button" :disabled="busy" @click="submit('confirmed')">
        确认并继续
</button
      ><button
        type="button"
        class="danger"
        :disabled="busy"
        @click="submit('excluded')"
      >
        排除全部 / 跳过
      </button>
    </div>
  </section>
</template>
