<template>
  <van-popup
    v-model:show="visible"
    position="bottom"
    round
    teleport="body"
    :z-index="2300"
    :style="{ height: '88vh' }"
  >
    <div v-if="interaction" class="review-drawer">
      <div class="review-header">
        <div class="review-header-left">
          <div class="review-badge-row">
            <span class="review-kicker">人工审核检查点</span>
            <span class="review-status">待确认</span>
          </div>
          <h3 class="review-title">
            {{
              interaction.requestJson?.title ||
              (blocked ? '阶段执行受阻' : '请确认关系数据')
            }}
          </h3>
        </div>
        <van-icon name="cross" class="review-close" @click="visible = false" />
      </div>

      <div class="review-body">
        <p v-if="interaction.requestJson?.instruction" class="review-desc">
          {{ interaction.requestJson.instruction }}
        </p>
        <p class="review-desc">
          {{
            reviewText(
              payload,
              ['prompt', 'message', 'description'],
              '请检查模型和工具返回的关系数据，确认范围后继续执行。'
            )
          }}
        </p>

        <div v-if="payload.evidence_notice" class="notice-card">
          {{ payload.evidence_notice }}
        </div>

        <div v-if="data?.simulated" class="notice-card is-warn">
          当前审核数据包含模拟数据，仅用于演示。确认表示你已知悉其模拟来源。
        </div>

        <ul v-if="Array.isArray(payload.questions) && payload.questions.length" class="question-list">
          <li v-for="(q, idx) in payload.questions" :key="idx">{{ q }}</li>
        </ul>

        <section
          v-if="targetSearch.result || targetSearch.relation_path_result"
          class="review-block"
        >
          <div class="block-title">目标机构检索</div>
          <p v-if="targetSearch.result" class="block-text">{{ targetSearch.result }}</p>
          <p v-if="targetSearch.relation_path_result" class="block-text">
            {{ targetSearch.relation_path_result }}
          </p>
        </section>

        <section v-if="data?.paths?.length" class="review-block">
          <div class="block-title">关系路径</div>
          <div v-for="(p, idx) in data.paths" :key="idx" class="path-item">
            <div class="path-name">{{ p.path }}</div>
            <div v-if="p.note || p.description" class="path-note">
              {{ p.note || p.description }}
            </div>
          </div>
        </section>

        <section v-if="dataGaps.length" class="review-block is-gap">
          <div class="block-title">数据未匹配提示（证据缺口）</div>
          <p class="block-text">
            查询已完成但未匹配到对应记录，不代表工具故障，也不能据此判断无风险。
          </p>
          <div v-for="(item, idx) in dataGaps" :key="idx" class="issue-row">
            <strong>{{ item.tool || item.name || '数据查询' }}：</strong>
            <span>{{ item.message || item.error }}</span>
          </div>
        </section>

        <section v-if="blocked" class="review-block is-error">
          <div class="block-title">外部工具或数据源受阻</div>
          <div v-for="(item, idx) in toolErrors" :key="idx" class="issue-row">
            <strong>{{ item.tool || item.name || `错误 ${idx + 1}` }}：</strong>
            <span>{{ item.error || item.message || JSON.stringify(item) }}</span>
          </div>
        </section>

        <!-- 结构化/JSON 切换 -->
        <div v-if="data" class="mode-bar">
          <button
            type="button"
            class="mode-btn"
            :class="{ active: mode === 'structured' }"
            @click="switchMode('structured')"
          >
            结构化审核
          </button>
          <button
            type="button"
            class="mode-btn"
            :class="{ active: mode === 'json' }"
            @click="switchMode('json')"
          >
            JSON 编辑
          </button>
          <button
            v-if="mode === 'structured'"
            type="button"
            class="mode-btn is-plain"
            @click="advanced = !advanced"
          >
            {{ advanced ? '收起高级编辑' : '高级编辑' }}
          </button>
        </div>

        <template v-if="mode === 'structured' && data">
          <!-- 分析主体 -->
          <section class="review-block">
            <div class="block-head">
              <span class="block-title">分析主体</span>
              <button
                v-if="advanced"
                type="button"
                class="mini-btn"
                @click="add('subject')"
              >
                + 添加
              </button>
            </div>

            <div class="item-list">
              <div
                v-for="(item, index) in data.subjects"
                :key="`subject-${index}`"
                class="select-card"
                :class="{ 'is-selected': selectedSubjectIndex === index }"
                @click="selectSubject(index)"
              >
                <div class="select-card-top">
                  <span class="radio-dot" :class="{ checked: selectedSubjectIndex === index }" />
                  <span class="select-card-name">
                    {{ customerName(item) || customerCode(item) || '未命名主体' }}
                  </span>
                  <span v-if="customerCode(item)" class="select-card-code">
                    {{ customerCode(item) }}
                  </span>
                  <button
                    v-if="advanced"
                    type="button"
                    class="remove-btn"
                    @click.stop="remove(data.subjects, index)"
                  >
                    移除
                  </button>
                </div>
                <div v-if="advanced" class="edit-fields" @click.stop>
                  <input
                    class="editable-input"
                    :value="customerName(item)"
                    placeholder="主体名称"
                    @input="update(item, 'customer_name', $event.target.value)"
                  />
                  <input
                    class="editable-input"
                    :value="customerCode(item)"
                    placeholder="客户编码"
                    @input="update(item, 'customer_code', $event.target.value)"
                  />
                </div>
              </div>
            </div>
          </section>

          <!-- 关联企业 -->
          <section class="review-block">
            <div class="block-head">
              <span class="block-title">关联企业 ({{ includedCompanyCount }}/{{ data.companies.length }})</span>
              <div class="head-btns">
                <button
                  type="button"
                  class="mini-btn"
                  @click="includeAllCompanies"
                >
                  全部纳入
                </button>
                <button
                  v-if="advanced"
                  type="button"
                  class="mini-btn"
                  @click="add('company')"
                >
                  + 添加
                </button>
              </div>
            </div>

            <div v-if="!data.companies.length" class="empty-tip">暂无关联企业候选</div>
            <div v-else class="item-list">
              <div
                v-for="(item, index) in data.companies"
                :key="`company-${index}`"
                class="select-card"
                :class="{ 'is-excluded': excluded.has(candidateKey(item, index)) }"
                @click="toggleCompany(item, index)"
              >
                <div class="select-card-top">
                  <span
                    class="check-box"
                    :class="{ checked: !excluded.has(candidateKey(item, index)) }"
                  >
                    <van-icon
                      v-if="!excluded.has(candidateKey(item, index))"
                      name="success"
                      size="14px"
                    />
                  </span>
                  <span class="select-card-name">
                    {{ customerName(item) || customerCode(item) || '未命名企业' }}
                  </span>
                  <span v-if="companyConfidence(item)" class="confidence-tag">
                    {{ companyConfidence(item) }}
                  </span>
                  <button
                    v-if="advanced"
                    type="button"
                    class="remove-btn"
                    @click.stop="remove(data.companies, index)"
                  >
                    移除
                  </button>
                </div>
                <div v-if="item.description || item.candidate_type" class="select-card-sub">
                  {{ item.description || item.candidate_type }}
                </div>
                <div v-if="advanced" class="edit-fields" @click.stop>
                  <input
                    class="editable-input"
                    :value="customerName(item)"
                    placeholder="企业名称"
                    @input="update(item, 'customer_name', $event.target.value)"
                  />
                  <input
                    class="editable-input"
                    :value="customerCode(item)"
                    placeholder="客户编码"
                    @input="update(item, 'customer_code', $event.target.value)"
                  />
                </div>
              </div>
            </div>
          </section>

          <!-- 高级编辑：关系明细 -->
          <section v-if="advanced" class="review-block">
            <div class="block-head">
              <span class="block-title">关系明细</span>
              <button type="button" class="mini-btn" @click="add('relation')">+ 添加</button>
            </div>
            <div class="item-list">
              <div v-for="(item, index) in data.relations" :key="`rel-${index}`" class="relation-card">
                <div class="edit-fields">
                  <input
                    class="editable-input"
                    :value="reviewText(item, ['source_customer_name', 'from', 'source_name'])"
                    placeholder="关系源"
                    @input="update(item, 'source_customer_name', $event.target.value)"
                  />
                  <input
                    class="editable-input"
                    :value="reviewText(item, ['target_customer_name', 'to', 'target_name'])"
                    placeholder="关系目标"
                    @input="update(item, 'target_customer_name', $event.target.value)"
                  />
                  <input
                    class="editable-input"
                    :value="reviewText(item, 'relation_type')"
                    placeholder="关系类型"
                    @input="update(item, 'relation_type', $event.target.value)"
                  />
                </div>
                <button
                  type="button"
                  class="remove-btn"
                  @click="remove(data.relations, index)"
                >
                  移除关系
                </button>
              </div>
            </div>
          </section>
        </template>

        <!-- JSON 编辑模式 -->
        <section v-else class="review-block">
          <div class="block-title">完整审核载荷（JSON）</div>
          <textarea
            v-model="jsonText"
            class="editable-textarea is-code"
            rows="12"
            placeholder="请输入合法 JSON 对象"
          />
        </section>

        <!-- 审核意见 -->
        <section class="review-block">
          <div class="block-title">审核意见（可选）</div>
          <textarea
            v-model="comment"
            class="editable-textarea"
            rows="3"
            maxlength="2000"
            placeholder="补充说明或审核备注（最多 2000 字）"
          />
        </section>

        <div v-if="error || submitError" class="review-error">
          {{ error || submitError }}
        </div>
      </div>

      <!-- 底部固定操作栏 -->
      <div class="review-footer">
        <button
          v-if="blocked"
          type="button"
          class="footer-btn"
          :disabled="submitting"
          @click="submit('retry')"
        >
          修复后重试
        </button>
        <button
          type="button"
          class="footer-btn is-danger"
          :disabled="submitting"
          @click="submit('excluded')"
        >
          排除全部
        </button>
        <button
          type="button"
          class="footer-btn is-primary"
          :disabled="submitting"
          @click="submit('confirmed')"
        >
          {{ submitting ? '提交中...' : '确认并继续' }}
        </button>
      </div>
    </div>
  </van-popup>
