# source-code-app-template

## 名词定义

基础源码模板: 基础源码模板为技术栈 + 打包配置优化,如：vue3.2 + pinia + axios + vue-router + 标准项目结构目录定义 + 工具类 + 打包构建相关配置,即未引入对应平台的UI组件及适配信息。

源码模板: 可直接用于初始化源码仓库的模板

## 下载依赖

```
npm install
```

### 启动项目

```
npm run dev
```

### 打包

```
npm run build:test/uat/prod
```

```
source-code-app-template
├── dist/                  # 打包构建产物
├── node_modules           # 项目依赖
├── public                 # 静态资源
├── src/                   # 源码目录
│   ├── apis/              # 接口方法定义
│   │   ├── config.js      # 方法配置文件 key为方法名 value为请求方式及请求地址
│   │   ├── HttpClient.js  # 通用网络请求类 可自行拓展
│   │	└── index.js       # 根据配置文件生成api方法并导出
│	├── assets             # 静态资源存放路径,如字体包、图片等
│   ├── components         # 组件存放路径
│	├── router             # 路由相关配置
│   ├── stores             # 状态机配置  子状态机定义于该文件夹下创建新文件夹
│   ├── styles             # 通用样式存放路径 新增样式文件于global.scss引入即可
│   ├── utils              # 工具类存放路径
│   ├── views|pages        # 业务页面存放路径
|      ├─ AboutView.vue
│      └─ HomeView.vue
│   ├── App.vue            # 入口vue文件 通常于此处进行路由布局
│   └── main.js            # 应用入口文件
├── .env                   # 通用环境变量配置文件
├── .env.development       # 开发环境变量配置文件
├── .env.production        # 生产环境变量配置文件
├── .env.test              # 测试环境变量配置文件
├── .env.uat               # 验证环境变量配置文件
├── .gitignore             # Git忽略规则
├── .npmrc       	         # npm镜像源配置文件
├── babel.config.js        # babel配置文件
├── package.json  	       # 项目配置文件
├── README.md  	           # 项目说明文档
└── vue.config.js          # 打包构建配置
```

启动项目可能会报 Error: ENOSPC: System limit for number of file watchers reached, watch '/data/VDB1/projects/source-code-app-template/node_modules/vue-router/node_modules/@vue/devtools-api'
Watchpack Error (watcher): Error: ENOSPC: System limit for number of file watchers reached, watch '/data/VDB1/projects/source-code-app-template/node_modules/vue-router/node_modules/@vue'
用sudo sysctl fs.inotify.max_user_watches=524288解决
