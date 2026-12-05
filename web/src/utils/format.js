import { typeOf } from './utils';
import { isMoney, isRate } from './backup';

/**
 * 用于处理 JSON 数据提交前的预处理函数，主要功能包括去除空值、格式化金额和百分比数据
 * @param date {String} 需要校验的数字
 * @return {Boolean} 校验之后的结果
 * */
export function toJsonData(jsonData) {
    const data = JSON.parse(JSON.stringify(jsonData)); // 深拷贝原始数据
    for (const key in data) {
        if (typeOf(data[key]) === 'array') {
            // data[key] = data[key]; // 数组类型保持原样
            continue; // 数组类型保持原样
        } else if (typeOf(data[key]) === 'object') {
            data[key] = toJsonData(data[key]); // 递归处理嵌套对象
        } else {
            data[key] = String(data[key]).trim(); // 转为字符串并去首尾空格
            
            // 处理空值或'null'的情况
            if (!data[key] || data[key] === 'null') {
                delete data[key]; // 删除空字段
            } else {
                // 处理金额数据（含千分位逗号）
                const regMoney = /^[1-9]{1}[0-9]{0,2}(\,[0-9]{3})+(\.[0-9]{2})$/;
                if (regMoney.test(data[key])) {
                    data[key] = isMoney(data[key]); // 调用金额处理方法（移除逗号）
                }
                
                // 处理百分比利率（如4.2500% → 0.0425）
                const regRate = /^(?!0\.0000)(\d{1,4}(\.\d{4})|(100.0000))$/;
                if (regRate.test(data[key])) {
                    data[key] = isRate(data[key]); // 调用利率转换方法
                }
            }
        }
    }
    return data;
}


/**
 * 金额格式化函数
 * @param {string|number} value   - 要格式化的值
 * @param {number} decimals       - 保留小数位数（默认2）
 * @param {string} decPoint      - 小数点符号（默认'.'）
 * @param {string} thousandsSep  - 千分位符号（默认','）
 * @return {string} 格式化后的金额字符串
 */
export function moneyformat(value, decimals, dec_point, thousands_sep) {
  //格式化的数字，保留几位小数，小数点符号，千分位符号
  // eslint-disable-next-line eqeqeq
  if (value === "" || value === undefined) {
    return "";
  }
  const number = String(value).replace(/[^0-9+-Ee.]/g, "");
  const n = !isFinite(Number(number)) ? 0 : Number(number);
  const prec = !isFinite(Number(decimals)) ? 2 : Math.abs(decimals);
  const sep = typeof thousands_sep === "undefined" ? "," : thousands_sep;
  const dec = typeof dec_point === "undefined" ? "." : dec_point;
  let s = "";
  // eslint-disable-next-line no-shadow
  const toFixedFix = function (n, prec) {
    const k = Math.pow(10, prec);
    return String(Math.round(n * k) / k);
  };
  s = (prec ? toFixedFix(n, prec) : String(Math.round(n))).split(".");
  const re = /(-?\d+)(\d{3})/;
  while (re.test(s[0])) {
    s[0] = s[0].replace(re, "$1" + sep + "$2");
  }
  if ((s[1] || "").length < prec) {
    s[1] = s[1] || "";
    s[1] += new Array(prec - s[1].length + 1).join("0");
  }
  return s.join(dec);
}


/**
* 功能：获得千分位格式字符串
 * @param num{string}  需要转换的金额
 * @return {String} 转换后的字符串
* */
export function toCurrency(num) {
  return moneyformat(num);
  // let str = num === null || num === undefined ? '' : num;
  // return str.toString().replace(/^-?\d+/g, m => m.replace(/(?=(?!\b)(\d{3})+$)/g, ','))
}


/**
 * 功能：日期格式转换
 * @param date{string}  需要转换的日期
 * @param type{string}  转换的类型 day:年月日  month:年月  year:年 time:年
 * @return {String} 转换后的日期字符串
 * */
