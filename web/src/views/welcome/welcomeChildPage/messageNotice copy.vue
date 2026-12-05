<!-- 消息通知 -->
<template>
  <!-- 主体 -->
  <div class="message-notice">
    <el-card shadow="never">
      <template #header> 消息通知 </template>
      <div class="t-btn clearfix">
        <div ref="scrollBox" class="left">
          <div ref="scrollContent" :style="{ left: scrollLeft + 'px' }">
            <a
              v-for="(v, i) in todoTaskList"
              :key="i"
              href="javascript:void(0)"
              :class="{ stateColor: taskState == i }"
              @click="changeState(i)"
              >{{ v.label }}</a
            >
          </div>
        </div>
        <div class="right">
          <i
            class="el-icon el-icon-arrow-left"
            :class="{ 'no-active': leftBtnActive }"
            @mouseenter="scroll(20)"
            @mouseleave="stop"
          >
            <ArrowLeft
          /></i>

          <i
            class="el-icon el-icon-arrow-right"
            :class="{ 'no-active': rightBtnActive }"
            @mouseenter="scroll(-20)"
            @mouseleave="stop"
            ><ArrowRight
          /></i>
        </div>
      </div>
      <div class="container">
        <!-- <hz-table-page
            ref="hzGuarMainTable"
            @on-page="handleOnPage"
            :columns="columns"
            :data="tableDataShow"
            :total="total"
            :pageSize="pageSize"
            :loading="loading"
            @onSortChange="handleSortChange"
            :layout="'prev, pager, next'"
            :current="page">
          </hz-table-page> -->
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";
import { ArrowLeft, ArrowRight } from "@element-plus/icons-vue";

const tableData = ref([
  {
    notice: "台州分行业务-首页",
    date: "2020-05-12  17:42:53",
  },
  {
    notice: "李斌/个人普惠调查报告",
    date: "2020-05-12  17:25:27",
  },
  {
    notice: "浙江亿利达实业有限公司/客户贷后诊断报告",
    date: "2020-05-12  17:25:27",
  },
  {
    notice: "王思聪/小微调查报告",
    date: "2020-05-12  17:25:27",
  },
  {
    notice: "杭州银行拱墅支行/机构管理诊断报告",
    date: "2020-05-12  17:25:27",
  },
]);

const scrollLeft = ref(0);
const taskState = ref("0");
const leftBtnActive = ref(true);
const rightBtnActive = ref(false);
const scrollTime = ref(0);
const page = ref(1);
const pageSize = ref(10);
const loading = ref(false);

const todoTaskList = ref([
  {
    label: "新增未生效",
    data: { eventCode: "FKSWZK" },
  },
  {
    label: "修改未生效",
    data: { eventCode: "FKSWZK" },
  },
  {
    label: "重评未生效",
    data: { eventCode: "FKSWZK" },
  },
]);

const columns = ref([
  {
    title: "通知事项",
    key: "notice",
    fixed: "left",
  },
  {
    title: "时间",
    key: "date",
    align: "right",
    sortable: true,
    width: 150,
  },
]);

const tableDataShow = computed(() => {
  const startSize = (page.value - 1) * 10;
  const endSize = page.value * 10;
  return tableData.value.slice(startSize, endSize);
});

const scrollBox = ref(null);
const scrollContent = ref(null);

const handleSearch = () => {
  loading.value = true;
  // let queryData = {
  //     ...todoTaskList.value[taskState.value].data
  // }
};

//表格大小及页面
const handleOnPage = (obj) => {
  page.value = obj.page;
  pageSize.value = obj.rows;
  handleSearch();
};


const changeState = (state) => {
  page.value = 1;
  taskState.value = state;
};

const handleSortChange = (p1, p2, p3, p4, p5) => {};

const scroll = (v) => {
  let left = scrollLeft.value + v;
  if (scrollBox.value.offsetWidth - left >= scrollContent.value.offsetWidth) {
    if (scrollContent.value.offsetWidth < scrollBox.value.offsetWidth) {
      left = 0;
    } else {
      left = scrollBox.value.offsetWidth - scrollContent.value.offsetWidth;
    }
    rightBtnActive.value = true;
  } else {
    rightBtnActive.value = false;
  }
  if (left >= 0) {
    left = 0;
    leftBtnActive.value = true;
  } else {
    leftBtnActive.value = false;
  }
  scrollLeft.value = left;
  scrollTime.value = setTimeout(() => {
    scroll(v);
  }, 50);
};

const stop = () => {
  clearTimeout(scrollTime.value);
};
</script>

<style scoped>
.message-notice .t-btn {
  height: 36px;
  line-height: 36px;
  position: relative;
}
.message-notice .t-btn .left {
  width: calc(100% - 70px);
  height: 100%;
  white-space: nowrap;
  overflow: hidden;
  position: relative;
}
.message-notice .t-btn .left > div {
  position: absolute;
  top: 0;
}
.message-notice .t-btn .right {
  position: absolute;
  right: 0;
  top: 0px;
}
.message-notice .t-btn .right i {
  font-size: 16px;
  width: 22px;
  height: 22px;
  text-align: center;
  line-height: 22px;
  border: 1px solid #ccc;
  border-radius: 4px;
  cursor: pointer;
  margin: 0 4px;
  vertical-align: middle;
}
.message-notice .t-btn .right i.no-active {
  background: rgb(246, 246, 246);
  color: rgb(48, 49, 51) !important;
  border-color: #ccc !important;
}
.message-notice .t-btn .right .el-icon:hover {
  color: #2a7aff;
  border-color: #2a7aff;
}
.message-notice .t-btn a {
  font-size: 1.3rem;
  color: #445c86;
  text-align: left;
  text-decoration: none;
  margin-right: 24px;
  white-space: nowrap;
}
.message-notice .t-btn a.stateColor {
  color: #2a7aff;
}
.message-notice :deep(.el-card__body) {
  padding: 0 15px;
}
.message-notice :deep(.el-table__header th) {
  background: #fff;
}
</style>
