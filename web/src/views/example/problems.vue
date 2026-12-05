<template>
  <div class="hz--demo">
    <div class="f-mt10 button-wrap">
      <div class="button-title">项目配置类问题</div>
    </div>

    <HzCard>
      <template #header>
        <div class="clearfix">
          <span class="hz-card-title"
            >1.(UOS系统)启动项目时遇到vue-cli-service无权限问题</span
          >
        </div>
      </template>
      <div class="text item text-box">
        <p>
          在项目根目录下打开终端，输入<span class="red"
            >chmod 777 node_modules/.bin/vue-cli-service</span
          >
          进行权限配置
        </p>
      </div>
    </HzCard>

    <HzCard>
      <template #header>
        <div class="clearfix">
          <span class="hz-card-title"
            >2.(UOS系统)启动项目时遇到watcher超出最大限制</span
          >
        </div>
      </template>
      <div class="text item text-box">
        <p>
          在项目根目录下打开终端，输入<span class="red"
            >echo fs.inotify.max_user_watches=524288 | sudo tee -a
            /etc/sysctl.conf && sudo sysctl -p</span
          >
          进行权限配置
        </p>
      </div>
    </HzCard>

    <div class="f-mt10 button-wrap">
      <div class="button-title">框架代码类问题</div>
    </div>
  </div>
</template>

<style scoped lang="scss" src="@/styles/modules/demo/index.scss"></style>
<style scoped lang="scss">
.code-pre {
  position: relative;
  border: 1px dashed rgb(170, 170, 170);
  border-left: 2px solid #42b883;
  border-radius: 3px;
  overflow-y: auto;
  max-height: calc(70vh - 110px);
  box-sizing: border-box;

  .hljs {
    margin-left: 28px;
  }

  :deep(.line-numbers-rows) {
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

.red {
  color: red;
}

:deep(.el-card) {
  margin-top: 10px !important;
}
</style>
