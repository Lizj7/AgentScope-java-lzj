<script setup>
import { onMounted, ref } from 'vue'
import AppShell from '../layouts/AppShell.vue'
import ErrorNotice from '../components/common/ErrorNotice.vue'
import { customerRelationsApi } from '../api/modules/customer-relations'
import { percent, relationLabel } from '../utils/display'
const keyword = ref('')
const items = ref([])
const loading = ref(false)
const error = ref('')
let controller
async function search() {
  controller?.abort()
  controller = new AbortController()
  loading.value = true
  error.value = ''
  try {
    items.value = await customerRelationsApi.list(keyword.value.trim(), controller.signal)
  }
  catch (reason) {
    if (!controller.signal.aborted)
      error.value = reason.message
  }
  finally {
    loading.value = false
  }
}
onMounted(() => void search())
</script>

<template>
  <AppShell title="客户关系" eyebrow="RELATIONSHIP INTELLIGENCE">
    <section class="panel">
      <div class="relation-toolbar">
        <div><h3>客户关系查询</h3><p>查询金融、房地产、运输等行业的演示关系数据</p></div>
        <form @submit.prevent="search">
          <label class="sr-only" for="relation-keyword">企业名称或编码</label>
          <input id="relation-keyword" v-model="keyword" maxlength="200" placeholder="企业名称或编码" />
          <button :disabled="loading">{{ loading ? '查询中…' : '查询' }}</button>
        </form>
      </div>
      <div class="simulation-banner">演示模拟数据：页面中的企业关系与风险指标仅用于功能演示，不代表真实存续关系或风险结论。</div>
      <ErrorNotice :message="error" />
      <div class="table-scroll">
        <div class="relation-table">
          <div class="relation-head"><span>源企业</span><span>关系</span><span>目标企业</span><span>持股</span><span>风险权重</span><span>置信度</span></div>
          <div v-if="!loading && !items.length" class="empty">没有匹配的关系记录。</div>
          <div v-for="item in items" :key="item.id" class="relation-row">
            <span><strong>{{ item.source_customer_name }}</strong><small>{{ item.source_customer_code }}</small></span>
            <span><b>{{ relationLabel(item.relation_type) }}</b><small>{{ item.relation_direction }}</small></span>
            <span><strong>{{ item.target_customer_name }}</strong><small>{{ item.target_customer_code }}</small></span>
            <b>{{ percent(item.ownership_pct) }}</b><b>{{ percent(item.risk_weight) }}</b><b>{{ percent(item.confidence) }}</b>
          </div>
        </div>
      </div>
    </section>
  </AppShell>
</template>
