<template>
  <div class="hz--demo">
    <HzCard class="margint10">
      <template #header>
        <div class="clearfix">
          <span class="hz-card-title">{{ title }}</span>
          <HzButton
            class="float-right"
            type="primary"
            link
            @click="handleClick"
          >
            <span class="hzicon-code float-left paddingr5" />查看源码
          </HzButton>
        </div>
      </template>
      <div class="text item">
        <slot />
      </div>
    </HzCard>
    <!--查看源码弹窗 start-->
    <HzDialog
      v-model="codeDialog"
      custom-class="code-dialog"
      :title="title"
      width="80%"
    >
      <div id="codediv">
        <pre
          v-highlightjs="sourceCode"
          class="code-pre"
        ><code class="html" /></pre>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <HzButton type="primary" @click="codeDialog = false">关闭</HzButton>
        </span>
      </template>
    </HzDialog>
    <!--查看源码弹窗 end-->
  </div>
</template>

<script setup>
import { ref } from "vue";
defineOptions({
  name: "HzViewCode",
});
const props = defineProps({
  title: {
    //标题
    type: String,
    default: "标题",
  },
  sourceCode: {
    //源码
    type: String,
    default: "",
  },
  md: {
    type: String,
    default: "",
  },
});

const codeDialog = ref(false);
const handleClick = () => {
  codeDialog.value = true;
};
</script>

<style scoped lang="scss" src="@/styles/modules/demo/index.scss"></style>
<style scoped lang="scss">
::v-deep .code-dialog {
  max-height: 70vh;

  .el-dialog__body {
    padding: 0 16px;
    max-height: calc(70vh - 110px);
    overflow-y: auto;
  }
}

.code-pre {
  position: relative;
  border: 1px dashed rgb(170, 170, 170);
  border-left: 2px solid #42b883;
  border-radius: 3px;
  overflow-y: auto;
  max-height: calc(70vh - 110px);
  box-sizing: border-box;
  padding-left: 40px;

  .hljs {
    margin-left: 28px;
  }

  ::v-deep .line-numbers-rows {
    position: absolute;
    top: 0;
    left: 0;
    width: 28px;
    padding: 0.5em 3px 0.5em 0;
    background: #eee;
    box-sizing: border-box;
    border-radius: 3px 0 0 3px;

    li {
      width: 100%;
      font-size: 14px;
      text-align: right;
    }
  }
}
.clearfix {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