</template>

<script setup>
import { computed } from 'vue';
import { useHumanReviewForm } from '@/pages/FS_riskagent/composables/riskTaskPage/review/useHumanReviewForm';

const props = defineProps({
  show: { type: Boolean, default: false },
  task: { type: Object, default: null },
  submitting: { type: Boolean, default: false },
  submitError: { type: String, default: '' },
});

const emit = defineEmits(['update:show', 'submit']);

const visible = computed({
  get: () => props.show,
  set: (val) => emit('update:show', val),
});

const {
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
} = useHumanReviewForm(props, emit);
</script>

<style scoped lang="scss">
.review-drawer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: #f7f9fc;
}

.review-header {
  flex-shrink: 0;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 24px 28px 18px;
  background: #ffffff;
  border-bottom: 1px solid #ebeff5;

  .review-header-left {
    flex: 1;
    min-width: 0;
  }

  .review-badge-row {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 8px;
  }

  .review-kicker {
    font-size: 22px;
    color: #6b7c93;
  }

  .review-status {
    font-size: 20px;
    font-weight: 600;
    padding: 2px 12px;
    border-radius: 999px;
    background: #fff1e6;
    color: #cf5614;
  }

  .review-title {
    margin: 0;
    font-size: 30px;
    font-weight: 600;
    color: #1f2d3d;
    line-height: 40px;
  }

  .review-close {
    font-size: 36px;
    color: #6b778c;
    flex-shrink: 0;
  }
}

