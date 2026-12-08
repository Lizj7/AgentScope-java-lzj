<template>
  <div
    v-loading="loading"
    :class="{ 'hwz-span-table': objectSpanMethod }"
    class="hz-table-page"
  >
    <hz-table
      ref="elTable"
      :data="tableData || []"
      :show-summary="showSummary"
      :summary-method="getSummary"
      :border="border"
      :stripe="false"
      :row-key="rowKey"
      :highlight-current-row="highlightCurrentRow"
      :default-sort="defaultSort"
      :height="height"
      lazy
      :load="load"
      :span-method="objectSpanMethod"
      :max-height="maxHeight"
      :row-class-name="rowClassName"
      :cell-class-name="cellClassName"
      :show-header="showHeader"
      :header-cell-class-name="headerCellClassName"
      style="width: 100%"
      class="hz-table hz-multiple-table"
      :class="(data || []).length ? '' : 'hz-table-is_empty'"
      @current-change="handleOnRadio"
      @selection-change="handleOnSelect"
      @row-dblclick="handleOnDbClick"
      @row-click="handleOnClick"
      @cell-mouse-enter="onCellMouseEnter"
      @sort-change="onSortChange"
      @filter-change="onFilterChange"
    >
      <template v-for="(v, i) in columnsCopy">
        <template v-if="v.show !== false">
          <hz-table-column
            :key="initKey + i"
            :class-name="v.class"
            :align="v.align"
            :filters="v.filters"
            :prop="v.key"
            :type="v.type"
            :width="v.width"
            :min-width="v.minWidth"
            :label="v.title"
            :fixed="v.fixed"
            :sortable="v.sortable"
            :resizable="v.resizable"
            :formatter="v.formatter"
            :column-key="v.columnKey"
            :render-header="v.renderHeader"
            :show-overflow-tooltip="Boolean(v.type !== 'selection')"
            :tree-props="{
              children: 'children',
              hasChildren: 'hasChildren',
            }"
            :reserve-selection="v.type === 'selection' && reserveSelection"
          >
            <template v-if="v.children" #[getSlotName(v)]="scope">
              <template v-for="(v1, i1) in scope.row.children">
                <template v-if="v1.show !== false">
                  <hz-table-column
                    :key="isNaN(v1.key + i1) ? i1 : v1.key + i1"
                    :width="v1.width"
                    :min-width="v1.minWidth"
                    :label="v1.title"
                    :align="v1.align"
                    :prop="v1.key"
                    :sortable="v.sortable"
                    :formatter="v.formatter"
                    :column-key="v.columnKey"
                    :render-header="v.renderHeader"
                    :show-overflow-tooltip="Boolean(v1.type !== 'selection')"
                  >
                    <template #[getSlotName(v1)]="childScope">
                      <HwzRenderSlot
                        v-if="v1.render"
                        :render="v1.render"
                        :row="childScope"
                      />
                      <template v-else>
                        {{ formatSlotValue(childScope.row[v1.key], v1, childScope.row) }}
                      </template>
                    </template>
                  </hz-table-column>
                </template>
              </template>
            </template>
            <template v-else #[getSlotName(v)]="scope">
              <HwzRenderSlot v-if="v.render" :render="v.render" :row="scope" />
              <template v-else>
                {{ formatSlotValue(scope.row[v.key], v, scope.row) }}
              </template>
            </template>
          </hz-table-column>
        </template>
      </template>
      <template #append>
        <div v-if="!(data || []).length" class="hwz-table-empty f-tac">
          <div>
            <img :src="emptyIcon" />
            <div>暂无数据</div>
          </div>
        </div>
        <slot name="append" />
      </template>
    </hz-table>
    <hz-pagination
      v-if="showPagination && total"
      class="hz-pagination"
      :background="true"
      :hide-on-single-page="false"
      :current-page="currentPage"
      :page-sizes="pageSizes"
      :page-size="pageSize1"
      :layout="layout"
      :pager-count="5"
      :total="total"
      @size-change="handleSizeChange"
      @current-change="handleCurrentChange"
    >
      <slot />
    </hz-pagination>
    <div
      v-else-if="showPaginationBlank"
      class="el-pagination is-background"
      style="height: 60px"
    />
  </div>
</template>

<script setup>
import { ref, watch, nextTick, onMounted, onActivated, onUpdated } from "vue";
import emptyIcon from "@/assets/images/base/pic_no_date.svg";
import Sortable from "sortablejs";
import { toCurrency } from "@/utils/format";
defineOptions({
  name: "HwzTablePage",
});
const elTable = ref(null);
const emit = defineEmits([
  "on-radio",
  "on-select",
  "on-dbclick",
  "on-page",
  "cell-mouse-enter",
  "onSortChange",
  "filter-change",
  "update:data",
]);

const props = defineProps({
  border: {
    type: Boolean,
    default: false,
  },
  stripe: {
    type: Boolean,
    default: false,
  },
  columns: {
    type: Array,
    required: true,
    default() {
      return [];
    },
  },
  data: {
    type: Array,
    default() {
      return [];
    },
  },
  total: {
    type: Number,
  },
  current: {
    type: Number,
  },
  loading: {
    type: Boolean,
    default: false,
  },
  pageSizes: {
    type: Array,
    default() {
      return [10, 20, 30, 40, 50];
    },
  },
  pageSize: {
    type: Number,
    default: 10,
  },
  showPagination: {
    type: Boolean,
    default: true,
  },
  showPaginationBlank: Boolean,
  rowKey: {
    type: String,
  },
  defaultSort: Object,
  height: [Number, String],
  layout: {
    type: String,
    default: "total, prev, pager, next, sizes, jumper",
  },
  showHeader: {
    type: Boolean,
    default: true,
  },
  highlightCurrentRow: {
    type: Boolean,
    default: true,
  },
  showSummary: {
    type: Boolean,
    default: false,
  },
  maxHeight: {
    type: [Number, String],
    default: 417,
  },
  headerCellClassName: [Function, String],
  rowClassName: [Function, String],
  cellClassName: [Function, String],
  getSummary: Function,
  sortRow: Boolean,
  load: Function,
  objectSpanMethod: Function,
  reserveSelection: Boolean,
});

