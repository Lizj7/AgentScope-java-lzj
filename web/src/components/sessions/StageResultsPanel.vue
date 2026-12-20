<script setup>
import { computed, ref, watch } from "vue";
import MarkdownContent from "../common/MarkdownContent.vue";
import {
  formatTime,
  latestStageResults,
  stageLabel,
} from "../../utils/display";
import { ElMessage } from "element-plus";
const props = defineProps({
  items: { type: Array, required: true },
  currentStage: { type: [String, null], required: true },
  running: { type: Boolean, required: true },
  compact: Boolean,
  stageNameMap: {
    type: Object,
      default: () => ({})
  }  
});
const latest = computed(() => latestStageResults(props.items));
const expanded = ref(new Set());
watch(
  () => {
    const list = latest.value;
    if (Array.isArray(list) && list.length > 0) {
      return list[list.length - 1]?.id;
    }
    return undefined;
  },
  (id) => {
    if (id) {
      expanded.value = new Set(props.compact ? [] : [id]);
    }
  },
  { immediate: true }
);

const isAllExpanded = computed(() => {
  if (!latest.value || latest.value.length === 0) {
    return false
  }
  return expanded.value.size === latest.value.length
})

function toggle(id) {
  const next = new Set(expanded.value);
  if (next.has(id)) {
    next.delete(id);
  } else {
    next.add(id);
  }
  expanded.value = next;
}
const toggleExpandAll = () => {
  if (isAllExpanded.value) {
    expanded.value = new Set()
  } else {
    expanded.value = new Set(latest.value.map((item) => item.id))
  }
}
//
const copyContent = async (item) => {
  const text = item.contentMarkdown;
  if (navigator.clipboard) {
    try {
      navigator.clipboard.writeText(text).then((res) => {
        ElMessage.success("复制成功");
      });
    } catch (err) {
      console.error("Failed to copy text: ", err);
    }
  } else {
    const textarea = document.createElement("textarea");
    textarea.value = text;
    document.body.appendChild(textarea);
    textarea.select();
    try {
      document.execCommand("copy");
      ElMessage.success("复制成功");
    } catch (err) {
      console.error("Failed to copy text: ", err);
    } finally {
      document.body.removeChild(textarea);
    }
  }
};
</script>

<template>
  <section class="stage-results">
    <div class="stage-toolbar">
      <div class="toolbar-left">
        <img
          class="agent-task-img"
          src="@/assets/images/modules/agent/product.svg"
          alt=""
        />
        <h3>阶段产物</h3>
      </div>
      <div>
        <!-- <button
          type="button"
          @click="expanded = new Set(latest.map((item) => item.id))"
        >
            全部展开
      </button>
      <button type="button" @click="expanded = new Set()">全部收起</button> -->
      <div 
        class="toggle-btn"
        @click="toggleExpandAll"
      >
        <span v-if="isAllExpanded">
          <img
            src="@/assets/images/modules/agent/close.svg"
            alt=""
          />
          全部收起
        </span>
        <span v-else>
          <img
            src="@/assets/images/modules/agent/open.svg"
            alt=""
          />
          全部展开
        </span>
    </div>
      </div>
    </div>
    <div v-if="running" class="analyzing">
      正在分析 {{ stageLabel(currentStage) }}…
    </div>
    <div class="stage-timeline">
      <article
        v-for="(item, index) in latest"
        :key="item.id"
        class="stage-result"
        :class="item.status"
      >
        <button
          :id="'stage-'+ item.stageCode + item.runId"
          type="button"
          class="stage-result-head"
          :aria-expanded="expanded.has(item.id)"
          @click="toggle(item.id)"
        >
       <div>
          <span class="stage-dot" />
          <span>
            <strong
              ><template v-if="compact"
                >{{ String(index + 1).padStart(2, "0") }} · </template
              >{{ stageNameMap[item.stageCode] || item.stageName || stageLabel(item.stageCode) }}</strong
            ></span>
          <!-- <span class="stage-summary">{{ item.summary }}</span> -->
        </div>
        <div class="task-stage-state">
          <span v-if="compact" class="task-state" :class="item.status">{{
            { succeeded: "已完成", failed: "执行失败", running: "分析中", waiting_async_job: "后台处理中", success: "已完成", completed:'已完成' }[
              item.status
            ] || item.status
          }}</span
          ><time v-else>{{ formatTime(item.createdAt) }}</time>
          <span
            v-if="compact && item.contentMarkdown"
            type="button"
            class="copy-btn"
            title="复制内容"
            @click.stop="copyContent(item)"
          >
            一键复制
          </span>
          <b>
            <img
              v-if="expanded.has(item.id)"
              class="task-state-img"
              src="@/assets/images/modules/agent/close.svg"
              alt=""
            />
            <img
              v-else
              class="task-state-img"
              src="@/assets/images/modules/agent/open.svg"
              alt=""
            />
            {{
            compact
              ? expanded.has(item.id)
                ? "收起"
                : "展开"
              : expanded.has(item.id)
              ? "−"
              : "+"
            }}
          </b>
        </div>
        </button>
        <div
          v-if="compact && item.summary && !expanded.has(item.id)"
          class="stage-summary-preview"
        >
          <span class="stage-summary-label">摘要：</span>
          <MarkdownContent class="stage-summary-md" :content="item.summary" />
        </div>
        <div v-if="expanded.has(item.id)" class="stage-result-body">
          <MarkdownContent :content="item.contentMarkdown" />
          <details>
            <summary>
              查看结构化数据 
              <img
                src="@/assets/images/modules/agent/right.svg"
                alt=""
              />
            </summary>
            <pre>{{ JSON.stringify(item.dataJson, null, 2) }}</pre>
          </details>
        </div>
      </article>
    </div>
  </section>
</template>
