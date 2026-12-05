<template>
  <div class="page-tip fix">
    <span v-if="unit" class="page-tip-unit">单位: {{ unit }}</span>
    <hz-button
      v-if="download"
      :loading="loadingDownload"
      type="primary"
      link
      @click="onDownload"
    >
      <hz-tooltip class="item" effect="dark" content="下载" placement="top">
        <span class="hzicon-download page-tip-item" />
      </hz-tooltip>
    </hz-button>
    <hz-button
      v-if="refresh"
      :loading="loadingRefresh"
      type="primary"
      link
      @click="onRefresh"
    >
      <hz-tooltip class="item" effect="dark" content="刷新" placement="top">
        <i class="el-icon-refresh page-tip-item" />
      </hz-tooltip>
    </hz-button>
    <hz-popover
      v-if="sort && columns.length"
      class="f-ml12"
      placement="bottom-end"
      trigger="click"
    >
      <column-select
        v-if="jsonColumns && mergeColumns.length"
        ref="column"
        v-model:visible="visible"
        :select-toggle-show="selectToggleShow"
        :disabled-list="selectDisabledList"
        :columns="mergeColumns"
        :choice="choiceColumns"
        @on-select="onColumn"
      />
      <template #reference>
        <hz-button
          :loading="loadingSort"
          type="primary"
          link
          @click="showColumnsTip"
        >
          <hz-tooltip
            class="item"
            effect="dark"
            content="列设置"
            placement="top"
          >
            <i class="el-icon-setting page-tip-item" />
          </hz-tooltip>
        </hz-button>
      </template>
    </hz-popover>
    <hwz-download-own
      v-if="download && isDownload"
      v-model:visible="isDownload"
      :page-size="downloadSize"
      :total="downloadTotal"
      @on-download="$emit('on-download', $event)"
    />
  </div>
</template>

<script setup>
import ColumnSelect from "./ColumnSelect.vue";
import { getSelectMap } from "@/apis/common";
import { ref, watch, onMounted } from "vue";
import Apis from "apis";

const { getSelectLists } = Apis;
defineOptions({
  name: "HwzPageTip",
});
const props = defineProps({
  unit: {
    type: String,
    default: "",
  },
  download: {
    type: Boolean,
    default: false,
  },
  refresh: {
    type: Boolean,
    default: false,
  },
  sort: {
    type: Boolean,
    default: false,
  },
  loadingDownload: {
    type: Boolean,
    default: false,
  },
  loadingRefresh: {
    type: Boolean,
    default: false,
  },
  loadingSort: {
    type: Boolean,
    default: false,
  },
  //列
  columns: {
    type: Array,
    default: () => [],
  },
  //sort列
  columnsSort: {
    type: Array,
    default: () => [],
  },
  //直接下载,不走下载选择
  downloadImmediate: Boolean,
  downloadSize1: {
    type: Number,
  },
  downloadTotal: {
    type: Number,
    default: 0,
  },
  selectToggleShow: {
    type: Boolean,
    default: true,
  },
  selectDisabledList: {
    type: Array,
    default: () => [],
  },
  jsonColumns: {
    type: Object,
    default: () => {
      return {
        initDefaultColumns: [],
        sortDefaultColumns: [],
      };
    },
  },
});

const emit = defineEmits([
  "on-sort",
  "update:columnsSort",
  "update:jsonColumns",
  "on-refresh",
  "on-download",
]);

const downloadSize = ref(4000);
const maxSize = ref(20000);
const loading = ref(false);
const choiceColumns = ref([]);
const visible = ref(true);
const mergeColumns = ref([]);
const isDownload = ref(false);
const choiceKeys = ref("");
//初始化选中列
const initDefaultColumns = ref([]);
//初始化排序列
const sortDefaultColumns = ref([]);

