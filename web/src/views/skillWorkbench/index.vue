<template>
  <div class="skill-workbench-container">
    <!-- 顶部操作栏 -->
    <div class="workbench-header">
      <div class="header-left">
        <h2 class="page-title">SKILL 工作台</h2>
      </div>

      <div class="header-bottom">
        <div class="action-group">
          <div class="tab-group">
            <div
              class="tab-item"
              :class="{ active: activeTab === 'chat' }"
              @click="handleTabClick('chat')"
            >
              <img src="@/assets/images/skillWorkbench/cjhh.svg" alt="会话创建" class="tab-icon" />
              <span>会话创建</span>
            </div>
            <div
              class="tab-item"
              :class="{ active: activeTab === 'quick' }"
              @click="handleTabClick('quick')"
            >
              <img src="@/assets/images/skillWorkbench/cjbj.svg" alt="快速创建/编辑" class="tab-icon" />
              <span>快速创建/编辑</span>
            </div>
          </div>
          <span class="helper-text">先聊清需求，再沉淀为可版本化的 skill.md 与资源目录</span>
        </div>

        <div class="header-right">
          <el-button class="btn-skill-lib" plain round @click="showSkillLib = !showSkillLib">技能库</el-button>
        </div>
      </div>
    </div>

    <!-- 技能库视图（点击"技能库"按钮切换显示） -->
    <div v-if="showSkillLib" class="skill-library-wrapper">
      <Library :edit-handler="handleEditFromLibrary" :role-options="roleNoOptions" />
    </div>

    <!-- 主体内容区 -->
    <div v-else class="main-content-wrapper">
      <!-- 会话创建模式 -->
      <template v-if="activeTab === 'chat'">
        <!-- 左侧：对话交互区 -->
        <div class="interaction-panel">
          <!-- 右上角 ZIP 导入按钮 -->
          <el-button
            class="zip-import-btn"
            plain
            round
            @click="handleZipImport"
          >
            <el-icon><Upload /></el-icon>
            ZIP 导入
          </el-button>

          <!-- 隐藏的文件输入框，用于选择 ZIP 文件 -->
          <input
            ref="zipInputRef"
            type="file"
            accept=".zip"
            style="display: none"
            @change="onZipFileChange"
          />

          <!-- 欢迎状态 -->
          <div v-if="!hasStarted" class="welcome-state">
            <img src="@/assets/images/skillWorkbench/SKILL@2x.svg" alt="Skill Icon" class="skill-logo" />
            <h2 class="main-question">你想让这个 SKILL 做什么？</h2>
            <p class="sub-desc">不需要一次写清楚。先描述使用场景、痛点或一个真实例子，创建器会逐步追问并生成草稿。</p>
          </div>

          <!-- 输入区域 -->
          <div class="input-area-container">
            <el-input
              v-model="inputText"
              type="textarea"
              :rows="7"
              placeholder="请输入你的需求描述..."
              class="custom-textarea"
            />
            <div class="input-actions">
              <img src="@/assets/images/skillWorkbench/send.svg" alt="发送" class="send-btn" @click="handleSend" />
            </div>
          </div>
        </div>

        <!-- 右侧：预览区 -->
        <div class="preview-panel">
          <div v-if="!draftRes?.draftMarkdown" class="empty-state-content">
            <p class="empty-title">开始对话后，</p>
            <p class="empty-subtitle">这里会实时生成 SKILL.md</p>
          </div>
          <div v-else class="draft-preview-content">
            <!-- 文件树查看：数据取 draftRes.loop，对象 key 为文件名，最多 2 级 -->
            <div v-if="loopTreeData.length" class="draft-file-tree">
              <div class="file-tree-title">文件结构</div>
              <el-tree
                :data="loopTreeData"
                :props="{ label: 'label', children: 'children' }"
                :expand-on-click-node="false"
                class="file-tree"
                @node-click="handleNodeClick"
              />
            </div>
            <el-input
              v-model="draftRes.draftMarkdown"
              type="textarea"
              :rows="20"
              placeholder="导入的 SKILL.md 内容..."
              class="draft-textarea"
              :disabled="draftRes.status === 'published'"
            />
            <el-form-item v-if="!isExistingSkill" label="分组" label-position="top" class="role-no-item">
              <el-select
                v-model="skillRoleNo"
                placeholder="请选择分组"
                style="width: 100%"
                clearable
              >
                <el-option
                  v-for="item in roleNoOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="依赖的 MCP" label-position="top" class="draft-mcp-item">
              <el-checkbox-group v-model="draftMcpServerIds">
                <el-checkbox
                  v-for="mcp in servers"
                  :key="mcp.value"
                  :label="mcp.id"
                >
                  {{ mcp.displayName }}
                </el-checkbox>
              </el-checkbox-group>
            </el-form-item>
            <div class="draft-actions">
              <el-button type="primary" class="submit-btn" @click="handleDraftSubmit">
                {{ isExistingSkill ? '发布为已有 SKILL 的新版本' : '发布 SKILL' }}
              </el-button>
            </div>
          </div>
        </div>
      </template>

      <!-- 快速创建/编辑模式 -->
      <template v-else>
        <div class="quick-create-panel">
          <el-form
            ref="quickFormRef"
            :model="createForm"
            :rules="quickFormRules"
            label-position="top"
            class="quick-create-form"
          >
            <h3 class="form-section-title">{{ editingSkillId ? '编辑 SKILL' : '创建 SKILL' }}</h3>

            <el-row :gutter="24">
              <el-col :span="6">
                <el-form-item label="SKILL 类型" prop="skillType">
                  <el-select
                    v-model="createForm.skillType"
                    placeholder="请选择 SKILL 类型"
                    style="width: 100%"
                  >
                    <el-option
                      v-for="item in skillTypeOptions"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="技能名" prop="name">
                  <el-input
                    v-model="createForm.name"
                    placeholder="请输入技能名"
                    clearable
                  />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="显示名称" prop="displayName">
                  <el-input
                    v-model="createForm.displayName"
                    placeholder="请输入显示名称"
                    clearable
                  />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="分组" prop="roleNo">
                  <el-select
                    v-model="createForm.roleNo"
                    placeholder="请选择分组"
                    style="width: 100%"
                  >
                    <el-option
                      v-for="item in roleNoOptions"
                      :key="item.value"
                      :label="item.label"
                      :value="item.value"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item v-if="editingSkillId && versionOptions.length" label="版本" prop="versionId">
              <el-select
                v-model="selectedVersionId"
                placeholder="请选择版本"
                style="width: 100%"
                @change="handleVersionChange"
              >
                <el-option
                  v-for="v in versionOptions"
                  :key="v.id"
                  :label="v.versionNo"
                  :value="v.id"
                />
              </el-select>
            </el-form-item>

            <el-form-item label="技能描述" prop="description">
              <el-input
                v-model="createForm.description"
                type="textarea"
                :rows="3"
                placeholder="请输入 SKILL 技能描述"
                show-word-limit
                maxlength="500"
              />
            </el-form-item>

            <el-form-item label="操作指令" prop="instructions">
              <el-input
                v-model="createForm.instructions"
                type="textarea"
                :rows="5"
                placeholder="请输入操作指令"
              />
            </el-form-item>

            <el-form-item label="依赖的 MCP" prop="mcpServerId">
              <el-checkbox-group v-model="createForm.mcpServerId">
                <el-checkbox
                  v-for="mcp in servers"
                  :key="mcp.value"
                  :label="mcp.id"
                >
                  {{ mcp.displayName }}
                </el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <div class="form-actions">
              <el-button v-if="editingSkillId && versionOptions.length" class="delete-version-btn" @click="handleDeleteVersion">删除当前版本</el-button>
              <el-button v-if="editingSkillId" class="delete-skill-btn" @click="handleDeleteSkill">删除 SKILL</el-button>
              <el-button type="primary" class="submit-btn" @click="handleQuickSubmit">
                {{ editingSkillId ? '保存修改' : '提交创建' }}
              </el-button>
              <el-button class="reset-btn" @click="handleQuickReset">{{ editingSkillId ? '取消编辑' : '重置' }}</el-button>
            </div>
          </el-form>
        </div>
      </template>
    </div>
    <!-- 文件预览弹窗 -->
    <el-dialog v-if="fileViewVisible" v-model="fileViewVisible" title="文件预览" width="70%">
      <div class="dialog-content">
        <!-- Markdown 文件：使用 MarkdownContent 渲染 -->
        <MarkdownContent v-if="fileType === 'md' && fileBlob" :content="fileBlob" />
        <!-- JSON 文件：格式化后高亮显示 -->
        <pre v-else-if="fileType === 'json' && fileBlob" class="code-pre-view"><code ref="codeRef" class="language-json">{{ formattedJson(fileBlob) }}</code></pre>
        <!-- YAML 文件：高亮显示 -->
        <pre v-else-if="fileType === 'yaml' && fileBlob" class="code-pre-view"><code ref="codeRef" class="language-yaml">{{ fileBlob }}</code></pre>
        <!-- Python 文件：高亮显示 -->
        <pre v-else-if="fileType === 'py' && fileBlob" class="code-pre-view"><code ref="codeRef" class="language-python">{{ fileBlob }}</code></pre>
        <!-- 图片文件：直接展示 -->
        <div v-else-if="IMAGE_TYPES.includes(fileType) && fileBlob" class="image-preview">
          <img :src="imageSrc(fileBlob.dataUrl)" alt="文件预览" class="preview-image" />
        </div>
        <!-- Excel 文件：按 sheet 分 Tab 展示（内容由本地 XLSX 库生成，无 XSS 风险） -->
        <div v-else-if="EXCEL_TYPES.includes(fileType) && xlsxSheets.length" class="xlsx-preview">
          <el-tabs v-if="xlsxSheets.length > 1" v-model="activeSheetName">
            <el-tab-pane
              v-for="sheet in xlsxSheets"
              :key="sheet.name"
              :label="sheet.name"
              :name="sheet.name"
            >
              <!-- eslint-disable-next-line vue/no-v-html -->
              <div class="xlsx-sheet-content" v-html="sheet.html"></div>
            </el-tab-pane>
          </el-tabs>
          <!-- 只有一个 sheet 时无需 Tab，直接展示 -->
          <!-- eslint-disable-next-line vue/no-v-html -->
          <div v-else class="xlsx-sheet-content" v-html="xlsxSheets[0].html"></div>
        </div>
        <!-- 不支持的文件类型 -->
        <div v-else class="unsupported-tip">
          <el-empty description="暂不支持该文件类型的预览" />
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeMount, nextTick, watch } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import { Upload } from '@element-plus/icons-vue';
import {
  importPackage,
  mcpServers,
  createSkill,
  createVersionSkill,
  skillsList,
  skillPublish,
  skillPublishVersion,
  deleteSkill,
  deleteSkillVersion,
  skillBuilderSessions,
  skillPreviewFile,
  skillFindRoleList
} from "@/apis/skillWorkbench/index";
import MarkdownContent from '@/components/common/MarkdownContent.vue';
import Library from "./library.vue";
import * as XLSX from 'xlsx';
import { axiosApi } from '@/plugin/request';
import hljs from 'highlight.js';
// highlight.js 代码高亮主题样式
import 'highlight.js/styles/github.css';

