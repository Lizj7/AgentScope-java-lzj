<template>
  <div>
    <hz-select
      v-model="value1"
      clearable
      :disabled="disabled"
      :loading="loading"
      :filterable="filterable"
      :filter-method="filterMethod"
      v-on="listeners"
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
          :filter-node-method="filterNode"
          @node-click="handleNodeClick"
          @check-change="handleCheckChange"
        />
      </hz-option>
    </hz-select>
  </div>
</template>

<script setup>
import * as Vue from "vue";
import HzFormMixins from "../HzFormMixins.js";
const { ref, computed, onMounted, nextTick } = Vue;
defineOptions({
  name: "HwzFormSelectTree",
});
const props = defineProps({
  // 获取树的数据的接口，和treeData仅存在一种获取方式
  getNodeUrl: {
    type: Function,
  },
  // 本地树的数据传入，和treeData仅存在一种获取方式
  treeData: {
    type: Array,
    default: () => [],
  },
  params: {
    type: Object,
    required: false,
    default: () => {},
  },
  filterable: {
    type: Boolean,
    default: true,
  },
  multi: {
    type: Boolean,
    default: false,
  },
  strictly: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits(["change", "input", "fieldReset"]);

// 存储选择器的数据
const value1 = ref("");
// 如有默认值，则对默认值进行保存
const defaultValue = ref(null);
const defaultLabel = ref(null);
// 树的当前选中节点
const visible = ref(undefined);
// 当前默认展开节点
const defaultExpanded = ref([]);
// 树的数据
const treeData1 = ref([]);
// el-tree配置
const propsConfig = {
  label: "name",
  children: "children",
};
const loading = ref(false);
const tree = ref(null);

const listeners = computed(() => ({
  change: (v) => {
    emit("change", v);
  },
}));

// 响应表单重置按钮，将当前数据置为默认值
const handleFieldReset = () => {
  if (props.multi) {
    nextTick(() => {
      defaultExpanded.value = defaultValue.value || [];
      tree.value.setCheckedKeys(defaultValue.value || []);
    });
  } else {
    value1.value = defaultLabel.value;
    nextTick(() => {
      visible.value = defaultValue.value;
      defaultExpanded.value = [defaultValue.value];
      tree.value.setCurrentKey(defaultValue.value);
    });
  }
};

const init = (value) => {
  if (props.$isExistValue(value)) {
    if (props.multi) {
      // 多选树初始值操作
      let ids = value || [];
      defaultExpanded.value = ids;
      tree.value.setCheckedKeys(ids);
      nextTick(() => {
        let nodes = tree.value.getCheckedNodes();
        let names = nodes.map((item) => item.name).join();
        defaultValue.value = ids;
        defaultLabel.value = names;
        value1.value = defaultLabel.value;
      });
    } else {
      // 单选树初始值操作
      visible.value = value;
      defaultExpanded.value = [value];
      tree.value.setCurrentKey(value);
      nextTick(() => {
        let name = tree.value.getCurrentNode().name || "";
        defaultValue.value = value;
        defaultLabel.value = name;
        value1.value = name;
      });
    }
  } else {
    defaultValue.value = props.multi ? [] : "";
    defaultLabel.value = "";
  }
};

// 获取树状结构数据的方法
const onGetNode = () => {
  if (props.treeData && props.treeData.length > 0) {
    treeData1.value = props.treeData;
    init(props.value);
  } else if (props.getNodeUrl) {
    let auto = props.getNodeUrl;
    auto(props.params)
      .then((res = []) => {
        treeData1.value = res || [];
        init(props.value);
      })
      .catch(() => {
        treeData1.value = [];
      });
  } else {
    treeData1.value = [];
  }
};

// 树状结构筛选方法
const filterMethod = (value) => {
  tree.value.filter(value);
};

const filterNode = (value, data) => {
  if (!value) {
    return true;
  }
  return data.name.indexOf(value) !== -1;
};

// 收起展开的最上层节点
const closeAllNode = () => {
  tree.value.root.childNodes.forEach((e) => {
    e.expanded = false;
  });
};

onMounted(() => {
  emit("fieldReset", handleFieldReset);
  onGetNode();
});

// 树节点选中
const handleNodeClick = (data, node, el) => {
  // 多选状态下不相应点击单个树节点的事件
  if (props.multi) {
    return;
  }
  value1.value = data.name;
  emit("input", data.id);
  tree.value.setCurrentKey(data.id);
  visible.value !== data.id && emit("change", data.id, data.name);
};

// 多选状态下
const handleCheckChange = (data, checked, indeterminate) => {
  // 反显当前选中节点的名称，将选中节点的id传到表单中
  let nodes = tree.value.getCheckedNodes();
  let ids = nodes.map((item) => item.id);
  let names = nodes.map((item) => item.name).join();
  value1.value = names;
  emit("input", ids);
  emit("change", ids);
};

// 点击select的清空按钮，清空并重置树
const clearTree = () => {
  value1.value = "";
  visible.value = "";
  tree.value.setCurrentKey(null);
  tree.value.setCheckedKeys([]);
  emit("input", "");
  filterMethod("");
  defaultExpanded.value = [];
  closeAllNode();
};
</script>

<style scoped lang="scss">
@use "@/styles/base/variables" as vars;

.select-tree {
  max-height: 274px;
  overflow-y: auto;
}
::v-deep .el-checkbox .el-checkbox__input {
  .el-checkbox__inner {
    border-color: vars.$theme; // 使用主题变量
  }

  &.is-indeterminate .el-checkbox__inner::before {
    top: 6px;
  }
}
.remote-list-empty {
  background: #ffffff !important;
  height: 41px !important;
  line-height: 41px !important;
}
::v-deep .el-tree {
  .el-tree-node.is-current > .el-tree-node__content > .el-tree-node__label {
    color: #1b6bef;
    font-weight: bold;
  }
}
::v-deep .el-input__inner {
  overflow: hidden;
  word-wrap: normal;
  white-space: nowrap;
  text-overflow: ellipsis;
}
</style>
