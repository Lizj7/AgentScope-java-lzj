<template>
  <div style="width: 100%;">
    <hz-select
      v-model="value1"
      :remote-method="filterMethod"
      :disabled="disabled"
      :loading="loading"
      remote
      :filterable="(filter || filterable) && filterAbsolute"
      clearable
      style="width: 100%!important;"
      @clear="clearTree"
      @change="onChange"
      @blur="onBlur"
      @visible-change="visibleChange"
      v-on="listeners"
    >
      <template v-if="toggle">
        <hz-option
          v-for="(v,i) in asOptions"
          :key="i"
          :class="v.nodeName === value1?'selected': ''"
          :value="v.nodeNo"
          :label="`${v.nodeName}-${v.nodeNo}`"
        >
        </hz-option>
        <hz-option
          v-if="!asOptions.length"
          key="zh"
          class="remote-list-empty"
          label="未查询到数据"
          :value="undefined"
        ></hz-option>
      </template>
      <hz-option
        v-if="!toggle"
        key="hwz"
        style="height: unset;padding: 0;"
        :value="undefined"
      >
        <hz-tree
          ref="tree"
          node-key="id"
          class="el-scrollbar__wrap"
          v-bind="defaultTreeProps"
          :current-node-key="visible"
          highlight-current
          @node-click="handleNodeClick"
        >
        </hz-tree>
      </hz-option>
    </hz-select>
  </div>
</template>

<script>
import { defineComponent, ref, computed, onMounted, toRefs ,nextTick} from 'vue'; 
import HzFormMixins from '../HzFormMixins';
import { getNodeTree, searchOrg } from 'apis/common';

export default defineComponent({
  name: 'HwzFormRemoteTree',
  componentName: 'ElTimeSelect',
  mixins: [HzFormMixins],
  props: {
    default: {
      type: [String],
      validator(value) {
        return ['list', 'tree', 'default'].includes(value);
      }
    },
    defaultKeyValue: {
      type: Object,
      default: () => {
        return {
          label: '',
          value: ''
        };
      }
    },
    getNodeUrl: Function,
    isLeaf: Function,
    filter: Boolean,
    filterAbsolute: {
      type: Boolean,
      default: true
    }
  },
  emits: ['input', 'change'],
  setup(props, { emit }) {
    const tree = ref(null);
    const state = {
      value1: ref(''),
      dv: ref(''),
      visible: ref(undefined),
      asOptions: ref([]),
      toggle: ref(false),
      asLoading: ref(true),
      loading: ref(false),
    };
   const onGetNode = ({ data = {} }, resolve) => {
      let auto;
      if (props.getNodeUrl) {
        auto = props.getNodeUrl;
      } else {
        auto = getNodeTree;
      }
      state.toggle.value = false;
      auto({
        id: data.id || '',
        isLimitAuth: true
      })
        .then((res = []) => {
          resolve(res || {});
        })
        .catch((err) => {
          resolve([]);
        });
    };
    const defaultTreeProps = computed(() => ({
      props: {
        label: 'name',
        isLeaf: props.isLeaf 
          ? props.isLeaf
          : (data, node) => {
              return !data.parent;
            }
      },
      nodeKey: 'id',
      lazy: true,
      load: onGetNode
    }));

    const transAttrs = computed(() => ({
      remote: true,
      clearable: true,
      filterable: true,
      placeholder: '请输入选择',
      ...props.attrs
    }));

    const listeners = computed(() => ({
      'update:modelValue': (value) => emit('update:modelValue', value),
      change: (v) => {
        emit('change', v);
      }
    }));

    const visibleChange = (v) => {
      if (!v && !state.value1.value) {
        state.asOptions.value = [];
        state.toggle.value = false;
      }
      if(state.asOptions.value.length==0){
         state.toggle.value = false;
      }
      console.log(v,'v')
      console.log(state.value1.value,'state.value1.value')
      console.log(state.toggle.value)
    };
    const initValue = (v) => {
      state.visible.value = v;
      emit('input', state.visible.value || '');
    };
    const clearTree = () => {
      state.toggle.value = false;
      state.asOptions.value=[]
      state.visible.value = '';
      tree.value.setCurrentKey(null);
      tree.value.setCheckedKeys([]);
      emit('input', '');
      console.log( state.toggle.value,'clearTree')
    };
    const handleNodeClick = (data, node, el) => {
      state.asOptions.value = [];
      state.toggle.value = false;
      state.value1.value = data.name;
      state.visible.value = data.id;
      emit('update:modelValue', data.id);
      emit('input', data.id);
      tree.value.setCurrentKey(data.id);
      state.visible.value !== data.id && emit('change', data.id);
      // 确保父组件能够接收到更新
      nextTick(() => {
        emit('update:modelValue', data.id);
      });
    };
 

    const filterMethod = async (v) => {
      state.toggle.value = true;
      state.loading.value = true;
      if (v) {
        await searchOrg({
          customerNameSearch: v
        })
          .then((res = {}) => {
            function filterRes(val) {
              let { keyNos, map } = val;
              let result = keyNos.map(item => {
                return map[item];
              });
              return result;
            }
            let options = filterRes(res);
            state.asOptions.value = options || [];
          })
          .catch((err) => {
            state.asOptions.value = [];
          })
          .finally(() => {
            state.loading.value = false;
          });
      } else {
        state.asOptions.value = [];
        state.loading.value = false;
      }
      return state.asOptions.value;
    };

    const onChange = (v) => {
      if (v) {
        state.asOptions.value.forEach(item => {
          if (item.nodeNo === v) {
            state.value1.value = item.nodeName;
          }
        });
      } else {
        state.value1.value = '';
      }
      emit('input', v);
      console.log(state.toggle.value,'触发change方法')
    };

    const onBlur = () => {
      if (!state.asOptions.value.length) {
        state.toggle.value = false;
      }
    };

    const init = (value, setDefault) => {
      let { value: val, label } = props.defaultKeyValue || {};
      if (props.default === 'default' && val && val === value) {
        state.value1.value = label;
        state.dv.value = label;
      } else if (props.default && value) {
        filterMethod(label)
          .then((res) => {
            state.toggle.value = props.default === 'list';
            state.value1.value = label;
            setDefault && (state.dv.value = label);
          })
          .catch((err) => {
            state.toggle.value = props.default === 'list';
            state.value1.value = value;
            state.dv.value = value;
          });
      }
    };

    const fieldReset = (v) => {
      state.value1.value = props.defaultKeyValue.label || v;
      state.dv.value = v;
    };

    onMounted(() => {
      init(state.value1.value, true);
    });

    return {
      ...toRefs(state),
      tree,
      defaultTreeProps,
      transAttrs,
      listeners,
      visibleChange,
      initValue,
      clearTree,
      handleNodeClick,
      onGetNode,
      filterMethod,
      onChange,
      onBlur,
      init,
      fieldReset
    };
  }
});
</script>

<style scoped lang="scss">
.select-tree {
  max-height: 274px;
  overflow-y: auto;
}
::v-deep .el-scrollbar__wrap{
  overflow-y:hidden;
}
::v-deep .el-checkbox .el-checkbox__input {
  .el-checkbox__inner {
    border-color: #cddbee;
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
</style>
