<template>
  <HzSelect
    v-model="selectedName"
    clearable
    :disabled="disabled"
    placeholder="请选择"
    @clear="onClear"
  >
    <template #empty>
      <div class="select-tree">
        <HzTree
          ref="tree"
          :data="data"
          :accordion="false"
          highlight-current
          :check-on-click-node="false"
          :expand-on-click-node="expandOnClick"
          :current-node-key="currentNodeKey"
          :default-checked-keys="defaultCheckedKeys"
          :default-expanded-keys="defaultExpandedKeys"
          :props="defaultProps"
          node-key="id"
          icon-class="el-icon-circle-plus"
          :show-checkbox="multiple"
          @node-click="handleClick"
          @check="handleCheck"
        />
      </div>
    </template>
  </HzSelect>
</template>

<script setup>
import { ref, watch, nextTick } from "vue";
defineOptions({
  name: "HzScopeMulti",
});
const props = defineProps({
  value: {
    type: String,
  },
  data: {
    type: Array,
    default: () => [],
  },
  multiple: {
    type: Boolean,
    default: false,
  },
  expandOnClick: {
    type: Boolean,
    default: true, // true 点击展开节点 false 点击选中节点
  },
  defaultProps: {
    type: Object,
    default: () => ({
      label: "name",
      children: "children",
      id: "id",
    }),
  },
  disabled: Boolean,
});

const emit = defineEmits(["input", "check", "select"]);

const tree = ref(null);
const selectedName = ref(null);
const currentNodeKey = ref(props.multiple ? null : props.value);
const defaultCheckedKeys = ref(
  props.multiple ? (props.value?.split(",") ?? []) : [],
);
const defaultExpandedKeys = ref(
  props.multiple ? (props.value?.split(",") ?? []) : [props.value],
);

function initValue() {
  nextTick(() => {
    if (props.multiple) {
      // 多选
      const list = tree.value.getCheckedNodes();
      selectedName.value = list.map((item) => item.name).join(",");
    } else {
      // 单选
      const curVal = tree.value.getCurrentNode() || {};
      selectedName.value = curVal.name;
    }
  });
}

/**
 * 清空
 */
function onClear() {
  if (props.multiple) {
    tree.value.setCheckedNodes([]);
    emit("check", {});
  } else {
    tree.value.setCurrentKey(null);
    emit("select", {});
  }
  emit("input", "");
}

/**
 * 多选checkbox选择事件
 */
function handleCheck(_, data) {
  // 多选
  const value = data.checkedNodes.map((item) => item.id);
  emit("input", value.join(","));
}

/**
 * 单选 选项点击事件
 */
function handleClick(data) {
  // 节点点击
  if (!props.multiple) {
    if (props.expandOnClick) {
      // 父节点不可选
      const childrenArr = data.children || [];
      if (childrenArr.length === 0) {
        emit("input", data.id);
      }
    } else {
      // 父节点可选
      emit("input", data.id);
    }
  }
}

watch(() => props.value, initValue, { immediate: true });
</script>

<style scoped lang="scss">
@use "@/styles/base/variables" as vars;
.select-tree {
  max-height: 300px;
  overflow-y: auto;
}

::v-deep .el-checkbox .el-checkbox__input {
  .el-checkbox__inner {
    border-color: #cddbee;
  }

  &.is-indeterminate .el-checkbox__inner::before {
    top: 6px;
  }
}

::v-deep .el-tree {
  .el-tree-node__content {
    &:hover {
      background: #ddedfc;
    }

    .el-tree-node__expand-icon {
      padding: 0;
      font-size: 16px;
      color: vars.$font-theme-color;
      margin-right: 4px;

      &.expanded {
        transform: rotate(0deg);

        &:before {
          content: "\e7a2";
        }
      }

      &.is-leaf {
        color: transparent;
        cursor: default;
      }
    }

    .el-checkbox {
      height: 16px;

      .el-checkbox__input {
        vertical-align: top;
      }
    }
  }
}
</style>