function initChoice(v = []) {
  if (!props.jsonColumns) {
    return;
  }
  //设置自定义排序
  if (sortDefaultColumns.value.length) {
    let mObj = {},
      nArr = [];
    v.forEach((item) => {
      mObj[item.key] = item;
    });
    sortDefaultColumns.value.forEach((item) => {
      //删除的判断
      mObj[item] && nArr.push(mObj[item]);
      delete mObj[item];
    });
    //多余新增列
    nArr = nArr.concat(Object.values(mObj));
    mergeColumns.value = nArr;
  } else {
    mergeColumns.value = v;
  }
  if (v.length) {
    let cl = [];
    //设置自定义展示列
    if (initDefaultColumns.value.length) {
      let nv = {};
      v.forEach((item) => {
        nv[item.key] = item;
      });
      initDefaultColumns.value.forEach((item) => {
        //存在
        if (nv.hasOwnProperty(item)) {
          cl.push(nv[item]);
        }
      });
    } else {
      cl = v;
    }
    emit("update:columnsSort", cl);
  }
  choiceColumns.value = initDefaultColumns.value.length
    ? initDefaultColumns.value
    : v.map((item) => item.key);
  choiceKeys.value = choiceColumns.value.toString();
}

watch(
  () => props.jsonColumns,
  (v) => {
    if (v) {
      let { initDefaultColumns: ids = [], sortDefaultColumns: sds = [] } =
        v || {};
      initDefaultColumns.value = ids;
      sortDefaultColumns.value = sds;
      initChoice(props.columns);
    }
  },
);

watch(
  () => props.columns,
  (v) => {
    initChoice(v);
  },
  { immediate: true, deep: true },
);

onMounted(() => {
  // getSelectLists({ topSorts: "MANAGE_EXPORT_CONFIG" }).then((res) => {
  //     downloadSize.value = Number(
  //         res.MANAGE_EXPORT_CONFIG.find((item) => item.sortNo === "pageSize")
  //             .sortName
  //     );
  //     if (props.downloadSize1) {
  //         downloadSize.value = props.downloadSize1;
  //     }
  //     maxSize.value = Number(
  //         res.MANAGE_EXPORT_CONFIG.find((item) => item.sortNo === "maxSize")
  //             .sortName
  //     );
  // });
});

function showColumnsTip() {
  if (!props.loadingSort) {
    visible.value = true;
  }
}

function onColumn(v) {
  choiceColumns.value = v.choice;
  if (v.isClick) {
    let keys = v.columns.map((item) => item.key);
    let keysString = keys.toString();
    let bool = choiceKeys.value !== keysString;
    choiceKeys.value = keysString;
    if (bool) {
      emit("on-sort", v.columns);
      emit("update:columnsSort", v.columns);
      emit("update:jsonColumns", {
        initDefaultColumns: v.choice,
        sortDefaultColumns: v.sortKey,
      });
    }
  }
}

function onRefresh() {
  emit("on-refresh");
}

function onDownload() {
  if (props.downloadTotal > maxSize.value) {
    this.$message.warning("超出最大下载数量限制！");
    return;
  }
  if (props.downloadImmediate) {
    emit("on-download", {
      type: "0",
      title: "直接下载",
      current: 1,
      pageSize: downloadSize.value,
      size: 1,
    });
    return;
  }
  if (!props.downloadTotal) {
    this.$message.info("暂无数据下载，请重新查询！");
    return;
  }
  if (downloadSize.value >= props.downloadTotal) {
    emit("on-download", {
      type: "0",
      title: "直接下载",
      current: 1,
      pageSize: downloadSize.value,
      size: 1,
    });
  } else {
    isDownload.value = true;
  }
}
</script>

<style scoped lang="scss">
.page-tip {
  font-size: 16px;
  height: 32px;
  line-height: 32px;
  display: inline-block;
  vertical-align: top;
  color: #445c86;
  position: relative;
  overflow: hidden;
  & > span,
  & > button {
    float: left;
    margin-bottom: 0;
  }
  &-unit {
    color: #1f2b44;
    font-size: 13px;
    margin-right: 26px;
    line-height: 32px;
    height: 32px;
    display: inline-block;
  }
  &-item {
    cursor: pointer;
    font-size: 16px;
    &:hover {
      color: #1b6bef;
    }
  }
  .page-tip-item {
    color: #445c86;
  }
}
</style>
