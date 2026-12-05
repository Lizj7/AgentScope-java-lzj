<template>
  <div>
    <hz-select
      ref="HwzSelectTree"
      v-model="value1"
      :remote-method="filterMethod"
      :disabled="disabled"
      :loading="loading"
      remote
      clearable
      :filterable="(filter || filterable) && filterAbsolute"
      :placeholder="placeholder || '请选择'"
      v-on="listeners"
      @clear="clearTree"
      @change="onChange"
      @blur="onBlur"
      @visible-change="visibleChange"
    >
      <template v-if="toggle">
        <hz-option
          v-for="(v, i) in asOptions"
          :key="i"
          :class="v.nodeName === value1 ? 'selected' : ''"
          :value="v.nodeNo"
          :label="optionFormatter(v)"
          :disabled="v.disabled"
        >
        </hz-option>
        <hz-option
          v-if="!asOptions.length"
          key="zh"
          class="remote-list-empty"
          label="未查询到数据"
          :value="undefined"
        >
        </hz-option>
      </template>
      <hz-option
        v-else
        key="hwz"
        style="height: unset; padding: 0;"
        :value="undefined"
      >
        <hz-tree
          ref="tree"
          node-key="id"
          class="el-scrollbar__warp"
          v-bind="defaultTreeProps"
          :current-node-key="currentNodeKey"
          highlight-current
          @node-click="handleNodeClick"
        >
        </hz-tree>
      </hz-option>
    </hz-select>
  </div>
</template>

<script setup>
import { ref, computed, useAttrs, watch, onMounted } from 'vue';
import { getNodeTree, searchOrg } from '@/apis/common';

const props = defineProps({
  value: {
    type: [String, Number],
    default: ''
  },
  defaultView: {
    type: String,
    default: 'tree',
    validator: (value) => {
      return ['list', 'tree', 'default'].includes(value);
    }
  },
  defaultKeyValue: {
    type: Object,
    default: () => ({ label: '', value: '' })
  },
  getNodeUrl: Function,
  isLeaf: Function,
  filter: Boolean,
  filterAbsolute: {
    type: Boolean,
    default: true
  },
  placeholder: String,
  optionFormatter: {
    type: Function,
    default: (item) => `${item.nodeName}-${item.nodeNo}`
  },
  disabled: Boolean,
  filterable: {
    type: Boolean,
    default: true
  },
  autoLoadFirstLevel: {
    type: Boolean,
    default: true
  }
});
const emit = defineEmits(['change', 'input']);
const attrs = useAttrs();

const value1 = ref('');
const visible = ref(undefined);
const asOptions = ref([]);
const toggle = ref(false);
const loading = ref(false);
const currentNodeKey = ref(null);
const tree = ref(null);
const HwzSelectTree = ref(null);

const onGetNode = ({ data = {} }, resolve) => {
  const fetchMethod = props.getNodeUrl || getNodeTree;
  fetchMethod({ id: data.id || '', isLimitAuth: true })
    .then(res => resolve(res || []))
    .catch(() => resolve([]));
};

const defaultTreeProps = {
  props: {
    label: 'name',
    isLeaf: props.isLeaf ? props.isLeaf : (data, node) => !data.parent,
    children: 'children',
    disabled: 'disabled'
  },
  nodeKey: 'id',
  lazy: true,
  load: onGetNode
};

const listeners = computed(() => {
  return Object.assign({}, attrs, {
    change: (v) => emit('change', v)
  })
});

const loadFirstLevel = async () => {
  try {
    const res = await getNodeTree({ id: '' });
    if (res && res.length) {
      tree.value.updateKeyChildren('', res);
    }
  } catch (error) {
    console.error('加载第一级节点失败', error);
  };
};

const visibleChange = (visible) => {
  if (!visible && !value1.value) {
    asOptions.value = [];
    toggle.value = false;
  }
};

const clearTree = () => {
  toggle.value = false;
  currentNodeKey.value = null;
  tree.value.setCurrentKey(null);
  tree.value.setCheckedKeys([]);
  emit('input', '');
  emit('change', '');
};

const handleNodeClick = (data) => {
  asOptions.value = [];
  toggle.value = false;
  value1.value = data.name;
  currentNodeKey.value = data.id;
  emit('input', data.id);
  emit('change', data.id);
  HwzSelectTree.value.blur();
};

const filterMethod = async(query) => {
  toggle.value = true;
  loading.value = true;

  if (query && query.trim()) {
    try {
      const res = await searchOrg({ customerNameSearch: query.trim() });
      asOptions.value = res || [];
    } catch (error) {
      asOptions.value = [];
    } finally {
      loading.value = false;
    }
  } else {
    asOptions.value = [];
    loading.value = false;
  }
};

const onChange = (value) => {
  if (value) {
    const selectedOption = asOptions.value.find(item => item.nodeNo === value);
    value1.value = selectedOption ? selectedOption.nodeName : '';
  } else {
    value1.value = '';
  }
  emit('input', value);
};

const onBlur = () => {
  if (!asOptions.value.length) {
    toggle.value = false;
  }
};

const init = async(value) => {
  if (props.defaultKeyValue.value && props.defaultKeyValue.value === value) {
    value1.value = props.defaultKeyValue.label;
  } else if (value) {
    currentNodeKey.value = value;
  }

  if (props.defaultView === 'list' && props.defaultKeyValue.label) {
    try {
      await filterMethod(props.defaultKeyValue.label);
      toggle.value = true;
      value1.value = props.defaultKeyValue.label;
    } catch {
      toggle.value = false;
    }
  }
};


watch(() => props.value, (val) => {
  if (val && val !== currentNodeKey.value) {
    currentNodeKey.value = val;
    init(val);
  }
}, { immediate: true });

onMounted(() => {
  init(props.value);
  if (props.autoLoadFirstLevel && !props.defaultView) {
    loadFirstLevel();
  }
});


</script>

<style scoped lang="scss">
:deep(.el-tree) {
  .el-tree-node.is-current > .el-tree-node__content > .el-tree-node__label {
    color: #1b6bef;
    font-weight: bold;
  }
}

.remote-list-empty {
  background: transparent !important;
  height: 41px !important;
  line-height: 41px !important;
}

</style>