// 模拟数据与状态
const hasStarted = ref(false);
const inputText = ref('');
const activeTab = ref('chat');
const showSkillLib = ref(false);
const draftRes = ref(null);
const skillListData = ref([]);
// 预览面板（会话创建模式）中依赖的 MCP，独立于快速创建表单
const draftMcpServerIds = ref([]);
const skillRoleNo = ref(''); // 会话创建页面分组选择
// draftRes.loop 为对象，key 为文件名/目录名，value 可能是嵌套对象（二级）或文件内容字符串
// 转换为 el-tree 数据：第一级 key 为节点，若 value 是对象且非空则其 key 作为第二级子节点
// 特殊处理：名为 skill 的目录，将其内部子文件平铺到根层级（与目录同级），并排到最下面
const loopTreeData = computed(() => {
  const loop = draftRes.value?.loop;
  if (!loop || typeof loop !== 'object' || Array.isArray(loop)) {
    return [];
  }
  const entries = Object.entries(loop);
  const skillEntry = entries.find(([name]) => name === 'skill');
  const otherEntries = entries.filter(([name]) => name !== 'skill');
  // skill 放最后，其余按原顺序在前
  const ordered = skillEntry ? [...otherEntries, skillEntry] : otherEntries;
  
  const nodes = [];
  ordered.forEach(([fileName, value]) => {
    const isObjectValue = value && typeof value === 'object' && !Array.isArray(value);
    // skill 目录：内部子文件平铺到根层级，与其他目录同级
    if (fileName === 'skill' && isObjectValue) {
      Object.keys(value).forEach((childName) => {
        nodes.push({ label: childName });
      });
      return;
    }
    // 其他目录/文件：保持原有两级结构
    const node = { label: fileName };
    if (isObjectValue) {
      // 若为对象，则说明非叶子节点，不是文件名而是目录
      const children = Object.keys(value).map((childName) => ({
        label: childName,
        filePath: value[childName]
      }));
      if (children.length) {
        node.children = children;
      }
    } else {
      // 若非对象，则为文件地址
      node.filePath = value;
    }
    nodes.push(node);
  });
  return nodes;
});

