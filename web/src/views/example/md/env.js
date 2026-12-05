export default `#管理系统验证基础配置，无需改动
VUE_APP_HEAGLE_API= '/heagle'
VUE_APP_BASE_API= '/micdatacenter'
VUE_APP_LOGIN_API= 'https://www.sso.hzbtest:8080/#/login'
VUE_APP_LOGIN_APPNO= '8888'

#获取按钮权限接口所需的app-name信息
VUE_APP_APPNAME= 'risk-xxx'
#登录页面地址
VUE_APP_LOGIN_HWZ= '/xxxx'
#访问路由地址前缀，需要和nginx配置相同
VUE_APP_STATIC = '/xxxx'
#项目后端接口前缀，不能与VUE_APP_STATIC相同
VUE_APP_BASEURL = '/risk-xxxx'
#管理系统外部页面跳转链接前缀
VUE_APP_HWZ_ORIGIN = 'https://risk.hzbtest:8443'

#下面为配置的后台代理地址，本地调试时配置
VUE_APP_TARGET = 'http://xxx.xx.xx.xx:xxxx'
`;