.review-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px 24px 32px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.review-desc {
  margin: 0;
  font-size: 25px;
  line-height: 36px;
  color: #4a5b70;
}

.notice-card {
  padding: 16px 20px;
  border-radius: 12px;
  background: #edf5ff;
  color: #1d6fe2;
  font-size: 23px;
  line-height: 34px;

  &.is-warn {
    background: #fff7e6;
    color: #ad5700;
    border: 1px solid #ffd591;
  }
}

.question-list {
  margin: 0;
  padding-left: 32px;
  font-size: 24px;
  line-height: 36px;
  color: #38506b;
}

.mode-bar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;

  .mode-btn {
    padding: 8px 20px;
    border-radius: 999px;
    border: 1px solid #d9e4f5;
    background: #ffffff;
    font-size: 23px;
    color: #5b6d85;

    &.active {
      background: #2a7aff;
      border-color: #2a7aff;
      color: #ffffff;
      font-weight: 600;
    }

    &.is-plain {
      margin-left: auto;
      color: #2a7aff;
      border-color: #b7d2fc;
    }
  }
}

.review-block {
  background: #ffffff;
  border-radius: 16px;
  padding: 20px;
  border: 1px solid #e6edf7;

  &.is-gap {
    background: #fffdf5;
    border-color: #fde3a7;
  }

  &.is-error {
    background: #fff5f5;
    border-color: #f5c6c6;
  }

  .block-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 14px;
  }

  .block-title {
    font-size: 26px;
    font-weight: 600;
    color: #1f2d3d;
    margin-bottom: 10px;
  }

  .block-head .block-title {
    margin-bottom: 0;
  }

  .block-text {
    margin: 6px 0 0;
    font-size: 24px;
    line-height: 34px;
    color: #5b6d85;
  }

  .head-btns {
    display: flex;
    gap: 10px;
  }

  .mini-btn {
    padding: 6px 14px;
    border-radius: 8px;
    border: 1px solid #d9e4f5;
    background: #f5f9ff;
    color: #2a7aff;
    font-size: 22px;
  }
}

