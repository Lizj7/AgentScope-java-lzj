<template>
  <div class="hz--demo">
    <HzCard>
      <template #header>
        <div>
          <span class="hz-card-title">本地开发环境配置</span>
        </div>
      </template>
      <pre>{{ sourceCode }}</pre>
    </HzCard>
    <HzCard>
      <template #header>
        <div>
          <span class="hz-card-title">服务器打包环境配置</span>
        </div>
      </template>
      <pre>{{ sourceCode1 }}</pre>
    </HzCard>
  </div>
</template>
<script setup>
// 查看源码
import sourceCode from "./md/env.js";
import sourceCode1 from "./md/env1.js";
</script>
<style lang="scss" scoped>
:deep(.el-card__header) {
  line-height: normal;
}
pre {
  line-height: 1.5;
}
</style>
<style scoped lang="scss" src="../../styles/modules/demo/index.scss"></style>
