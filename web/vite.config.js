import { defineConfig, loadEnv } from "vite";
import vue from "@vitejs/plugin-vue";
import Icons from "unplugin-icons/vite";
import IconsResolver from "unplugin-icons/resolver";
import AutoImport from "unplugin-auto-import/vite";
import { createHtmlPlugin } from "vite-plugin-html";
import path from "path";
import Components from "unplugin-vue-components/vite";
import { codeInspectorPlugin } from "code-inspector-plugin";
import {
  ElementPlusResolver,
  VantResolver,
} from "unplugin-vue-components/resolvers";
import eslintPlugin from "vite-plugin-eslint";
import https from "node:https";
import crypto from "node:crypto";

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "VITE_");
  const api = env.VITE_APP_BASEURL,
    target = env.VITE_APP_TARGET,
    staticPath = env.VITE_APP_STATIC || "/", // 读取环境变量中的静态资源路径，默认为相对路径
    localBypass = env.VITE_LOCAL_BYPASS === "true",
    stripApiPrefix = env.VITE_APP_PROXY_STRIP_PREFIX === "true";
  return {
    base: staticPath, // 设置 publicPath，支持不同环境灵活配置
    plugins: [
      vue(),
      createHtmlPlugin({
        minify: true,
      }),
      AutoImport({
        // 自动导入 Vue 相关函数，如：ref, reactive, toRef 等
        imports: ["vue"],
        // 自动导入 Element Plus 相关函数，如：ElMessage, ElMessageBox... (带样式)
        resolvers: [
          ElementPlusResolver(),
          VantResolver(),
          // 自动导入图标组件
          IconsResolver({
            prefix: "Icon",
          }),
        ],
        dts: false,
      }),
      Components({
        resolvers: [
          // 自动注册图标组件
          IconsResolver({
            enabledCollections: ["ep"],
          }),
          // 自动导入 Element Plus 组件
          ElementPlusResolver(),
          VantResolver(),
        ],
        dts: false,
      }),
      Icons({
        autoInstall: true,
      }),
      !localBypass &&
      eslintPlugin({
        lintOnStart: true,
        failOnError: false,
        include: ["src/**/*.js", "src/**/*.vue", "src/*.js", "src/*.vue"],
        fix: true, // 启用自动修复
      }),
      // [LOCAL-DEV] 仅本地联调模式启用：兜底 4 个依赖行内公共微服务/慧眼的只读辅助接口，避免 404 或 30s 超时弹窗
      localBypass && {
        name: "local-intranet-readonly-stub",
        configureServer(server) {
          server.middlewares.use((req, res, next) => {
            const url = (req.url || "").split("?")[0];
            const stubs = {
              [`${api}/sort/getSelectLists`]: {
                success: true,
                result: {
                  RISK_AGENT_TOOL_NAME: [],
                  RISK_AGENT_STAGE_NAME: [],
                },
              },
              [`${api}/role/findRoleList`]: {
                success: true,
                result: {
                  admin: "本地管理员",
                },
              },
              [`${api}/whiteList/mcp/huiyan/search`]: {
                success: true,
                result: { data: [] },
              },
              [`${api}/lucene/searchOperList`]: {
                success: true,
                result: [],
              },
            };
            if (Object.prototype.hasOwnProperty.call(stubs, url)) {
              res.statusCode = 200;
              res.setHeader("Content-Type", "application/json; charset=utf-8");
              res.end(JSON.stringify(stubs[url]));
              return;
            }
            next();
          });
        },
      },
      mode !== "production" &&
      codeInspectorPlugin({
        bundler: "vite",
      }),
    ].filter(Boolean),
    build: {
      // 构建产物文件夹名
      outDir: "dist",
      emptyOutDir: true, // 显式启用清空
      // 构建产物静态资源存储文件夹
      assetDir: "static",
      /**
       * 小于此阈值的导入或引用资源将内联为base64编码
       * 减少http请求次数
       */
      assetsInlineLimit: 150 * 1024,
      // 启用css代码拆分
      cssCodeSplit: true,
      /**
       * 依赖分包配置
       */
      rollupOptions: {
        output: {
          manualChunks(id) {
            // vue全家桶单独打包成成一个文件
            if (
              id.includes("node_modules/vue") ||
              id.includes("node_modules/vuex") ||
              id.includes("node_modules/vue-router")
            ) {
              return "vendorsVue";
            } else if (
              id.includes("node_modules/element-plus") ||
              id.includes("node_modules/@element-plus/icons-vue")
            ) {
              return "elementPlus";
            } else if (id.includes("node_modules/vant")) {
              return "vant";
            } else if (id.includes("node_modules")) {
              return "vendorsBase";
            }
          },
        },
      },
      /**
       * 生产构建优化
       */
      minify: "esbuild", // 使用esbuild进行压缩
      // target: 'exnext', // 编译为最新的JavaScript版本
      sourcemap: false, // 禁用sourcemap
      chunkSizeWarningLimit: 500, // 设置chunk告警阈值
    },
    /**
     * 预构建基础依赖
     */
    optimizeDeps: {
      includes: ["vue", "vue-router", "pinia", "element-plus", "vant", "axios", "highlight.js"],
    },
    resolve: {
      alias: {
        "@": path.resolve(__dirname, "src"),
        apis: path.resolve(__dirname, "src/apis"),
        views: path.resolve(__dirname, "src/views"),
        components: path.resolve(__dirname, "src/components"),
        utils: path.resolve(__dirname, "src/utils"),
        stores: path.resolve(__dirname, "src/stores"),
        jquery: "jquery/src/jquery",
        // [LOCAL-DEV] 兼容旧代码对 lodash/* 的幽灵依赖引用，映射到已安装的 lodash-es
        lodash: "lodash-es",
      },
    },
    /**
     * 本地启动服务相关配置
     */
    server: {
      host: "0.0.0.0",
      port: 7080,
      disableHostCheck: true,
      quiet: false,
      noInfo: false,
      https: false,
      proxy: {
        [`${api}/sso`]: {
            target: 'https://www.sso.hzbtest:8080/ssoPortal/ssoportal',
            changeOrigin: true,
            secure: false,
            rewrite: path => path.replace(`${api}/sso`, "sso"),
            agent: new https.Agent({
              secureOptions: crypto.constants.SSL_OP_LEGACY_SERVER_CONNECT
            })
        },
        '/micro-risk-auth-check': {
          target: 'http://www.riskpublic.hzbtest:8080',
          changeOrigin: true,
          rewrite: path => path.replace(/^\/micro-risk-auth-check/, 'micro-risk-auth-check')
        },
        [`${api}/sys`]: {
          target: 'http://www.riskpublic.hzbtest:8080/micro-risk-auth-check',
          changeOrigin: true,
          rewrite: path => path.replace(`${api}/sys`, "sys")
        },
        [`${api}/lucene`]: {
          target: 'http://www.riskpublic.hzbtest:8080/micro-risk-auth-check',
          changeOrigin: true,
          rewrite: path => path.replace(`${api}/lucene`, "lucene")
        },
        // [`${api}/api/v1`]: {
        //   target: 'http://158.2.120.145:7777',
        //   changeOrigin: true,
        //   rewrite: path => path.replace(`${api}/api/v1`, "api/v1")
        // },
        // '/risk-agent': {
        //   target,
        //   ws: true,
        //   changeOrigin: true,
        //   rewrite: (path) => path.replace(/^\/risk-agent/, '')
        // },
        [`${api}/`]: {
            target,
            ws: true,
            changeOrigin: true,
            rewrite: (path) =>
              stripApiPrefix
                ? path.replace(new RegExp(`^${api}`), "")
                : path.replace(new RegExp(`^${api}`), `${api}`)
        }
      },
    },
  };
});