.path-item,
.issue-row {
  margin-top: 10px;
  font-size: 23px;
  line-height: 34px;
  color: #4a5b70;
  word-break: break-all;

  .path-name {
    font-weight: 600;
    color: #1f2d3d;
  }
  .path-note {
    color: #7c8ea6;
  }
}

.empty-tip {
  font-size: 24px;
  color: #8c99ab;
  text-align: center;
  padding: 18px 0;
}

.item-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.select-card,
.relation-card {
  padding: 16px 18px;
  border-radius: 12px;
  border: 1px solid #e4ecf7;
  background: #fbfdff;

  &.is-selected {
    border-color: #2a7aff;
    background: #f0f6ff;
  }

  &.is-excluded {
    opacity: 0.6;
    background: #f7f8fa;
  }
}

.select-card-top {
  display: flex;
  align-items: center;
  gap: 12px;
}

.radio-dot {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  border: 2px solid #b8c6d9;
  flex-shrink: 0;
  position: relative;

  &.checked {
    border-color: #2a7aff;
    &::after {
      content: '';
      position: absolute;
      inset: 5px;
      border-radius: 50%;
      background: #2a7aff;
    }
  }
}

.check-box {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  border: 2px solid #b8c6d9;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  background: #ffffff;
  color: #ffffff;

  &.checked {
    border-color: #2a7aff;
    background: #2a7aff;
  }
}

.select-card-name {
  flex: 1;
  min-width: 0;
  font-size: 26px;
  font-weight: 500;
  color: #1f2d3d;
  word-break: break-all;
}

.select-card-code,
.confidence-tag {
  font-size: 21px;
  color: #6b7c93;
  background: #edf2f9;
  padding: 2px 10px;
  border-radius: 8px;
  flex-shrink: 0;
}

.select-card-sub {
  margin-top: 8px;
  padding-left: 44px;
  font-size: 23px;
  line-height: 32px;
  color: #7c8ea6;
}

.remove-btn {
  padding: 4px 12px;
  border-radius: 8px;
  border: 1px solid #f5c6c6;
  background: #fff8f8;
  color: #cf2a2a;
  font-size: 21px;
  flex-shrink: 0;
}

.edit-fields {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.editable-input,
.editable-textarea {
  width: 100%;
  box-sizing: border-box;
  padding: 14px 16px;
  border: 1px solid #d9e4f5;
  border-radius: 10px;
  background: #ffffff;
  font-size: 25px;
  color: #1f2d3d;
  line-height: 34px;
  user-select: text !important;
  -webkit-user-select: text !important;

  &.is-code {
    font-family: Menlo, Monaco, Consolas, monospace;
    font-size: 22px;
  }
}

.review-error {
  padding: 14px 18px;
  background: #fff2f0;
  border: 1px solid #ffccc7;
  border-radius: 10px;
  font-size: 24px;
  color: #cf2a2a;
}

.review-footer {
  flex-shrink: 0;
  display: flex;
  gap: 14px;
  padding: 18px 24px 30px;
  background: #ffffff;
  border-top: 1px solid #ebeff5;

  .footer-btn {
    flex: 1;
    height: 80px;
    border-radius: 14px;
    font-size: 26px;
    font-weight: 600;
    border: 1px solid #d9e4f5;
    background: #ffffff;
    color: #365780;

    &.is-danger {
      border-color: #f5c6c6;
      color: #cf2a2a;
      background: #fff8f8;
    }

    &.is-primary {
      border-color: #2a7aff;
      background: linear-gradient(90deg, #2a7aff 0%, #00aff2 100%);
      color: #ffffff;
    }

    &:disabled {
      opacity: 0.55;
    }
  }
}
</style>