const currentPage = ref(1);
const pageSize1 = ref(props.pageSize);
const columnsCopy = ref([]);
const keyList = ref([]);
const initKey = ref("");
const tableData = ref([...props.data]);

// 方法定义
const formatSlotValue = (str, v, row) => {
  return [null, undefined, ""].includes(row[v.key])
    ? str
    : (v.currency ? toCurrency(str) : str) + (v.append || "");
};

const getSlotName = (v) => {
  let slot = "default";
  if (["selection", "radio", "index"].includes(v.type) || v.formatter) {
    slot = "hz";
  }
  return slot;
};

const initColumns = (list) => {
  initKey.value = String(Number(new Date()));
  let bool = true,
    num = 0;
  list.forEach((item, index) => {
    if (item.type === "radio") {
      bool = false;
      num = index;
    }
  });
  const colsCopy = [...props.columns];
  if (!bool) {
    colsCopy.splice(num, 1);
  }
  keyList.value = colsCopy
    .filter((item) => item.hasOwnProperty("render"))
    .map((value) => value.key);
  columnsCopy.value = colsCopy;
};

const emitPage = () => {
  const obj = {
    page: currentPage.value,
    rows: pageSize1.value,
  };
  emit("on-page", obj);
};

const handleSizeChange = (pageSize) => {
  pageSize1.value = pageSize;
  currentPage.value = 1;
  emitPage();
};

// const handleClearSelect = () => {
//     elTable.value.clearSelection();
// };

const handleCurrentChange = (current) => {
  currentPage.value = current;
  emitPage();
};

const handleOnRadio = (currentRow) => {
  emit("on-radio", currentRow);
};

const handleOnSelect = (list) => {
  emit("on-select", list);
};

const handleOnDbClick = (list) => {
  emit("on-dbclick", list);
};

const handleOnClick = (v, column) => {
  if (column && !keyList.value.includes(column.property)) {
    elTable.value.toggleRowSelection(v);
  }
};

const onCellMouseEnter = (row, column, cell, event) => {
  emit("cell-mouse-enter", row, column, cell, event);
};

const onSortChange = (...res) => {
  emit("onSortChange", ...res);
};

const onFilterChange = (row) => {
  emit("filter-change", row);
};

const rowDrop = () => {
  if (!columnsCopy.value.some((item) => item.fixed)) {
    const tb = document.querySelector(".el-table__body-wrapper tbody");
    Sortable.create(tb, {
      onEnd({ newIndex, oldIndex }) {
        const obj = tableData.value.splice(oldIndex, 1)[0];
        tableData.value.splice(newIndex, 0, obj);
        emit("update:data", [...tableData.value]);
      },
    });
  }
};

// 监听器
watch(
  () => props.pageSize,
  (val) => {
    pageSize1.value = val;
  },
);

watch(
  () => props.current,
  (val) => {
    currentPage.value = val;
  },
);

watch(
  () => props.columns,
  (val) => {
    initColumns(val);
  },
  { immediate: true },
);

watch(
  () => props.data,
  (val) => {
    tableData.value = [...val];
  },
  { immediate: true, deep: true },
);

// 生命周期
onMounted(() => {
  if (props.sortRow) {
    rowDrop();
  }
});

onActivated(() => {
  nextTick(() => {
    elTable.value && elTable.value.doLayout();
  });
});

onUpdated(() => {
  nextTick(() => {
    elTable.value.doLayout();
  });
});
</script>

<style scoped lang="scss">
.hz-table-page {
  margin-top: 16px;
}
:deep(.el-table) {
  overflow: hidden;
  &.hz-table-is_empty {
    &:before {
      height: 0;
    }
    .el-table__fixed,
    .el-table__fixed-right {
      pointer-events: none;
      &::before {
        height: 0;
        box-shadow: none;
      }
      th {
        box-shadow: none;
      }
    }
  }
  .el-table__empty-block {
    /*display: none;*/
    height: 0 !important;
    min-height: 1px;
    .el-table__empty-text {
      display: none;
    }
  }
  .hz-table-empty {
    height: 150px;
    color: #8799aa;
    display: flex;
    justify-content: center;
    align-items: center;
    img {
      width: 50px;
      display: block;
      margin-bottom: 12px;
    }
  }
}
// el-table 带后缀的修饰类，:deep() 内部无法用 & 拼接后缀，单独声明
:deep(.el-table--border) {
  border: none;
  th,
  td {
    border-right: none;
  }
}
:deep(.el-table--group::after),
:deep(.el-table--border::after) {
  display: none;
}
.hwz-table-empty {
  margin: 60px 0;
}
/*:deep(.el-table--scrollable-x) .el-table__body-wrapper {*/
/*overflow-x: scroll !important;*/
/*}*/

//rowspan 合并右侧border样式问题
//需要合并的列加class ht-span
.hwz-span-table {
  :deep(tr) td.ht-span {
    border-right: 1px solid rgba(31, 43, 68, 0.15);
  }
}
.hz-pagination {
  display: flex;
  justify-content: flex-end;
}
</style>