// 判断 suggestedName 是否已存在于 skills 列表中
const isExistingSkill = computed(() => {
  if (!draftRes.value?.suggestedName) {
    return false;
  }
  return skillListData.value.some((s) => s.name === draftRes.value.suggestedName);
});

// ZIP 导入相关
const zipInputRef = ref(null);

// 点击 ZIP 导入按钮，触发文件选择
const handleZipImport = () => {
  zipInputRef.value?.click();
};

// 文件选择后的处理
const onZipFileChange = (e) => {
  const file = e.target.files?.[0];
  if (!file) {
    return;
  }
  ElMessage.info(`已选择 ZIP 文件：${file.name}`);
  const data = new FormData();
  data.append('file', file);
  importPackage(data)
    .then((res) => {
      ElMessage.success('上传成功！');
      draftRes.value = res;
    })
    .catch((err) => {
      ElMessage.error(err.response.data.detail);
    });
  // 重置 input，允许重复选择同一文件
  e.target.value = '';
};

// 发送对话内容：调用 skillBuilderSessions 接口，出参处理与 ZIP 导入一致
const handleSend = () => {
  if (!inputText.value?.trim()) {
    ElMessage.warning('请输入需求描述');
    return;
  }
  skillBuilderSessions({ initialMessage: inputText.value })
    .then((res) => {
      draftRes.value = res;
    })
    .catch((err) => {
      ElMessage.error(err.response.data.detail);
    });
};

// 快速创建表单
const quickFormRef = ref(null);
const createForm = reactive({
  skillType: '',
  name: '',
  roleNo: '',
  displayName: '',
  description: '',
  instructions: '',
  mcpServerId: []
});

const quickFormRules = {
  skillType: [{ required: true, message: '请选择 SKILL 类型', trigger: 'change' }],
  name: [{ required: true, message: '请选择技能名', trigger: 'change' }],
  roleNo: [{ required: true, message: '请选择分组', trigger: 'change' }],
  displayName: [{ required: true, message: '请输入显示名称', trigger: 'blur' }],
  description: [{ required: true, message: '请输入技能描述', trigger: 'blur' }],
  instructions: [{ required: true, message: '请输入操作指令', trigger: 'blur' }]
};

// 选项数据
const skillTypeOptions = [
  { label: '主控流程', value: 'orchestrator' },
  { label: '能力模块', value: 'capability' },
];

// 分组选项数据
const roleNoOptions = ref([]);

// 从技能库点击编辑，切换到快速创建/编辑 tab 并填入数据
const editingSkillId = ref(null);
const markdown = ref("");
const changeNote = ref("");
// 当前编辑 skill 的版本选项（label: versionNo, value: id）
const versionOptions = ref([]);
// 选中的版本 id，变化时同步刷新 markdown
const selectedVersionId = ref(null);

// 版本切换：重新取对应版本的 markdown，并同步到表单操作指令与 markdown 引用处
const handleVersionChange = (versionId) => {
  const v = versionOptions.value.find((item) => item.id === versionId);
  if (!v) {
    return;
  }
  markdown.value = v.markdown ?? "";
  createForm.instructions = markdown.value;
};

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

// 获得分组选项
async function getRoleList() {
  roleNoOptions.value = [];
  const res = await skillFindRoleList();
  let list = res && res.result && typeof res.result === 'object' ? Object.keys(res.result).map(key => ({ label: res.result[key], value: key})) : [];
  roleNoOptions.value = list || [];
}

