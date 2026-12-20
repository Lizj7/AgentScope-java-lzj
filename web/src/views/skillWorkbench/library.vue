<template>
  <section class="skill-library" aria-label="SKILL 库">
    <div class="panel-title">
      <div>
        <h3>我的 SKILL</h3>
        <p class="form-hint">选择一个 SKILL 查看版本或继续编辑。</p>
        <div class="search-box">
          <div>分组:</div>
          <el-select
            v-model="roleNoSelect"
            placeholder="请选择分组"
            clearable
            @change="handleRoleNoChange"
          >
            <el-option
              v-for="item in roleOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
      </div>
      <span>{{ skills.length }} 项</span>
    </div>
    <div v-if="!skills.length" class="empty">
      还没有 SKILL，先创建一个领域能力。
    </div>
    <div v-else class="skill-card-grid">
      <button
        v-for="skill in skills"
        :key="skill.id"
        type="button"
        class="skill-card"
        :class="{ selected: selectedId === skill.id }"
        @click="openSkill(skill.id)"
      >
        <span class="skill-card-top"
          ><span class="skill-card-mark" :class="skill.skillType">{{
            skill.skillType === "orchestrator" ? "流" : "能"
          }}</span
          ><span class="status-badge">{{
            skill.skillType === "orchestrator" ? "主控流程" : "能力模块"
          }}</span></span
        >
        <strong class="skill-card-title">{{ skill.displayName }}</strong>
        <code class="skill-card-name">{{ skill.name }}</code>
        <p class="skill-card-description">
          {{ skill.description || "暂无描述" }}
        </p>
        <div class="chips skill-card-dependencies">
          <span
            v-for="requirement in skill.mcpRequirements.slice(0, 3)"
            :key="requirement.id"
            >MCP · {{ requirement.mcpServerDisplayName }}</span
          ><span v-if="skill.mcpRequirements.length > 3"
            >另 {{ skill.mcpRequirements.length - 3 }} 项依赖</span
          >
        </div>
        <span class="skill-card-footer"
          ><span
            >v{{ latestPublishedVersion(skill)?.versionNo ?? "—" }} ·
            {{ skill.versions.length }} 个版本</span
          ><span>编辑 SKILL →</span></span
        >
      </button>
    </div>
  </section>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { skillsList } from "@/apis/skillWorkbench/index";

const props = defineProps({
  editHandler: { type: Function, required: true },
  roleOptions: { type: Array, default: () => ([]) },
});

const skills = ref([]);
const selectedId = ref(null);

// 取某个 skill 最新发布的版本
function latestPublishedVersion(skill) {
  return (
    skill.versions.find((version) => version.id === skill.latestVersionId) ??
    [...skill.versions]
      .reverse()
      .find((version) => version.status === "published") ??
    skill.versions.at(-1) ??
    null
  );
}

async function load() {
  const res = await skillsList({ roleNo: roleNoSelect.value });
  skills.value = res ?? [];
}

function openSkill(id) {
  selectedId.value = id;
  const skill = skills.value.find((s) => s.id === id);
  if (skill) {
    props.editHandler(skill);
  }
}

// 分组筛选
const roleNoSelect = ref('');

const handleRoleNoChange = async (val) => {
  await load();
};

onMounted(() => {
  void load().catch((reason) => {
    ElMessage.error(reason?.message || "加载 SKILL 列表失败");
  });
});
</script>

<style>
/* CSS 变量需放在非 scoped 块中，否则 scoped 会将其编译为 :root[data-v-xxx] 导致无法命中 html 根元素 */
:root {
  --ink: #34465e;
  --muted: #8a9ab1;
  --line: #e0ebfa;
  --panel: #fbfdff;
  --paper: #ffffff;
  --bg: #f1f7ff;
  --primary: #329bc6;
  --green: #329bc6;
  --accent: #329bc6;
  --danger: #a94432;
}
</style>
<style scoped>
.skill-library {
  font-family: Inter, "PingFang SC", "Microsoft YaHei", system-ui, sans-serif;
  color: var(--ink);
  background: var(--bg);
  font-synthesis: none;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow-y: auto;
  width: 100%;
}
.panel-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 16px;
  border-bottom: 1px solid #e5edf8;
}
.panel-title h3 {
  margin: 0;
}
.panel-title span {
  color: var(--muted);
  font-size: 11px;
}
.search-box {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.search-box > div {
  white-space: nowrap;
  flex-shrink: 0;
  font-size: 13px;
  color:#333333;
}
.skill-library > .panel-title {
  margin-bottom: 20px;
  flex-shrink: 0;
}
.skill-library > .panel-title h3 {
  margin: 0;
}
.skill-library > .panel-title p {
  margin: 8px 0 0;
}
.skill-card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 18px;
  align-content: start;
}
.skill-card {
  min-width: 0;
  min-height: 290px;
  padding: 24px;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  color: var(--ink);
  background: var(--panel);
  border: 1px solid var(--line);
  border-radius: 14px;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.skill-card:hover,
.skill-card.selected {
  border-color: #8dbcff;
  box-shadow: 0 6px 20px #4b87d30d;
}
.skill-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 20px;
}
.skill-card-mark {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  color: #4086be;
  background: #e9f4ff;
  border-radius: 11px;
  font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
  font-size: 20px;
}
.skill-card-mark.orchestrator {
  color: #99603d;
  background: #f2e9dc;
}
.skill-card-title {
  font-size: 17px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.skill-card-name {
  margin-top: 5px;
  color: var(--muted);
  font-size: 11px;
  overflow-wrap: anywhere;
}
.skill-card-description {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
  overflow: hidden;
  color: #6e819b;
  font-size: 12px;
  line-height: 1.8;
  margin-top: 10px;
}
.skill-card-dependencies {
  margin: 0 0 20px;
}
.skill-card-dependencies span {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.skill-card-footer {
  margin-top: auto;
  padding-top: 15px;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
  border-top: 1px solid #e5edf8;
  font-size: 11px;
}
.skill-card-footer > span:first-child {
  color: var(--muted);
}
.skill-card-footer > span:last-child {
  color: #2697a4;
}
.status-badge {
  display: inline-flex;
  width: fit-content;
  padding: 5px 9px;
  color: #687a73;
  background: #edf3fb;
  border-radius: 20px;
  font-size: 10px;
  white-space: nowrap;
}
.status-badge.succeeded,
.status-badge.active,
.status-badge.ok,
.status-badge.published {
  color: #11a6a1;
  background: #e4f8f4;
}
.status-badge.failed,
.status-badge.error,
.status-badge.disabled {
  color: #a74735;
  background: #f7e4df;
}
.status-badge.running,
.status-badge.waiting_async_job,
.status-badge.pending,
.status-badge.waiting_human {
  color: #8d6424;
  background: #f4ebd7;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 10px;
}
.chips span {
  padding: 4px 8px;
  color: #587aa5;
  border: 1px solid #c8dcf8;
  border-radius: 20px;
  font-size: 9px;
}
.chips .orchestrator {
  color: #fff;
  background: var(--green);
  border-color: var(--green);
}
</style>