import { toCurrency, toNumber } from "@/utils/format";
import {
  typeOf,
  validate,
  strLen,
  download,
  filterToArray,
  transToForm,
  transToForm2,
  deepCopy
} from "@/utils/utils";
import { isExistValue } from '@/utils/validate';
import { execCopy } from '../hwzVue/HwzExecCopy';

const hwz = {
  install(app, options) {
    // 全局属性
    app.config.globalProperties.$toCurrency = toCurrency;
    app.config.globalProperties.$toNumber = toNumber;
    app.config.globalProperties.$typeof = typeOf;
    app.config.globalProperties.$validate = validate;
    app.config.globalProperties.$strLen = strLen;
    app.config.globalProperties.$download = download;
    app.config.globalProperties.$filterToArray = filterToArray;
    app.config.globalProperties.$transToForm = transToForm;
    app.config.globalProperties.$transToForm2 = transToForm2;
    app.config.globalProperties.$deepCopy = deepCopy;
    app.config.globalProperties.$isExistValue = isExistValue;
    app.config.globalProperties.$execCopy = execCopy;

    // 如果有指令也可以在这里注册
    // app.directive('my-directive', {...})
  },
};

export default hwz;