async function create() {
  const content = `---\nname: ${createForm.name}\ndescription: ${createForm.description}\n---\n\n${createForm.instructions}`;
  try {
    await createSkill({
      name: createForm.name,
      displayName: createForm.displayName,
      description: createForm.description,
      roleNo: createForm.roleNo,
      skillType: createForm.skillType,
      markdown: content,
      publish: true,
      mcpServerIds: createForm.mcpServerId,
    });
    ElMessage.success('SKILL 创建成功！');
    Object.assign(createForm, {
      name: "",
      displayName: "",
      description: "",
      roleNo: '',
      skillType: "capability",
      instructions: "",
      mcpServerId: [],
    });
  } catch (reason) {
    // 创建失败，保留表单内容以便用户重试
  }
}

// 重置处理（编辑模式下点击"取消编辑"会回到技能库页面）
const handleQuickReset = () => {
  const wasEditing = Boolean(editingSkillId.value);
  editingSkillId.value = null;
  versionOptions.value = [];
  selectedVersionId.value = null;
  quickFormRef.value?.resetFields();
  Object.assign(createForm, {
    skillType: '',
    name: '',
    roleNo: '',
    displayName: '',
    description: '',
    instructions: '',
    mcpServerId: []
  });
  if (wasEditing) {
    showSkillLib.value = true;
  }
};

// 切换标签时关闭技能库视图，回到对应页面
const handleTabClick = async (tab) => {
  activeTab.value = tab;
  showSkillLib.value = false;
  if (tab === 'chat') {
    // 切回会话创建模式时清空预览面板 MCP 勾选
    // draftMcpServerIds.value = [];
  } else {
    handleQuickReset();
  }
};

async function publishVersion() {
  try {
    await createVersionSkill({
      skillId: editingSkillId.value,
      markdown: createForm.instructions,
      changeNote: changeNote.value,
      publish: true,
      mcpServerIds: createForm.mcpServerId,
    });
    ElMessage.success('SKILL 更新成功！');
  } catch (reason) {
    // 发布新版本失败，保留当前内容以便用户重试
  }
}

// 提交处理
const handleQuickSubmit = () => {
  quickFormRef.value?.validate((valid) => {
    if (valid) {
      if (editingSkillId.value) {
        publishVersion();
      } else {
        create();
      }
      showSkillLib.value = true;
      console.log('提交数据:', { editingSkillId: editingSkillId.value, ...createForm });
    } else {
      ElMessage.warning('请完善表单信息');
    }
  });
};

// 提交预览面板中的 draftMarkdown
const handleDraftSubmit = async () => {
  if (!draftRes.value?.draftMarkdown) {
    ElMessage.warning('请先输入 SKILL.md 内容');
    return;
  }
  // 若为新发布的skill，需要选择分组
  if (!isExistingSkill.value && !skillRoleNo.value) {
    ElMessage.warning('请先选择分组');
    return;
  }
  let params = {
    id: draftRes.value.id,
    name: draftRes.value.suggestedName,
    displayName: draftRes.value.suggestedDisplayName,
    description: draftRes.value.suggestedDescription,
    skillType: draftRes.value.suggestedSkillType,
    markdown: draftRes.value?.draftMarkdown,
    mcpServerIds: draftMcpServerIds.value,
  }

  const existingSkill = isExistingSkill.value
    ? skillListData.value.find((s) => s.name === draftRes.value.suggestedName)
    : null;

  try {
    if (existingSkill) {
      await skillPublishVersion({ ...params, existingSkillId: existingSkill.id });
    } else {
      params.roleNo = skillRoleNo.value;
      await skillPublish(params);
    }
    ElMessage.success('SKILL 发布成功！');
    loadSkills().catch(() => {});
  } catch (reason) {
    ElMessage.error(reason?.message || 'SKILL 发布失败');
  }
};

// 从技能库点击编辑，切换到快速创建/编辑 tab 并填入数据
const handleEditFromLibrary = async (skill) => {
  console.log(skill)
  activeTab.value = 'quick';
  showSkillLib.value = false;
  editingSkillId.value = skill.id;
  const version = skill ? latestPublishedVersion(skill) : null;
  markdown.value = version?.markdown ?? "";
  // 填充版本选项并默认选中当前最新版本
  versionOptions.value = (skill.versions || []).map((v) => ({
    id: v.id,
    versionNo: "V" + v.versionNo,
    markdown: v.markdown,
  }));
  selectedVersionId.value = version?.id ?? null;
  Object.assign(createForm, {
    skillType: skill.skillType || '',
    name: skill.name || '',
    roleNo: skill.roleNo || '',
    displayName: skill.displayName || '',
    description: skill.description || '',
    instructions: markdown.value,
    // mcpRequirements 中每项含 id 字段，直接取出来作为勾选值
    mcpServerId: (skill.mcpRequirements || []).map((req) => req.mcpServerId),
  });
  console.log(createForm)
};

