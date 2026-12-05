### utils

```
export default {
  /** 类型判断 **/
  typeOf,
  /** 对象/数组深拷贝 **/
  deepCopy,
  /** 判断当前界面的表单是否被修改 **/
  isModify,
  /** 获取url参数 **/
  getQueryString,
  /** NaN,null,undefined判断 **/
  specialValJudge,
  /** 获取项目根路径 **/
  getUrlroot,
  /** 判断+0（0就是+0）和-0 **/
  isNegativeZero,
  /** 日期比对 **/
  dateCompare,
  /** 传入的非标准日期格式转换为标准的日期格式 **/
  parseDate
};
```

### rules

```
export default {
  /** 只支持数字输入四位一个空格 **/
  cardNum,
  /** 移除空格 **/
  removeSpace,
  /** 组织机构代码校验 **/
  ORG_CODE,
  /** 贷款证编号校验 **/
  LOAN_CARD,
  /** 身份证校验 **/
  ID,
  /** 邮编格式校验 **/
  POST_CODE
};
```

### cashFormat(金额格式化)

```
export default {
  /** 转换为中文金额表示 **/ //重点
  toChineseCash,
  /** 为金额添加,分割符 **/
  toCashWithComma,
  /** 为金额添加,分割符 **/ //重点
  toCashWithCommaForNew,
  /** 为金额移除,分割符 **/ //重点
  removeComma,
  /** 将小数点前的数字转换为中文货币表示 **/
  convertIntegerToChineseCash,
  /** 将小数点后的数字转换为中文货币表示 **/
  convertDecimalToChineseCash,
  /** 判断是否为浮点数 **/
  isFloat,
  /** 为数字添加逗号分隔符 **/
  addComma,
  /** 阿拉伯数字转换为普通中文汉字形式 **/  //重点
  numToChinese,
  /** 浮点数转中文汉字 **/
  numToChineseFloat,
  /** 非浮点数转中文汉字 **/
  numToChineseNor,
  /** 小数点后面的转中文 **/
  numToChinesePoint
};
```

request(http请求以及响应拦截器即异常处理)

auth