<template>
  <div v-click-outside="onLeave" class="hz-cs">
    <div class="hz-cs-title">
      <hz-checkbox
        v-if="selectToggleShow"
        v-model="checked"
        :indeterminate="isIndeterminate"
        @change="handleCheckAllChange"
      >
        列展示
      </hz-checkbox>
      <span class="f-fr f-cp blue" @click.stop="onClear">重置</span>
    </div>
    <div>
      <hz-scrollbar ref="scrollbar" tag="div" wrap-style="max-height: 360px;">
        <hz-checkbox-group v-model="checkList" @change="handleChange">
          <vuedraggable
            v-model="gridData"
            ghost-class="ghost"
            chosen-class="chosen"
            animation="300"
            draggable=".sort"
            class="hz-cs-drag"
            @input="onSort"
          >
            <transition-group tag="div">
              <template v-for="(v, i) in gridData" :key="v.key || i">
                <hz-checkbox
                  v-show="v.show !== false && !['radio'].includes(v.type)"
                  :class="
                    !(
                      v.hasOwnProperty('fixed') ||
                      v.hasOwnProperty('type') ||
                      v.show === false
                    )
                      ? 'sort'
                      : null
                  "
                  :disabled="
                    Boolean(disabledList.length && disabledList.includes(v.key))
                  "
                  :label="v.key"
                >
                  <div :title="v.title">
                    {{ v.title || createName(v) }}
                  </div>
                </hz-checkbox>
              </template>
            </transition-group>
          </vuedraggable>
        </hz-checkbox-group>
      </hz-scrollbar>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from "vue";
import { ElMessage, ClickOutside as vClickOutside } from "element-plus";
import vuedraggable from "vuedraggable";
defineOptions({
  name: "ColumnSelect",
});
const props = defineProps({
  visible: Boolean,
  columns: {
    type: Array,
    default: () => [],
  },
  choice: {
    type: Array,
    default: () => [],
  },
  selectToggleShow: {
    type: Boolean,
    default: true,
  },
  disabledList: {
    type: Array,
    default: () => [],
  },
});

const emit = defineEmits(["update:visible", "on-select"]);

const loading = ref(false);
const gridData = ref([]);
const checkList = ref([]);
const right = ref(-100);
const show = ref(false);
const checked = ref(true);
const isIndeterminate = ref(false);
const isChange = ref(false);

watch(
  () => props.visible,
  (v) => {
    isChange.value = false;
    show.value = v;
  },
);

watch(
  () => props.choice,
  (v = []) => {
    checkList.value = v;
    isIndeterminate.value = v.length > 0 && v.length < props.columns.length;
  },
  { immediate: true },
);

watch(
  () => props.columns,
  (v = []) => {
    gridData.value = v;
  },
  { immediate: true },
);
const createName = (v) => {
  if (["selection"].includes(v.type)) {
    return "多选";
  }
};

const onSort = () => {
  isChange.value = true;
};

const onClear = () => {
  isChange.value = true;
  checked.value = true;
  isIndeterminate.value = false;
  gridData.value = props.columns;
  checkList.value = props.columns.map((item) => item.key);
  const ns = new Set(checkList.value);
  const sortKey = gridData.value.map((item) => item.key);
  emit("on-select", {
    choice: sortKey.filter((item) => ns.has(item)),
    columns: props.columns,
    isClick: isChange.value,
    sortKey,
  });
};

const handleCheckAllChange = (val) => {
  isChange.value = true;
  checkList.value = val ? gridData.value.map((item) => item.key) : [];
  isIndeterminate.value = false;
};

const handleChange = (v) => {
  isChange.value = true;
  const checkedCount = v.length;
  checked.value = checkedCount === props.columns.length;
  isIndeterminate.value =
    checkedCount > 0 && checkedCount < props.columns.length;
};

const onLeave = () => {
  emit("update:visible", false);
  if (!show.value) {
    return;
  }
  if (!checkList.value.length) {
    ElMessage.info("当前为选择展示列,将重置展示!");
    onClear();
    return;
  }
  const ns = new Set(checkList.value);
  const sortKey = gridData.value.map((item) => item.key);
  emit("on-select", {
    choice: sortKey.filter((item) => ns.has(item)),
    columns: gridData.value.filter((item) => ns.has(item.key)),
    isClick: isChange.value,
    sortKey,
  });
};
</script>

<style scoped lang="scss">
.hz-cs {
  /*padding: 8px;*/
  /*position: absolute;*/
  min-width: 142px;
  max-height: 500px;
  /*overflow-y: auto;*/
  border-radius: 4px;
  /*border: solid 1px #E4E7ED;*/
  background-color: #ffffff;
  /*box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.1);*/
  /*top: 40px;
        right: -100%;
        z-index: 99;*/
  transition: ease-in-out 0.3s;
  &-title {
    font-size: 13px;
    height: 32px;
    line-height: 32px;
    padding: 0 8px;
    border-bottom: 1px solid #e6effa;
  }
  ::v-deep .el-checkbox__input.is-indeterminate .el-checkbox__inner::before {
    top: 5px;
  }
  &-drag > div {
    margin: 4px 0;
    .el-checkbox {
      display: block;
      margin-right: 0;
      padding: 0 16px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      line-height: 32px;
      border: 1px solid transparent;
    }
  }
}
.ghost {
  //border: 1px solid rgba(104,155,255,0.15)!important;
  background-color: rgba(104, 155, 255, 0.15) !important;
}
.chosen {
  //border: 1px solid rgba(104,155,255,0.15)!important;
  background-color: rgba(104, 155, 255, 0.15) !important;
}
.hz-cs-drag {
  .el-checkbox:not(.sort) {
    color: #cddbee !important;
    ::v-deep.el-checkbox__input.is-checked + .el-checkbox__label {
      color: #cddbee !important;
    }
  }
}
</style>