// 删除版本：二次确认后调用 deleteSkillVersion，成功后退出编辑回到技能库
const handleDeleteVersion = () => {
  const versionId = selectedVersionId.value;
  if (!versionId) {
    ElMessage.warning('请先选择要删除的版本');
    return;
  }
  ElMessageBox.confirm(
    '确定删除该版本吗？删除后不可恢复。',
    '删除版本',
    { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
  )
    .then(async () => {
      try {
        await deleteSkillVersion({ skillId: editingSkillId.value, versionId });
        ElMessage.success('版本删除成功！');
        showSkillLib.value = true;
        handleQuickReset();
        loadSkills().catch(() => {});
      } catch (reason) {
        ElMessage.error(reason?.message || '版本删除失败');
      }
    })
    .catch(() => {});
};

// 删除 SKILL：二次确认后调用 deleteSkill，成功后退出编辑回到技能库
const handleDeleteSkill = () => {
  ElMessageBox.confirm(
    '确定删除该 SKILL 吗？删除后其所有版本均不可恢复。',
    '删除 SKILL',
    { confirmButtonText: '确定', cancelButtonText: '取消', type: 'warning' }
  )
    .then(async () => {
      try {
        await deleteSkill({ skillId: editingSkillId.value });
        ElMessage.success('SKILL 删除成功！');
        showSkillLib.value = true;
        handleQuickReset();
        loadSkills().catch(() => {});
      } catch (reason) {
        ElMessage.error(reason?.message || 'SKILL 删除失败');
      }
    })
    .catch(() => {});
};

const servers = ref([]);
async function load() {
  const res = await mcpServers();
  servers.value = res ?? [];
}

async function loadSkills() {
  const res = await skillsList();
  skillListData.value = res ?? [];
}

// 预览弹窗
const fileViewVisible = ref(false);
const fileType = ref('');
const fileBlob = ref('');

// 图片文件类型集合
const IMAGE_TYPES = ['png', 'jpg', 'jpeg', 'gif', 'bmp', 'webp', 'svg'];

// Excel 文件类型集合
const EXCEL_TYPES = ['xlsx', 'xls'];

// xlsx 解析后的 sheet 列表：[{ name, html }]
const xlsxSheets = ref([]);
// 当前激活的 sheet 名称
const activeSheetName = ref('');

// 图片预览 src：兼容 base64 字符串、data URI 和普通 URL
const imageSrc = (raw) => {
  if (!raw) {
    return '';
  }
  // 已是 data URI 或 http(s) URL，直接使用
  if (raw.startsWith('data:') || raw.startsWith('http')) {
    return raw;
  }
  // 纯 base64 字符串，按图片类型拼接 data URI
  const mimeMap = { png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', gif: 'image/gif', bmp: 'image/bmp', webp: 'image/webp', svg: 'image/svg+xml' };
  const mime = mimeMap[fileType.value] || 'image/png';
  return `data:${mime};base64,${raw}`;
};

// JSON 文件：尝试格式化美化，失败则原样返回
const formattedJson = (raw) => {
  if (!raw) {
    return '';
  }
  try {
    return JSON.stringify(JSON.parse(raw), null, 2);
  } catch {
    return raw;
  }
};


// 代码预览区 ref，用于手动触发 highlight.js 高亮
const codeRef = ref(null);

// 弹窗打开且内容就绪后，手动对 <code> 元素执行语法高亮
const highlightCode = () => {
  // 双重 nextTick：第一轮等 el-dialog 内容渲染，第二轮等 v-if/v-else-if 分支 DOM 挂载
  nextTick(() => {
    nextTick(() => {
      const el = codeRef.value;
      if (!el) {
        console.warn('[文件预览] codeRef 未找到，无法高亮');
        return;
      }
      // 清除之前高亮残留的标记，避免重复高亮失效
      el.className = el.className.replace(/\bhljs\b/g, '').trim();
      el.removeAttribute('data-highlighted');
      try {
        hljs.highlightElement(el);
      } catch (e) {
        console.warn('[文件预览] 语法高亮失败:', e);
      }
    });
  });
};

// 弹窗打开时触发高亮
watch(fileViewVisible, (visible) => {
  if (visible) {
    highlightCode();
  }
});

// 文件结构树点击
const handleNodeClick = (data, node, comp) => {
  if (node?.isLeaf) {
    // 若为叶子节点(文件)，打开预览弹窗
    if (node?.data?.label && node?.data?.filePath) {
      const type = node.data.label.split('.').pop(); // 获得文件后缀
      // 清空上一次 xlsx 解析结果，避免残留
      xlsxSheets.value = [];
      activeSheetName.value = '';
      // Excel 文件：后端返回二进制字节流，需以 arraybuffer 方式请求并用 XLSX 解析为 HTML 表格
      if (EXCEL_TYPES.includes(type)) {
        axiosApi({
          method: 'get',
          url: '/api/v1/skills/previewFile',
          params: { path: node.data.filePath },
          responseType: 'arraybuffer',
        })
          .then((arrayBuffer) => {
            if (!arrayBuffer || arrayBuffer.byteLength === 0) {
              ElMessage.warning('文件内容为空');
              return;
            }
            // 解析 workbook，每个 sheet 转为 HTML 表格
            const workbook = XLSX.read(arrayBuffer, { type: 'array' });
            const sheets = workbook.SheetNames.map((name) => ({
              name,
              html: XLSX.utils.sheet_to_html(workbook.Sheets[name], { id: 'xlsx-sheet-' + name }),
            }));
            xlsxSheets.value = sheets;
            activeSheetName.value = sheets.length ? sheets[0].name : '';
            fileType.value = type;
            fileBlob.value = '';
            fileViewVisible.value = true;
          })
          .catch((err) => {
            console.error('[文件预览] Excel 请求失败:', err);
            ElMessage.error('Excel 文件加载失败');
          });
      } else {
        // 其他几种类型的处理
        skillPreviewFile({ path: node.data.filePath })
          .then(res => {
            if (res) {
              // res 是 res.data 整体，可能为 { success, result, ... } 结构或纯文本
              // 若 res 是对象且含 result 字段，取 result；否则直接用 res
              const content = (res && typeof res === 'object' && 'result' in res) ? res.result : res;
              fileType.value = type;
              fileBlob.value = content ?? '';
              fileViewVisible.value = true;
            }
          }).catch(err => {
            console.error('[文件预览] 请求失败:', err); 
          });
      }
    }
  }
};

onBeforeMount(() => {
  getRoleList();
});

onMounted(() => {
  load().catch((reason) => {
    ElMessage.error(reason?.message || "加载 SKILL 列表失败");
  });
  loadSkills().catch(() => {});
});
</script>

<style scoped lang="scss">
/* CSS 变量定义 */
:root {
  --color-primary-start: #4facfe;
  --color-primary-end: #00f2fe;
  --color-bg-page: #f5f7fa;
  --color-bg-panel: #ffffff;
  --color-text-main: #1f2329;
  --color-text-secondary: #646a73;
  --color-border: #dcdfe6;
}

.skill-workbench-container {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 72px);
  background-color: var(--color-bg-page);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  overflow: hidden;
}

/* 顶部 Header 样式 */
.workbench-header {
  display: flex;
  flex-direction: column;
  padding: 16px 24px 0;
  background-color: var(--color-bg-panel);
  flex-shrink: 0;
  gap: 12px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 24px;
}

.header-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.title-section {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-right: 16px;
}

.header-icon {
  font-size: 24px;
  color: #409eff;
}

.page-title {
  font-size: 20px;
  color: #409eff;
  margin: 0;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.action-group {
  display: flex;
  align-items: center;
  gap: 12px;
}

/* 选项卡样式 */
.tab-group {
  display: flex;
  align-items: center;
  border: 1px solid rgba(31,49,68,0.15);
  border-radius: 8px;
}

.tab-item {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 48px;
  padding: 0 20px;
  font-size: 16px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.3s;
  color: rgba(31, 49, 68, 0.85);
  background: rgba(255,255,255,0.65);
  user-select: none;
}

.tab-item:hover {
  color: #409eff;
  background: #ecf5ff;
}

.tab-item.active {
  background: linear-gradient(104deg, #7F85F4 0%, #0093E8 50%, #80D0C7 100%);
  color: rgba(255, 255, 255, 0.85);
  font-weight: 500;
  border-color: transparent;
  box-shadow: 0 4px 12px rgba(79, 172, 254, 0.3);
}

.tab-item.active:hover {
  opacity: 0.9;
}

.tab-icon {
  width: 24px;
  height: 24px;
  display: block;
}

/* 相邻按钮之间去掉中间的线（边框） */
.tab-item + .tab-item {
  margin-left: -1px;
}

/* 当相邻按钮中有一个处于选中状态时，去掉它们之间相连的线 */
.tab-item.active + .tab-item,
.tab-item + .tab-item.active {
  margin-left: 0;
}

.helper-text {
  font-size: 14px;
  color: var(--color-text-secondary);
  margin-left: 16px;
  white-space: nowrap;
}

.btn-skill-lib {
  border: none;
  color: #1677FF;
  background: url('../../assets/images/skillWorkbench/jnkkp.png') no-repeat center;
  background-size: 100% 100%;
  width: 160px;
  height: 48px;
  padding: 0;
  border-radius: 8px !important;
  font-size: 16px;
}

/* 技能库视图容器 */
.skill-library-wrapper {
  flex: 1;
  display: flex;
  padding: 24px;
  overflow: hidden;
}

/* 主内容区域布局 */
.main-content-wrapper {
  flex: 1;
  display: flex;
  padding: 24px;
  gap: 24px;
  overflow: hidden;
}

/* 左侧交互面板 */
.interaction-panel {
  flex: 1;
  background: var(--color-bg-panel);
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  padding: 40px;
  position: relative;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.05);
  overflow-y: auto;
  background: #fff;
}

/* 右上角 ZIP 导入按钮 */
.zip-import-btn {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 10;
  font-size: 14px;
}

.welcome-state {
  text-align: center;
  margin-bottom: 40px;
  flex-shrink: 0;
}

.skill-logo {
  width: 100px;
  height: 100px;
  margin-bottom: 16px;
  object-fit: contain;
  margin-top: 113px;
}

.main-question {
  font-size: 28px;
  font-weight: 600;
  color: var(--color-text-main);
  margin: 0 0 8px 0;
}

.sub-desc {
  font-size: 16px;
  color: var(--color-text-secondary);
  line-height: 1.6;
  max-width: 600px;
  margin: 0 auto;
}

/* 输入框区域 */
.input-area-container {
  position: relative;
  width: 100%;
  max-width: 800px;
  margin: 0 auto;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.custom-textarea :deep(.el-textarea__inner) {
  border-radius: 12px;
  border: 1px solid #e4e7ed;
  padding: 16px;
  font-size: 15px;
  line-height: 1.6;
  resize: none;
  box-shadow: 0 2px 8px rgba(0,0,0,0.02);
  transition: all 0.3s;
}

.custom-textarea :deep(.el-textarea__inner):focus {
  border-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.1);
}

.input-actions {
  position: absolute;
  bottom: 63px;
  right: 16px;
}

.send-btn {
  width: 32px;
  height: 32px;
  display: block;
  cursor: pointer;
  transition: transform 0.3s;
}

.send-btn:hover {
  transform: translateY(-2px);
}

/* 右侧预览面板 */
.preview-panel {
  width: 400px;
  background: var(--color-bg-panel);
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.05);
  flex-shrink: 0;
  background: #fff;
  overflow-y: auto;
}

.empty-state-content {
  text-align: center;
  color: var(--color-text-secondary);
}

.empty-title {
  font-size: 16px;
  margin-bottom: 8px;
}

.empty-subtitle {
  font-size: 16px;
}

/* 预览面板内容区（导入成功后显示） */
.draft-preview-content {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  padding: 24px;
  box-sizing: border-box;
}

.draft-textarea :deep(.el-textarea__inner) {
  border-radius: 8px;
  border: 1px solid #e4e7ed;
  padding: 12px;
  font-size: 13px;
  line-height: 1.5;
  resize: none;
  font-family: monospace;
}

.draft-textarea :deep(.el-textarea__inner):focus {
  border-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.1);
}

