<template>
  <div class="hz--demo">
    <div class="f-mt10 button-wrap">
      <div class="button-title">菜单角色配置</div>
      <div class="button-title2"></div>
    </div>

    <HzCard>
      <template #header>
        <div>
          <span class="hz-card-title">路由配置注意点</span>
        </div>
      </template>
      <div class="text item text-box">
        <p>
          1、新项目配置路由需要先进入到测试环境中的<a
            href="https://risk.hzbtest:8443/riskAgentWeb/system/appManage"
            target="_blank"
            ><span class="red f-wb">风险数据管理平台</span></a
          >
          中的服务管理新增自己的新项目，<span class="red f-wb"
            >服务名称需要唯一，不能与现有服务重复</span
          >，之后在菜单管理及角色管理中添加新建项目下的初始菜单信息。
        </p>
        <p>
          2、建议在自己的项目中添加公共的菜单管理和角色管理的页面，<span
            class="red"
            >*菜单管理路径为：/riskAgentWeb/system/menuManage
            ,角色管理路径为：/riskAgentWeb/system/roleManage</span
          >
        </p>
        <p>
          3、自己项目的服务名称(app-name)需要在自己项目的环境配置文件中进行配置
        </p>
      </div>
    </HzCard>

    <HzCard>
      <template #header>
        <div>
          <span class="hz-card-title">路由配置</span>
        </div>
      </template>
      <div class="text item text-box">
        <p>
          <span class="red f-wb"
            >所有的菜单需要在创建完成后点击编辑去绑定角色！</span
          >
        </p>
        <p>1、创建一级主菜单</p>
        <p>
          <img
            src="../../assets/images/example/routerConfig1.png"
            style="width: 700px; height: 500px"
          />
        </p>
        <p>2、创建二级子菜单</p>
        <p>
          <img
            src="../../assets/images/example/routerConfig2.png"
            style="width: 700px; height: 500px"
          />
        </p>
        <p>3、创建按钮权限</p>
        <p>
          <img
            src="../../assets/images/example/routerConfig3.png"
            style="width: 700px; height: 500px"
          />
        </p>
      </div>
    </HzCard>

    <HzCard>
      <template #header>
        <div>
          <span class="hz-card-title">角色配置</span>
        </div>
      </template>
      <div class="text item text-box">
        <p>
          <img
            src="../../assets/images/example/roleConfig1.png"
            style="width: 700px; height: 500px"
          />
        </p>
      </div>
    </HzCard>
  </div>
</template>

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
</style>
<style scoped lang="scss" src="../../styles/modules/demo/index.scss"></style>
