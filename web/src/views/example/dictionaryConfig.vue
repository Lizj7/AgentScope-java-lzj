<template>
  <div class="hz--demo">
    <div class="f-mt10 button-wrap">
      <div class="button-title">字典配置</div>
      <div class="button-title2"></div>
    </div>

    <HzCard>
      <template #header>
        <div class="clearfix">
          <span class="hz-card-title">字典配置注意点</span>
        </div>
      </template>
      <div class="text item text-box">
        <p>
          1、建议在自己的项目中添加公共的字典配置的页面，<span class="red"
            >*字典管理路径为：/riskAgentWeb/dictionaries/publicDictionaries</span
          >
        </p>
        <p>
          2、自己项目的服务名称(app-name)需要在自己项目的环境配置文件中进行配置
        </p>
      </div>
    </HzCard>

    <HzCard>
      <template #header>
        <div class="clearfix">
          <span class="hz-card-title">字典配置</span>
        </div>
      </template>
      <div class="text item text-box">
        <p>
          <img
            src="../../assets/images/example/dictionaryConfig1.png"
            style="width: 600px; height: 300px"
          />
        </p>
      </div>
    </HzCard>
  </div>
</template>

<script setup></script>

<style scoped lang="scss">
.red {
  color: red;
}

.text-box p {
  font-size: 13px;
  line-height: 20px;
  margin-bottom: 5px;

  img {
    width: 80%;
  }
}

:deep(.el-card__header) {
  line-height: normal;
}

.file-box {
  background-color: black;
  color: #fff;
  font-size: 13px;
  line-height: 1.2;
  font-family: Verdana;
}
</style>
<style scoped lang="scss" src="../../styles/modules/demo/index.scss"></style>