/* 文件树查看区 */
.draft-file-tree {
  margin-bottom: 16px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px;
  min-height: 160px;
  overflow-y: auto;
}

.file-tree-title {
  font-size: 13px;
  font-weight: 500;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
}

.file-tree {
  background: transparent;
  font-size: 13px;
}

.draft-mcp-item :deep(.el-form-item__label) {
  font-weight: 500;
  color: var(--color-text-secondary);
  font-size: 14px;
  line-height: 1.4;
  margin-top: 16px;
}

.draft-mcp-item.is-required :deep(.el-form-item__label::before) {
  content: none;
}

.role-no-item {
  margin-top: 16px;
}

.role-no-item :deep(.el-form-item__label) {
  font-weight: 500;
  color: var(--color-text-secondary);
  font-size: 14px;
  line-height: 1.4;
  margin-top: 16px;
}

.draft-actions {
  margin-top: 16px;
  display: flex;
  justify-content: center;
}

.draft-actions .submit-btn {
  height: 36px;
  font-size: 14px;
  background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%);
  border: none;
  border-radius: 8px;
  margin-bottom: 16px;
}

.draft-actions .submit-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(79, 172, 254, 0.4);
}

/* 快速创建面板 */
.quick-create-panel {
  flex: 1;
  background: var(--color-bg-panel);
  border-radius: 12px;
  padding: 32px 40px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.05);
  overflow-y: auto;
  background: #fff;
}

