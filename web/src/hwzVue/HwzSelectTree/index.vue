<template>
  <div>
    <hz-select
      v-model="value1"
      clearable
      :disabled="disabled"
      :loading="loading"
      :filterable="filterable"
      @clear="clearTree"
    >
      <hz-option key="hwz" style="height: unset; padding: 0" :value="undefined">
        <hz-tree
          ref="tree"
          node-key="id"
          class="el-scrollbar__wrap"
          highlight-current
          :data="treeData1"
          :props="props"
          :current-node-key="visible"
          :default-expanded-keys="defaultExpanded"
          :show-checkbox="multi"
          :check-strictly="strictly"
          @node-click="handleNodeClick"
          @check-change="handleCheckChange"
        />
      </hz-option>
    </hz-select>
  </div>
</template>

<script setup>
import { ref, computed, watch, nextTick, onBeforeMount } from "vue";

const props = defineProps({
  // 双向绑定的值(单选时为字符串id，多选时为数组id)
  value: [String, Array],
  // 获取树的数据的接口，和treeData仅存在一种获取方式
  getNodeUrl: {
    type: Function,
  },
  // 本地树的数据传入，和treeData仅存在一种获取方式
  treeData: {
    type: Array,
    default: () => [],
  },
  // 异步请求参数
  params: {
    type: Object,
    default: () => {},
  },
  // 是否可筛选
  filterable: {
    type: Boolean,
    default: true,
  },
  // 是否多选模式
  multi: {
    type: Boolean,
    default: false,
  },
  // 是否严格模式(父子不关联)
  strictly: {
    type: Boolean,
    default: false,
  },
  disabled: Boolean,
  // 树形组件配置项
  props: {
    type: Object,
    default: () => ({
      label: "name",
      children: "children",
    }),
  },
});

const emit = defineEmits(["change", "input", "fieldReset"]);

// 存储选择器的数据
const value1 = ref("");
// 树的当前选中节点
const visible = ref(undefined);
// 当前默认展开节点
const defaultExpanded = ref([]);
// 树的数据
const treeData1 = ref([]);
const loading = ref(false);
const tree = ref(null);

const clearTree = () => {
  value1.value = "";
  visible.value = undefined;
  defaultExpanded.value = [];
  if (props.multi) {
    tree.value.setCheckedKeys([]);
    emit("input", []);
  } else {
    tree.value.setCurrentKey(null);
    emit("input", "");
  }
  emit("change", props.multi ? [] : "");
};

const handleNodeClick = (data) => {
  if (props.multi) {
    return;
  }
  value1.value = data[props.label];
  visible.value = data.id;
  emit("input", data.id);
  emit("change", data.id);
};

const handleCheckChange = () => {
  const nodes = tree.value.getCheckedNodes();
  const ids = nodes.map((item) => item.id);
  value1.value = nodes.map((item) => item[props.label]).join(", ");
  emit("input", ids);
  emit("change", ids);
};

const setSelected = (value) => {
  if (!value) {
    return;
  }
  nextTick(() => {
    if (props.multi) {
      const ids = Array.isArray(value) ? value : value.split(",");
      defaultExpanded.value = ids;
      tree.value.setCheckedKeys(ids);
      const nodes = tree.value.getCheckedNodes();
      value1.value = nodes.map((node) => node[props.label]).join(", ");
    } else {
      visible.value = value;
      defaultExpanded.value = [value];
      tree.value.setCurrentKey(value);
      const node = tree.value.getCurrentNode();
      value1.value = node ? node[props.label] : "";
    }
  });
};

const loadData = () => {
  if (props.treeData && props.treeData.length) {
    treeData1.value = props.treeData;
    setSelected(props.value);
  } else if (props.getNodeUrl) {
    loading.value = true;
    props
      .getNodeUrl(props.params)
      .then((res) => {
        treeData1.value = res || [];
        setSelected(props.value);
      })
      .finally(() => {
        loading.value = false;
      });
  }
};

watch(
  () => props.value,
  (newVal) => {
    if (treeData1.value?.length) {
      setSelected(newVal);
    }
  },
  { immediate: true },
);

watch(
  () => props.treeData,
  (newVal) => {
    if (newVal && newVal.length) {
      treeData1.value = newVal;
      setSelected(props.value);
    }
  },
  { immediate: true },
);

onBeforeMount(() => {
  loadData();
});
</script>

<style scoped lang="scss">
:deep(.el-checkbox .el-checkbox__input) {
  .el-checkbox__inner {
    border-color: #cddbee;
  }
  &.is-indeterminate .el-checkbox__inner::before {
    top: 6px;
  }
}

:deep(.el-tree) {
  .el-tree-node.is-current > .el-tree-node__content > .el-tree-node__label {
    color: #1b6bef;
    font-weight: bold;
  }
}
:deep(.el-input__inner) {
  overflow: hidden;
  word-wrap: normal;
  white-space: nowrap;
  text-overflow: ellipsis;
}
</style>
