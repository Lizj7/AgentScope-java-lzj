/* eslint-disable */
/* prettier-ignore */
module.exports = {
  env: {
    browser: true,
    es2021: true,
    node: true
  },
  globals: {
    defineOptions: 'readonly',
    defineProps: 'readonly',
    defineEmits: 'readonly',
    defineExpose: 'readonly',
    withDefaults: 'readonly'
  },
  extends: [
    // [LOCAL-DEV] 行内私有 preset 本地无依赖，注释保留以便切回内网恢复
    // require.resolve('./node_modules/@hzbank/eslint-prettier-preset/config/vue3All.js'),
    // 补充Vue3推荐规则
    'plugin:vue/vue3-recommended'
  ],
  rules: {
    // —— 基本规则 ——
    'no-console': process.env.NODE_ENV === 'production' ? 'error' : 'off', // 生产环境禁用console
    'no-debugger': process.env.NODE_ENV === 'production' ? 'error' : 'off', // 生产环境禁用debugger
    /*"off"或者0    //关闭规则关闭
      "warn"或者1    //在打开的规则作为警告（不影响退出代码）
      "error"或者2    //把规则作为一个错误（退出代码触发时为1）*/
    'no-alert': 0, //禁止使用alert confirm prompt
    'no-array-constructor': 2, //禁止使用数组构造器
    'no-caller': 1, //禁止使用arguments.caller或arguments.callee
    'no-catch-shadow': 2, //禁止catch子句参数与外部作用域变量同名
    'no-class-assign': 2, //禁止给类赋值
    'no-cond-assign': 2, //禁止在条件表达式中使用赋值语句
    'no-const-assign': 2, //禁止修改const声明的变量
    'no-constant-condition': 2, //禁止在条件中使用常量表达式 if(true) if(1)
    'no-continue': 0, //禁止使用continue
    'no-control-regex': 2, //禁止在正则表达式中使用控制字符
    'no-delete-var': 2, //不能对var声明的变量使用delete操作符
    'no-div-regex': 1, //不能使用看起来像除法的正则表达式/=foo/
    'no-dupe-keys': 2, //在创建对象字面量时不允许键重复 {a:1,a:1}
    'no-dupe-args': 2, //函数参数不能重复
    'no-duplicate-case': 2, //switch中的case标签不能重复
    'no-else-return': 2, //如果if语句里面有return,后面不能跟else语句
    'no-empty': 2, //块语句中的内容不能为空
    'no-empty-character-class': 2, //正则表达式中的[]内容不能为空不能有未定义的变量
    'no-empty-label': 0, //禁止使用空label
    'no-eq-null': 2, //禁止对null使用==或!=运算符
    'no-eval': 1, //禁止使用eval
    'no-ex-assign': 2, //禁止给catch语句中的异常参数赋值
    'no-extend-native': 2, //禁止扩展native对象
    'no-extra-bind': 2, //禁止不必要的函数绑定
    'no-extra-boolean-cast': 2, //禁止不必要的bool转换
    'no-extra-parens': 0, //禁止非必要的括号
    'no-extra-semi': 0, //禁止多余的冒号
    'no-func-assign': 2, //禁止重复的函数声明
    'no-implicit-coercion': 1, //禁止隐式转换
    'no-implied-eval': 2, //禁止使用隐式eval
    'no-inner-declarations': [2, 'functions'], //禁止在块语句中使用声明（变量或函数）
    'no-invalid-regexp': 2, //禁止无效的正则表达式
    'no-lonely-if': 2, //禁止else语句内只有if语句
    'no-loop-func': 1, //禁止在循环中使用函数（如果没有引用外部变量不形成闭包就可以）
    'linebreak-style': [0, 'windows'], //换行风格
    'no-multi-spaces': 1, //不能用多余的空格
    'no-multi-str': 2, //字符串不能用\换行
    'no-multiple-empty-lines': [1, {max: 2}], //空行最多不能超过2行
    'no-new': 1, //禁止在使用new构造一个实例后不赋值
    'no-octal': 2, //禁止使用八进制数字
    'no-octal-escape': 1, //禁止使用八进制转义序列
    'no-param-reassign': 2, //禁止给参数重新赋值
    'no-proto': 2, //禁止使用__proto__属性
    'no-redeclare': 2, //禁止重复声明变量
    'no-regex-spaces': 2, //禁止在正则表达式字面量中使用多个空格 /foo bar/
    'no-return-assign': 1, //return 语句中不能有赋值表达式
    'no-script-url': 0, //禁止使用javascript:void(0)
    'no-self-compare': 2, //不能比较自身
    'no-shadow': 0, //外部作用域中的变量不能与它所包含的作用域中的变量或参数同名
    'no-shadow-restricted-names': 2, //严格模式中规定的限制标识符不能作为声明时的变量名使用
    'no-spaced-func': 2, //函数调用时 函数名与()之间不能有空格
    'no-sparse-arrays': 2, //禁止稀疏数组， [1,,2]
    'no-trailing-spaces': 0, //一行结束后面不要有空格
    'no-this-before-super': 0, //在调用super()之前不能使用this或super
    'no-throw-literal': 2, //禁止抛出字面量错误 throw "error";
    'no-undef': 2, //不能有未定义的变量
    'no-undef-init': 0, //变量初始化时不能直接给它赋值为undefined
    'no-undefined': 0, //不能使用undefined
    'no-unexpected-multiline': 2, //避免多行表达式
    'no-underscore-dangle': 0, //标识符不能以_开头或结尾
    'no-unneeded-ternary': 2, //禁止不必要的嵌套 var isYes = answer === 1 ? true : false;
    'no-unreachable': 2, //不能有无法执行的代码
    'no-unused-expressions': 0, //禁止无用的表达式
    'no-unused-vars': [0, {vars: 'all', args: 'after-used'}], //不能有声明后未被使用的变量或参数
    'no-use-before-define': 2, //未定义前不能使用
    'no-useless-call': 2, //禁止不必要的call和apply
    'no-void': 2, //禁用void操作符
    'no-var': 0,
    //禁用var，用let和const代替
    'no-warning-comments': [
      1,
      {terms: ['todo', 'fixme', 'xxx'], location: 'start'},
    ], //不能有警告备注
    'no-with': 2, //禁用with

    'array-bracket-spacing': [2, 'never'], //是否允许非空数组里面有多余的空格
    'arrow-parens': 0, //箭头函数用小括号括起来
    'arrow-spacing': 0, //=>的前/后括号
    'accessor-pairs': 0, //在对象中使用getter/setter
    'block-scoped-var': 0, //块语句中使用var
    'brace-style': [1, '1tbs'], //大括号风格
    'callback-return': 0, //避免多次调用回调什么的
    camelcase: 0, //强制驼峰法命名
    'comma-dangle': 0, //对象字面量项尾不能有逗号
    'comma-spacing': 0, //逗号前后的空格
    'comma-style': [2, 'last'], //逗号风格，换行时在行首还是行尾
    complexity: [0, 11], //循环复杂度
    'computed-property-spacing': [0, 'never'], //是否允许计算后的键名什么的
    'consistent-return': 0, //return 后面是否允许省略
    'consistent-this': [2, 'that'], //this别名
    'constructor-super': 0, //非派生类不能调用super，派生类必须调用super
    curly: [2, 'all'], //必须使用 if(){} 中的{}
    'default-case': 2, //switch语句最后必须有default
    'eol-last': 0, //文件以单一的换行符结束
    eqeqeq: 0, //必须使用全等
    //缩进风格
    'init-declarations': 0,
    //声明时必须赋初值
    'lines-around-comment': 0, //行前/行后备注
    'new-parens': 2, //new时必须加小括号
    'newline-after-var': 0,
    //变量声明后是否需要空一行
    'object-curly-spacing': [0, 'never'], //大括号内是否允许不必要的空格
    'object-shorthand': 0, //强制对象字面量缩写语法
    'one-var': 0, //连续声明
    quotes: 0, //引号类型 `` "" ''
    'quote-props': [0, 'always'],
    //对象字面量中的属性名是否强制双引号
    radix: 0,
    //parseInt必须指定第二个参数
    semi: [0, 'always'],
    //语句强制分号结尾
    'semi-spacing': [0, {before: false, after: true}], //分号前后空格
    'space-in-parens': [0, 'never'], //小括号里面要不要有空格
    'space-before-blocks': 0,
    'space-return-throw-case': 0,
    //return throw case后面要不要加空格
    'space-unary-ops': [0, {words: true, nonwords: false}], //一元运算符的前/后要不要加空格
    'spaced-comment': 0, //注释风格要不要有空格什么的
    strict: 0,
    //使用严格模式
    'use-isnan': 2,
    //禁止比较时使用NaN，只能用isNaN()
    'valid-typeof': 2, //必须使用合法的typeof的值
    'vars-on-top': 2, //var必须放在作用域顶部
    'wrap-iife': [2, 'inside'], //立即执行函数表达式的小括号风格
    'wrap-regex': 0,
    //正则表达式字面量用小括号包起来
    indent: 0, // 关闭基础缩进检查（由prettier处理）
    'vue/html-indent': 0, // 关闭模板缩进检查
    'vue/require-default-prop': 0, // 关闭props必须默认值检查
    'vue/max-attributes-per-line': 0, // 关闭每行属性数量限制
    'vue/no-unused-vars': 0, // 关闭未使用变量检查（由基础规则覆盖）
    'vue/first-attribute-linebreak': 0, // 关闭属性换行强制要求
    'vue/html-closing-bracket-newline': 0, // 关闭闭合标签换行强制要求
    'vue/v-on-event-hyphenation': 0, // 关闭事件名必须使用连字符
    'vue/singleline-html-element-content-newline': 0, // 关闭单行元素内容换行强制要求
    'vue/html-self-closing': 0, // 关闭自闭合标签强制要求
    'vue/require-prop-types': 0, // 关闭props类型检查强制要求
    'no-async-promise-executor': 0, // 关闭不允许使用异步promise执行器
    'vue/require-explicit-emits': 0, // 关闭必须明确声明触发的事件
  },
  overrides: [
    {
      files: ['**/*.js'],
      rules: {
        'no-undef': 'error'
      }
    },
    {
      files: ['**/*.vue'],
      rules: {
        'vue/multi-word-component-names': 'off',
        'prefer-const': 'off'
      }
    }
  ],
  parserOptions: {
    parser: '@babel/eslint-parser',
    ecmaVersion: 2020,
    sourceType: 'module'
  }
};