.quick-create-form {
  max-width: 900px;
  margin: 0 auto;
}

.form-section-title {
  font-size: 20px;
  font-weight: 600;
  color: var(--color-text-main);
  margin-bottom: 32px;
  text-align: center;
}

:deep(.el-form-item__label) {
  font-weight: 500;
  color: var(--color-text-secondary);
  margin-bottom: 8px;
  font-size: 14px;
  line-height: 1.4;
}

:deep(.el-input__wrapper),
:deep(.el-textarea__inner) {
  border-radius: 8px;
  border: 1px solid #e4e7ed;
  box-shadow: none;
  transition: all 0.3s;
}

:deep(.el-input__wrapper:hover),
:deep(.el-textarea__inner:hover) {
  border-color: #409eff;
}

:deep(.el-input__wrapper.is-focus),
:deep(.el-textarea__inner:focus) {
  border-color: #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.1);
}

:deep(.el-select .el-input__wrapper) {
  border-radius: 8px;
}

:deep(.el-checkbox__input.is-checked .el-checkbox__inner) {
  background-color: #409eff;
  border-color: #409eff;
}

:deep(.el-checkbox__input.is-checked + .el-checkbox__label) {
  color: #409eff;
}

.form-actions {
  margin-top: 40px;
  display: flex;
  justify-content: center;
  gap: 16px;
}

.submit-btn {
  width: 200px;
  height: 44px;
  font-size: 16px;
  font-weight: 500;
  background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%);
  border: none;
  border-radius: 8px;
  transition: all 0.3s ease;
}

.submit-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(79, 172, 254, 0.4);
}

.submit-btn:active {
  transform: translateY(0);
}

.reset-btn {
  width: 120px;
  height: 44px;
  font-size: 16px;
  border-radius: 8px;
}

.delete-skill-btn,
.delete-version-btn {
  height: 44px;
  padding: 0 20px;
  font-size: 14px;
  border-radius: 8px;
  color: #f56c6c;
  border-color: rgba(245, 108, 108, 0.4);
}

.delete-skill-btn:hover,
.delete-version-btn:hover {
  color: #fff;
  background-color: #f56c6c;
  border-color: #f56c6c;
}

/* 响应式调整 */
@media (max-width: 1200px) {
  .preview-panel {
    display: none;
  }
}