export function formatDate(
    dateInput,
    format = 'YYYY-MM-DD',
    options = { strict: false }
) {
    // 输入处理
    let date;
    if (!dateInput) {
        return '';
    }
    if (dateInput instanceof Date) {
        date = dateInput;
    } else if (typeof dateInput === 'string') {
        date = new Date(dateInput.replace(/-/g, '/'));
    } else if (typeof dateInput === 'number') {
        date = new Date(dateInput);
    } else if (options.strict) {
        throw new Error('Invalid date input');
    } else {
        return '';
    }

    // 格式预设
    const PRESETS = {
        day: 'YYYY-MM-DD',
        month: 'YYYY-MM',
        year: 'YYYY',
        time: 'YYYY-MM-DD HH:mm:ss'
    };
    const formatStr = PRESETS[format] || format;

    // 格式化逻辑
    const pad = (num) => num.toString().padStart(2, '0');
    const tokens = {
        YYYY: date.getFullYear(),
        MM: pad(date.getMonth() + 1),
        DD: pad(date.getDate()),
        HH: pad(date.getHours()),
        mm: pad(date.getMinutes()),
        ss: pad(date.getSeconds()),
        SSS: date.getMilliseconds().toString().padStart(3, '0')
    };

    return formatStr.replace(
        /(YYYY|MM|DD|HH|mm|ss|SSS)/g,
        (match) => tokens[match]
    );
}

/**
 * 账号格式* 只支持数字输入四位一个空格
 * @param val {String} 要转换的字符串
 * @return {String} 转换后的字符串
 */
export function cardNum(val) {
    var cardVal = val;
    return cardVal.replace(/[^0-9]/g, '').replace(/(\d{4})(?=\d)/g, '$1 ');
}

/**
 * 移除空格
 * @param val {String} 要转换的字符串
 * @return {String} 转换后的字符串
 */
export function removeSpace(val) {
    var cardVal = val;
    return cardVal.replace(/\s/g, '');
}

/**
 * 数值精度处理函数
 * @param {number} num - 要处理的数字
 * @param {number} precision - 要保留的小数位数
 * @returns {number} 处理后的数字
 * @description
 * 实现原理：
 * 1. 将数字乘以10的precision次方
 * 2. 对结果进行四舍五入
 * 3. 再除以10的precision次方
 * 示例：
 * toPrecision(1.23456, 2) => 1.23
 * toPrecision(1.235, 2) => 1.24
 */
export function toPrecision(num, precision) {
    return parseFloat(Math.round(num * Math.pow(10, precision)) / Math.pow(10, precision));
}

/**
 * 功能：设置并校验数值
 * @param {number} newVal - 要设置的原始数值
 * @param {number} [precision] - 小数点精度（保留几位小数）
 * @param {number} [max] - 允许的最大值（数值超过此值会取max）
 * @param {number} [min] - 允许的最小值（数值低于此值会取min）
 * @returns {number} 处理后的数值
 */
export function setCurrentValue(val, precision, max, min) {
    let newVal = val;
    if (typeof val === 'number' && precision !== undefined) {
        newVal = toPrecision(val, precision);
    }
    if (typeof max === 'number' && val >= max) {
        newVal = max;
    }
    if (typeof min === 'number' && val <= min) {
        newVal = min;
    }
    return newVal;
}

/**
 * 功能：数字格式转换器
 * @param {string|number} value - 要转换的值
 * @param {number} [precision] - 要保留的小数位数（不传则不处理精度）
 * @param {number} [max] - 允许的最大值（超过则取最大值）
 * @param {number} [min] - 允许的最小值（超出则根据needMin处理）
 * @param {boolean} [needMin=true] - 当转换失败时是否返回最小值 
 * @returns {number} 转换后的数字
 */
export function toNumber(value, precision, max, min, needMin = true) {
    const newVal = value === '' ? undefined : Number(parseFloat(value));
    if (!isNaN(newVal)) {
        return setCurrentValue(newVal, precision, max, min);
    }
    return needMin? min || 0 : min;
}