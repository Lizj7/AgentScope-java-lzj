<template>
    <div class="check-list">
        <!-- 列表内容 -->
        <!-- <div class="check-list-header">
            <h4 class="check-list-title">{{ task.title || '任务' }}排查名单</h4>
            <div class="check-list-date">生成日期: {{ task.createdAt|| '- -' }}</div>
        </div> -->
        <div v-if="customerData.length" class="check-list-body">
            <CheckListItem v-for="(row, index) in customerData" :key="index" :info-obj="row" class="check-list-item" />
            <!-- 底部哨兵元素：用于 IntersectionObserver 触发加载更多 -->
            <div ref="sentinelRef" class="load-more-sentinel"></div>
            <!-- 加载更多状态提示 -->
            <div v-if="loadingMore" class="load-more-tip">加载中...</div>
            <div v-if="noMore && customerData.length" class="load-more-tip">没有更多数据了</div>
        </div>
        <div v-else-if="!isLoading" class="empty">
            <p>{{ props.uid ? '当前阶段排查名单为空。' : '当前阶段产物未提供结构化排查名单，请查看执行阶段。' }}</p>
        </div>
    </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue';
import CheckListItem from "./checkListItem.vue";
import { listCustomers } from "@/pages/FS_riskagent/router/api";

const props = defineProps({
    uid: {
        type: String,
        default: ''
    }
});

const total = ref(0);
const pageSize = ref(15);
const currentPage = ref(1);
const customerData = ref([]);
const isLoading = ref(false);
const loadingMore = ref(false); // 加载更多时的 loading
const sentinelRef = ref(null);  // 底部哨兵元素引用
let observer = null;            // IntersectionObserver 实例

// 是否还有更多数据：已加载数量 >= total 时无更多
const noMore = computed(() => customerData.value.length >= total.value);

const fetchCustomerList = async () => {
    const uid = props.uid;
    if (!uid) {
        console.warn('任务 ID 不存在');
        return;
    }
    let params = {
        current: currentPage.value,
        size: pageSize.value,
        column: "conductionType",
        order: "asc",
        params: {
            "uid": uid
        }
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

// 加载更多：请求下一页并追加到 customerData
const loadMore = async () => {
    // 正在加载、无更多数据时不触发
    if (loadingMore.value || noMore.value || isLoading.value) return;
    currentPage.value += 1;
    loadingMore.value = true;
    const uid = props.uid;
    let params = {
        current: currentPage.value,
        size: pageSize.value,
        column: "conductionType",
        order: "asc",
        params: {
            "uid": uid
        }
    };
    try {
        const res = await listCustomers(params);
        const rawList = res.result?.records || [];
        // 追加到已有列表
        customerData.value = [...customerData.value, ...rawList];
        total.value = res.result?.total || 0;
    } catch (error) {
        console.error('加载更多失败:', error);
        // 失败时回退页码，便于下次重试
        currentPage.value -= 1;
    } finally {
        loadingMore.value = false;
    }
};

// 初始化 IntersectionObserver 监听底部哨兵元素
const initObserver = () => {
    if (observer) {
        observer.disconnect();
    }
    observer = new IntersectionObserver((entries) => {
        // 哨兵元素进入视口 → 触发加载更多
        if (entries[0].isIntersecting) {
            loadMore();
        }
    }, {
        root: null,       // 监听相对于浏览器视口
        threshold: 0.1,   // 哨兵元素 10% 可见时触发
    });
    if (sentinelRef.value) {
        observer.observe(sentinelRef.value);
    }
};

onMounted(async () => {
    if (props.uid) {
        await fetchCustomerList();
        initObserver();
    }
})

// 监听 uid 变化：分析完成后 uid 从空变为有值时，加载排查名单
watch(
    () => props.uid,
    async (newUid) => {
        if (newUid) {
            // 重置分页和数据
            currentPage.value = 1;
            customerData.value = [];
            total.value = 0;
            await fetchCustomerList();
            initObserver();
        }
    }
)

onBeforeUnmount(() => {
    // 组件卸载时清理 observer
    if (observer) {
        observer.disconnect();
        observer = null;
    }
})

</script>

<style lang="scss" scoped>
.check-list {
    width: 100%;
    max-width: 100vw;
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
        width: 100%;
        max-width: calc(100% - 60px);
        margin: 32px 30px 0 30px;
        box-sizing: border-box;
        overflow: hidden;
    }
}
.empty {
    padding: 65px 20px;
    color: #84948e;
    text-align: center;
}
.load-more-sentinel {
    width: 100%;
    height: 1px;
}
.load-more-tip {
    width: 100%;
    text-align: center;
    padding: 20px 0;
    color: #84948e;
    font-size: 14px;
}
.pagination-container{
    display: flex;
    justify-content: flex-end;
    padding-right: 35px;
}
</style>