/* 文件预览弹窗 */
.dialog-content {
  max-height: 600px;
  overflow-y: auto;
  :deep(.markdown-content){
    font-size: 15px;
    min-width: 0;
    line-height: 1.8;
    overflow-x: auto;
    color: #1f2329;
    word-wrap: break-word;

    .ui-icon {
      width: 14px;
      height: 14px;
    }

    // ── 标题层级：字号递减 + 粗体 + 间距 ──
    h1 {
      font-size: 24px;
      font-weight: 700;
      margin: 0.8em 0 0.5em;
      padding-bottom: 0.3em;
      border-bottom: 1px solid #eaecef;
      line-height: 1.4;
    }

    h2 {
      font-size: 20px;
      font-weight: 600;
      margin: 0.8em 0 0.4em;
      padding-bottom: 0.3em;
      border-bottom: 1px solid #eaecef;
      line-height: 1.4;
    }

    h3 {
      font-size: 18px;
      font-weight: 600;
      margin: 0.7em 0 0.3em;
      line-height: 1.4;
    }

    h4 {
      font-size: 16px;
      font-weight: 600;
      margin: 0.6em 0 0.3em;
      line-height: 1.4;
    }

    h5 {
      font-size: 15px;
      font-weight: 600;
      margin: 0.6em 0 0.3em;
      line-height: 1.4;
    }

    h6 {
      font-size: 14px;
      font-weight: 600;
      color: #646a73;
      margin: 0.6em 0 0.3em;
      line-height: 1.4;
    }

    // ── 段落 ──
    p {
      margin: 0.6em 0;
    }

    // ── 行内代码 ──
    code {
      font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
      font-size: 0.9em;
      background: rgba(175, 184, 193, 0.2);
      border-radius: 4px;
      padding: 0.15em 0.4em;
    }

    // 代码块内的 code 不加背景
    pre code {
      background: transparent;
      padding: 0;
      font-size: 13px;
    }

    // ── 代码块 ──
    pre {
      max-width: 100%;
      padding: 12px;
      overflow: auto;
      background: #263a57;
      border-radius: 7px;
      color: #e6efff;
      margin: 0.6em 0;
      font-size: 13px;
      line-height: 1.6;
    }

    // ── 链接 ──
    a {
      color: #329bc6;
      text-decoration: none;
    }

    a:hover {
      text-decoration: underline;
    }

    // ── 表格 ──
    table {
      width: 100%;
      display: table;
      border-collapse: collapse;
      table-layout: auto;
      margin: 0.6em 0;
      font-size: 14px;
    }

    th {
      padding: 8px 12px;
      border: 1px solid #dce7f8;
      background: #f6f8fa;
      font-weight: 600;
      text-align: left;
      white-space: normal;
      word-break: break-word;
    }

    td {
      padding: 8px 12px;
      border: 1px solid #dce7f8;
      white-space: normal;
      word-break: break-word;
    }

    tr:nth-child(even) td {
      background: #fafbfc;
    }

    // ── 引用块 ──
    blockquote {
      border-left: 4px solid #dfe2e5;
      padding: 0.4em 0 0.4em 1em;
      margin: 0.6em 0;
      color: #646a73;
      background: #f9f9f9;
    }

    // ── 有序列表：编号 + 逐级缩进 ──
    ol {
      list-style: decimal !important;
      list-style-position: outside;
      padding-left: 2em;
      margin: 0.6em 0;
    }

    // ── 无序列表：实心圆点 + 逐级缩进 ──
    ul {
      list-style: disc !important;
      list-style-position: outside;
      padding-left: 2em;
      margin: 0.6em 0;
    }

    // li 必须显式覆盖全局 li{list-style:none}，否则编号/符号不显示
    li {
      list-style: inherit !important;
      margin: 0.25em 0;
      line-height: 1.8;
    }

    // 嵌套列表：每层缩进 + 差异化符号
    li > ul,
    li > ol {
      margin: 0.25em 0;
      padding-left: 1.5em;
    }

    // 二级无序 → 空心圆
    ul ul {
      list-style: circle !important;
    }

    // 三级无序 → 方形
    ul ul ul {
      list-style: square !important;
    }

    // 嵌套有序保持数字
    ol ol {
      list-style: lower-alpha !important;
    }

    ol ol ol {
      list-style: lower-roman !important;
    }

    // ── 水平分割线 ──
    hr {
      border: none;
      border-top: 1px solid #eaecef;
      margin: 1em 0;
    }

    // ── 图片 ──
    img {
      max-width: 100%;
      height: auto;
    }

    // ── 强调 ──
    strong {
      font-weight: 600;
    }

    em {
      font-style: italic;
    }
  }
}

/* 代码文件预览（json/yaml/py） */
.code-pre-view {
  margin: 0;
  padding: 16px;
  background: #f6f8fa;
  border-radius: 8px;
  overflow: auto;
  font-size: 13px;
  line-height: 1.6;

  code {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    background: transparent;
    padding: 0;
  }
}

/* 图片预览 */
.image-preview {
  display: flex;
  justify-content: center;
  align-items: center;

  .preview-image {
    max-width: 100%;
    max-height: 560px;
    object-fit: contain;
    border-radius: 8px;
  }
}

/* Excel 文件预览 */
.xlsx-preview {
  overflow: auto;

  // Element Plus 2.9.x 的 el-tabs DOM 顺序为 [content, header]，
  // 靠 flex 布局视觉排列；全局 tabs.scss 改成 column 后 header 被推到底部。
  // 此处用 order 强制 header 在上、content 在下。
  :deep(.el-tabs) {
    display: flex;
    flex-direction: column;
  }

  :deep(.el-tabs__header) {
    order: -1;
    margin-bottom: 16px;
    border-bottom: 1px solid #e4e7ed;
  }

  :deep(.el-tabs__content) {
    order: 0;
  }

  :deep(.el-tabs__nav-wrap) {
    padding: 0 4px;
  }

  :deep(.el-tabs__nav) {
    border: none !important;
    gap: 6px;
  }

  :deep(.el-tabs__item) {
    height: 26px;
    line-height: 26px;
    padding: 0 11px;
    font-size: 11px;
    color: #909399;
    border: none !important;
    border-radius: 13px;
    background: #f4f4f5;
    transition: all 0.2s ease;
    margin-right: 5px;

    &:hover {
      color: #409eff;
      background: #ecf5ff;
    }

    &.is-active {
      color: #409eff;
      background: #e0edff;
      font-weight: 500;
    }
  }

  :deep(.el-tabs__active-bar) {
    display: none;
  }

  :deep(.xlsx-sheet-content) {
    overflow-x: auto;
  }

  :deep(table) {
    width: 100%;
    border-collapse: collapse;
    border-spacing: 0;
    font-size: 13px;
    table-layout: auto;
    border: 1px solid #c0c4cc;
  }

  :deep(td),
  :deep(th) {
    border: 1px solid #c0c4cc;
    padding: 6px 10px;
    white-space: nowrap;
    text-align: left;
    word-break: break-word;
  }

  :deep(th) {
    background: #409eff;
    font-weight: 600;
    color: #fff;
  }

  :deep(tr:nth-child(even) td) {
    background: #fafbfc;
  }

  :deep(tr:hover td) {
    background: #ecf5ff;
  }

  /* XLSX 生成的表格首行可能是 td 而非 th，需放在最后确保表头样式不被斑马纹/hover 覆盖 */
  :deep(tr:first-child td) {
    background: #409eff !important;
    font-weight: 600;
    color: #fff !important;
  }
}

/* 不支持的文件类型提示 */
.unsupported-tip {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 40px 0;
}
</style>
