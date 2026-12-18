<template>
    <div class="check-list">
        <!-- 列表内容 -->
        <div class="check-list-header">
            <h4 class="check-list-title">{{ task.title || '任务' }}排查名单</h4>
            <div class="check-list-date">生成日期: {{ task.createdAt|| '- -' }}</div>
        </div>
        <div v-if="customerData.length" class="check-list-body">
            <CheckListItem v-for="(row, index) in customerData" :key="index" :info-obj="row" class="check-list-item" />
        </div>
        <div v-else class="empty">
            <p>{{ listSource ? '当前阶段排查名单为空。' : '当前阶段产物未提供结构化排查名单，请查看执行阶段。' }}</p>
        </div>

        <HzPagination
            v-if="customerData.length"
            class="pagination-container"
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :page-size="pageSize"
            :current-page="currentPage"
            :page-sizes="[15, 30, 50, 120]"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
    </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import CheckListItem from "./checkListItem.vue";
import { agentListCustomers as listCustomers } from "@/apis/agent";
import { taskScreeningSource,taskScreeningGetId } from '@/utils/task-results';

const props = defineProps({
    // checkInfo: {
    //     type: Object,
    //     required: true,
    //     default: () => {}
    // }
    task: {
        type: Object,
        required: true,
    }
});

const total = ref(0);
const pageSize = ref(15);
const currentPage = ref(1);
const customerData = ref([]);
const isLoading = ref(false);
const listSource = computed(() => taskScreeningGetId(props.task));

const fetchCustomerList = async () => {
    const uid = listSource.value;
    let params = {
        current: currentPage.value, 
        size: pageSize.value,     
        column: "conductionType",
        order: "asc",
        params: {
            "uid": listSource.value
        }
    }
    if (!uid) {
        console.warn('任务 ID 不存在');
        return;
    }
    isLoading.value = true;
    try {
        const res = await listCustomers(params);
        const rawList = res.result?.records || [];
        customerData.value = rawList;
        total.value = res.result?.total || 0;
        
    } catch (error) {
        console.error('获取客户列表失败:', error);
    } finally {
        isLoading.value = false;
    }
};

const handleCurrentChange = (val) => {
    currentPage.value = val;
    fetchCustomerList(); 
};

const handleSizeChange = (val) => {
    pageSize.value = val;
    currentPage.value = 1; 
    fetchCustomerList();  
};

onMounted(async () => {
    fetchCustomerList()
})

</script>

<style lang="scss" scoped>
.check-list {
    width: 100%;
    max-width: 1100px;
    margin: 0 auto;
    //   height: 900px;
    //   overflow-y: auto;
}

.check-list-header {
    margin-bottom: 24px;
    .check-list-title {
        font-family: PingFangSC-Medium;
        font-size: 20px;
        color: rgba(0,0,0,0.88);
        text-align: center;
        line-height: 30px;
        font-weight: 600;
    }
    .check-list-date {
        font-family: PingFangSC-Regular;
        font-size: 12px;
        color: rgba(31,49,68,0.65);
        text-align: center;
        line-height: 20px;
        font-weight: 500;
    }
}
.check-list-body {
    display: flex;
    flex-wrap: wrap;
    width: 100%;
    .check-list-item {
        width: 31%;
        margin: 0 18px 18px 0;
    }
}
.empty {
    padding: 65px 20px;
    color: #84948e;
    text-align: center;
}
.pagination-container{
    display: flex;
    justify-content: flex-end;
    padding-right: 35px;
}
</style>
