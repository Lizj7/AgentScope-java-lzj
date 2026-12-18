import merge from 'lodash/merge';
import { getCurrentInstance } from 'vue';

/***************************************************************************
 * 类型判断
 * @param obj 需要判断类型的变量
 * @returns {*} 返回判断的结果
 */
export function typeOf(obj) {
    const toString = Object.prototype.toString;
    const map = {
        '[object Boolean]': 'boolean',
        '[object Number]': 'number',
        '[object String]': 'string',
        '[object Function]': 'function',
        '[object Array]': 'array',
        '[object Date]': 'date',
        '[object RegExp]': 'regExp',
        '[object Undefined]': 'undefined',
        '[object Null]': 'null',
        '[object Object]': 'object'
    };
    return map[toString.call(obj)];
}

/***************************************************************************
 * 对象/数组深拷贝
 * @param data 需要深拷贝的数据
 * @returns {*} 返回拷贝之后的数据
 */
export function deepCopy(data) {
    const t = typeOf(data);
    let o;
    if (t === 'array') {
        o = [];
    } else if (t === 'object') {
        o = {};
    } else {
        return data;
    }

    if (t === 'array') {
        for (let i = 0; i < data.length; i++) {
            o.push(deepCopy(data[i]));
        }
    } else if (t === 'object') {
        for (const i in data) {
            o[i] = deepCopy(data[i]);
        }
    }
    return o;
}

/***************************************************************************
 * 获取url参数
 * @param {String} name url参数名
 */
export function getQueryString(name) {
    var reg = new RegExp('(^|&)' + name + '=([^&]*)(&|$)', 'i');
    var r = window.location.search.substr(1).match(reg);
    if (r !== null) {
        return unescape(r[2]);
    }
    return null;
}


/***************************************************************************
 * 功能：NaN,null,undefined判断
 * @param value  需要判断的变量
 * @return {String} 判断结果 NaN,null,undefined
 */
export function specialValJudge(value) {
    // eslint-disable-next-line no-self-compare
    if (value !== value) { //NaN判断
        return 'NaN';
    } else if (!value && typeof value !== 'undefined' && value !== 0) { //null判断
        return 'null';
    } else if (typeof value === 'undefined') { //undefined判断
        return 'undefined';
    }
}


/***************************************************************************
 * 获取项目根路径
 * @returns 返回根路径
 */
export function getUrlroot() {
    const $pathname = location.pathname
    const urlroot = localStorage.getItem('urlroot') || $pathname.substring(0, $pathname.substr(1).indexOf('/') + 1)
    const httpUrl = urlroot || process.env.VUE_APP_HTTPURL;
    return httpUrl;
}


/***************************************************************************
 * 此方法用来将传入的非标准日期格式转换为标准的日期格式并以数组的形式返回个调用对象；
 * @param   dateArr (Array)
 * @return  dateArr (Array)
 */
export function parseDate(dateArr) {
    for (let i = 0, len = dateArr.length; i < len; i++) {
        //如果当前元素不是时间里面的年份对象，则判断当前值的长度是不是小于2，如果小于2则表明当前月份或日期为个位数，在个位数前加上字符'0'即可。
        if (i > 0) {
            if (dateArr[i].length < 2) {
                dateArr[i] = '0' + dateArr[i];
            }
        }
    }
    return dateArr;
};


/***************************************************************************
 * 此方法用于比较两个指定的日期的大小，如果第一个日期大于第二个日期则返回数字1，两日期相等则返回0，第一个日期小于第二个日期则返回-1。
 * 如果只传入一个指定日期则默认为将传入的日期与当前时间作比较，此指定日期为被比较日期，将会与当前时间进行比较。返回值规则同上。
 * @param   firstDate (date string)
 * @param   lastDate  (date string)
 * @return  result    (Number)
 */
export function dateCompare(firstDate, lastDate) {
    var firstDateArr, firstDate1, lastDate1, lastDateArr, firstTime, lastTime, result;

    //将格式为2014-1-1的日期字符串转换为2014-01-01，以便转换为时间毫秒值进行比对
    firstDateArr = parseDate(firstDate.split('-'));
    firstDate1 = firstDateArr.join('-');
    //取得指定日期的毫秒值
    firstTime = Number(new Date(firstDate1));

    //如果只传入了一个日期则设定比较日期为当前时间
    if (lastDate && lastDate !== '') {
        //将格式为2014-1-1的日期字符串转换为2014-01-01，以便转换为时间毫秒值进行比对
        lastDateArr = parseDate(lastDate.split('-'));
        lastDate1 = lastDateArr.join('-');
        //取得指定日期的毫秒值
        lastTime = Number(new Date(lastDate1));
    } else {
        //如果没有传入比对日期，则比对日期为当前时间
        lastTime = Number(new Date());
    }
    //如果被比较时间大于比较时间则结果值为1
    if (firstTime > lastTime) {
        result = 1;

        //如果被比较时间小于比较时间则结果值为-1
    } else if (firstTime < lastTime) {
        result = -1;

        //如果被比较时间等于比较时间则结果值为0
    } else {
        result = 0;
    }
    return result;
};


/***************************************************************************
 * 功能：获取浏览器名字+版本字符串
 */
export function getBrowserInfo() {
    var agent = navigator.userAgent.toLowerCase();
    var regStrIe = /msie [\d.]+;/gi;
    var regStrFf = /firefox\/[\d.]+/gi
    var regStrChrome = /chrome\/[\d.]+/gi;
    var regStrSaf = /safari\/[\d.]+/gi;
    //IE
    if (agent.indexOf('msie') > 0) {
        return agent.match(regStrIe);
    }
    //firefox
    if (agent.indexOf('firefox') > 0) {
        return agent.match(regStrFf);
    }
    //Chrome
    if (agent.indexOf('chrome') > 0) {
        return agent.match(regStrChrome);
    }
    //Safari
    if (agent.indexOf('safari') > 0 && agent.indexOf('chrome') < 0) {
        return agent.match(regStrSaf);
    }
}


/*************************************************************************
 * 功能：下载文件
 * @param blob {Blob} 要下载的文件二进制数据
 * @param fileName {String} 下载文件名
 * @param bool {Boolean} 是否需要处理headers
 * */
export function download(blob, fileName, bool) {
  //res.data res.headers
  if (!fileName || !blob) {
    throw new Error("please check params");
  }
  let title = fileName;
  if (bool) {
    const content = fileName["content-disposition"];
    // content.includes('fileName=') && (title = decodeURI(content.split('fileName=')[1]));
    if (content.includes("fileName=")) {
      title = decodeURI(content.split("fileName=")[1]);
    } else if (content.includes("filename=")) {
      title = decodeURI(content.split("filename=")[1]);
    }
    title = decodeURIComponent(title);
  }
  if (window.navigator.msSaveOrOpenBlob) {
    navigator.msSaveBlob(blob, title);
  } else {
    const link = document.createElement("a");
    link.href = URL.createObjectURL(blob);
    link.download = title;
    // link.click()
    //兼容火狐
    const e = document.createEvent("MouseEvents");
    e.initEvent("click", false, false);
    link.dispatchEvent(e);
  }
}


/*********************************************************
 * 功能：根据数组中的一个对象属性排序--降序
 * @param pro {String}要排序的属性
 * @return {Array} 返回排序后的数组
 * 示例：arr.sort(comparePro('prop'));
 * */
export function comparePro(pro) {
    return (a, b) => {
        const v1 = a[pro];
        const v2 = b[pro];
        return v2 - v1;
    };
}


/**********************************************************
 * 功能：初始化天数----表示往前推多少天
 * @param v {Number} 要提前的天数
 * @return {Array} 计算后的开始结束日期
 * */
export function initDayRange(v) {
    const end = new Date();
    const start = new Date();
    start.setTime(start.getTime() - 3600 * 1000 * 24 * v);
    return [start, end];
}


/***********************************************************
 * 功能：初始化天数----表示往后推多少天
 * @param v {Number} 要推迟的天数
 * @return {Array} 计算后的开始结束日期
 * */
export function initAfterDayRange(v) {
    const start = new Date();
    const end = new Date();
    end.setTime(start.getTime() + 3600 * 1000 * 24 * v);
    return [start, end];
}


/***********************************************************
 * 功能：计算字符串长度(英文占1个字符，中文汉字占2个字符)
 * @param str {String} 要计算的字符串
 * @return {Number} 计算后的字符串长度
 * */
export function strLen(str) {
    let len = 0;
    if (!str) {
        return 0;
    }
    for (let i = 0; i < str.length; i++) {
        if (str.charCodeAt(i) > 127 || str.charCodeAt(i) == 94) {
            len += 2;
        } else {
            len++;
        }
    }
    return len;
}


/*************************************************************
 * 功能：表单验证函数 - 根据规则验证输入值并返回错误信息
 * @param {Object} rule - 验证规则对象
 * @property {Boolean} required - 是否必填
 * @property {String} type - 输入值类型 ('string' 或 'array')
 * @param {String|Array} value - 要验证的值
 * @param {Function} callback - 验证回调函数，接收Error对象作为参数
 * @param {Error} err - 错误对象，若无错误则传undefined或空
 * @param {Number} n - 最大允许长度（字符数，中文算2个字符）
 * @param {String} str - 字段名称/提示文本
 */
export function validate(rule, value, callback, n, str) {
    if (rule.required) {
        if (!value) {
            callback(new Error(`${str}不能为空!`));
        } else if (rule.type === 'array' && !value.length) {
            callback(new Error(`${str}不能为空!`));
        }
    }
    function strLenBool(bool, callback, n, str) {
        if (bool) {
            callback();
        } else {
            callback(new Error(`${str}长度不大于${n}个字符串!`));
        }
    }
    if (rule.type === 'string') {
        const bool = strLen(value) <= n;
        strLenBool(bool, callback, n, str);
    } else if (rule.type === 'array') {
        let bool = true;
        value.forEach(item => {
            bool = strLen(item) < n;
        })
        strLenBool(bool, callback, n, str);
    } else {
        callback();
    }
}


/*********************************************************************
 * 功能：平滑滚动到指定位置
 * @param {HTMLElement|Window} el - 要滚动的元素或window对象
 * @param {number} [from=0] - 起始滚动位置（像素）
 * @param {number} to - 目标滚动位置（像素）
 * @param {number} [duration=500] - 滚动动画持续时间（毫秒）
 * @param {Function} [endCallback] - 滚动结束时调用的回调函数
 */
export function scrollTop(el, from = 0, to, duration = 500, endCallback) {
    if (!window.requestAnimationFrame) {
        window.requestAnimationFrame =
            window.webkitRequestAnimationFrame ||
            window.mozRequestAnimationFrame ||
            window.msRequestAnimationFrame ||
            function (callback) {
                return window.setTimeout(callback, 1000 / 60);
            };
    }
    const difference = Math.abs(from - to);
    const step = Math.ceil(difference / duration * 50);

    function scroll(start, end, step) {
        if (start === end) {
            endCallback && endCallback();
            return;
        }

        let d = start + step > end ? end : start + step;
        if (start > end) {
            d = start - step < end ? end : start - step;
        }

        if (el === window) {
            window.scrollTo(d, d);
        } else {
            el.scrollTop = d;
        }
        window.requestAnimationFrame(() => scroll(d, end, step));
    }
    scroll(from, to, step);
}


//查询框，数据处理主要为数组转字符串,对象中提取一项转字符串----使用见test
/*
formValidateObjCopy.value = transToString(formValidateObj.value, {
    //不写规则不转化
    customerNo1: {//customerNo1会被删除
        type: 'time',//时间----范围时间
        key: ['time1','time2']//两个新的时间字段名
    },
    customerNo3: {
        type: 'array'//需要转化的数组----每一项都是字符串
    },
    customerNo6: {
        type: 'obj',//数组每项是对象
        key: 'title'//提取对象某1项
    }
});
* */
export function transToString(obj, params = {}) {
    const newObj = merge({}, obj);
    Object.keys(params).forEach(item => {
        const type = params[item].type;
        const key = params[item].key;
        //不做初始化时间操作
        if (type === 'time' && key.length === 2) {
            const arr = newObj[item];
            if (!arr) {
                return;
            }
            delete newObj[item];
            newObj[key[0]] = arr[0];
            newObj[key[1]] = arr[1];
        } else if (type === 'timeSec' && key.length === 2) {
            const arr = newObj[item];
            if (!arr) {
                return;
            }
            delete newObj[item];
            newObj[key[0]] = arr[0] ? arr[0] + ' 00:00:00' : arr[0];
            newObj[key[1]] = arr[1] ? arr[1] + ' 23:59:59' : arr[1];
        } else if (type === 'array') {
            if (key && key.length) {
                const arr = newObj[item];
                if (!arr) {
                    return;
                }
                delete newObj[item];
                for (let i = 0, len = key.length; i < len; i++) {
                    newObj[key[i]] = arr[i];
                }
            } else {
                newObj[item] = newObj[item] && newObj[item].length ? newObj[item].join(',') : undefined;
            }
        } else if (type === 'obj') {
            const list = newObj[item] ? newObj[item] : [];
            const newList = [];
            list.forEach(val => {
                newList.push(val[key]);
            });
            newObj[item] = newList.join(',');
        } else if (type === 'custom') {
            params[item].formatter(newObj)
        }
    });
    return newObj;
}


/***************************************************
 * 功能：数组类型收集
 * */
export function filterToArray(list = [], models = []) {
  const array = [];
  list.forEach((item) => {
    if (
      models.includes(item.model) ||
      item.type === "multiselect" ||
      (item.type === "select" && item.multiple) ||
      (item.type === "aliasAutocomplete" && item.multiple) ||
      (item.type === "slot" && item.multiple) ||
      (item.type === "selectTree" && item.multi)
    ) {
      array.push(item.model);
    }
  });
  return array;
}


/*
* to查询类型
* */
/*
* this.formValidateObjCopy = transToForm(this.formValidateObj,{
    //不写规则不转化
    time:[
        {
            model: 'customerNo1',
            key: ['time1','time2']//两个新的时间字段名
        }
    ],
    array: [
        'customerNo3'//需要转化的数组----每一项都是字符串
    ],
    // obj: [
    //     {
    //         model: 'title1',//提取对象某1项
    //         key: ['customerNo3']
    //     },
    //     {
    //         model: 'title2',//提取对象某1项
    //         key: ['customerNo3']
    //     }
    // ]
});
* */
export function transToForm(obj, params = {}) {
  const newObj = merge({}, obj);
  for (const k in params) {
    const item = params[k];
    //不做初始化时间操作
    if (k === "time") {
      item.forEach((v) => {
        const arr = newObj[v.model] || [];
        delete newObj[v.model];
        newObj[v.key[0]] = arr[0];
        newObj[v.key[1]] = arr[1];
      });
    } else if (k === "cascader") {
      item.forEach((v) => {
        const arr = newObj[v] || [];
        delete newObj[v];
        newObj[v] = arr.map((item) => item.join("-")).join(",");
      });
    } else if (k === "cascader1") {
      item.forEach((v) => {
        const arr = newObj[v] || [];
        delete newObj[v];
        newObj[v] = arr.map((item) => item.join("-")).join("|");
      });
    } else if (k === "cascaderAfloan") {
      //级联根据贷后模式 特殊处理
      item.forEach((v) => {
        const arr = newObj[v] || [];
        delete newObj[v];
        newObj[v] = arr.map((item) => item.join("|")).join(",");
      });
    } else if (k === "array") {
      item.forEach((v) => {
        const arr = newObj[v] || [];
        const cArr = [];
        delete newObj[v.model];
        if (arr.length && arr[0] && typeOf(arr[0]) === "array") {
          arr.forEach((o) => {
            o.forEach((res, eq) => {
              cArr[eq] = cArr[eq] || [];
              cArr[eq].push(res);
            });
          });
          newObj[v] = cArr
            .map((ca) => {
              return Array.from(new Set(ca));
            })
            .join("|");
        } else {
          newObj[v] = arr.join(",");
        }
      });
    }
  }
  for (const k in newObj) {
    if ([null, undefined, ""].includes(newObj[k])) {
      delete newObj[k];
    }
  }
  return newObj;
}

/*
* 功能：ES查询数据处理
* */
export function transToForm2(obj, formList) {
    const formValidateObj = deepCopy(obj);
    const toList = [];//转化后的数组
    formList.forEach(item => {
        if (!(item.dataDeal && item.dataDeal.length >= 2)) {
            throw new Error('please enter property dataDeal');
        }
        const { model: itemNo, dataDeal: [dataType, dealType, other] } = item;
        if (!other || typeOf(other) === 'string' && other === 'string') {
            //不存在,或者other为'string'
            toList.push({
                data1: formValidateObj[itemNo],
                dataType,
                dealType,
                itemNo
            });
        } else if (typeOf(other) === 'string' && other === 'array') {
            //存在,或者other为'array'
            toList.push({
                data1: formValidateObj[itemNo] ? formValidateObj[itemNo].join(',') : '',
                dataType,
                dealType,
                itemNo
            });
        } else if (typeOf(other) === 'object') {
            if (other.type === 'time') {
                if (!(dealType && dealType.length === 2)) {
                    throw new Error('please enter property dataDeal');
                }
                //事件类型
                toList.push({
                    data1: formValidateObj[itemNo][0],
                    dataType,
                    dealType: dealType[0],
                    itemNo
                });
                toList.push({
                    data1: formValidateObj[itemNo][1],
                    dataType,
                    dealType: dealType[1],
                    itemNo
                });
            } else if (other.type === 'cascader') {
                const arr = formValidateObj[itemNo];
                const cArr = [];
                arr.forEach(o => {
                    o.forEach((res, eq) => {
                        cArr[eq] = cArr[eq] || [];
                        cArr[eq].push(res);
                    })
                });
                const uq = cArr.map(ca => {
                    return Array.from(new Set(ca));
                });
                (uq || []).forEach((citem, cindex) => {
                    toList.push({
                        data1: citem.join(','),
                        dataType,
                        dealType,
                        itemNo: other.key[cindex]
                    });
                });
            }
        }
    });
    return toList.filter(item => ![null, undefined, ''].includes(item.data1));
}

/*
* 功能：ES查询数据处理
* */
export function transToForm3(obj, formList) {
    const formValidateObj = deepCopy(obj);
    const toList = [];//转化后的数组
    formList.forEach(item => {
        if (!(item.dataDeal && item.dataDeal.length >= 2)) {
            throw new Error('please enter property dataDeal');
        }
        const { model: itemNo, dataDeal: [dealType, other] } = item;
        if (!other || typeOf(other) === 'string' && other === 'string') {
            //不存在,或者other为'string'
            toList.push({
                data1: formValidateObj[itemNo],
                dealType,
                itemNo
            });
        } else if (typeOf(other) === 'string' && other === 'array') {
            //存在,或者other为'array'
            toList.push({
                data1: formValidateObj[itemNo] ? formValidateObj[itemNo].join(',') : '',
                dealType,
                itemNo
            });
        } else if (typeOf(other) === 'object') {
            if (other.type === 'time') {
                if (!(dealType && dealType.length === 2)) {
                    throw new Error('please enter property dataDeal');
                }
                //事件类型
                toList.push({
                    data1: formValidateObj[itemNo][0],
                    dealType: dealType[0],
                    itemNo
                });
                toList.push({
                    data1: formValidateObj[itemNo][1],
                    dealType: dealType[1],
                    itemNo
                });
            } else if (other.type === 'cascader') {
                const arr = formValidateObj[itemNo];
                const cArr = [];
                arr.forEach(o => {
                    o.forEach((res, eq) => {
                        cArr[eq] = cArr[eq] || [];
                        cArr[eq].push(res);
                    })
                });
                const uq = cArr.map(ca => {
                    return Array.from(new Set(ca));
                });
                (uq || []).forEach((citem, cindex) => {
                    toList.push({
                        data1: citem.join(','),
                        dealType,
                        itemNo: other.key[cindex]
                    });
                });
            }
        }
    });
    return toList.filter(item => ![null, undefined, ''].includes(item.data1));
}


/**
 * 功能：根据指定属性对数组对象进行去重
 * @param {Array} data - 需要处理的数组对象 
 * @param {string} key - 用于去重的对象属性名
 * @returns {Array} 去重后的数组
 * @description 
 * 实现原理：
 * 1. 使用reduce方法遍历数组
 * 2. 利用临时对象记录已出现的属性值
 * 3. 当属性值未出现过时，将当前对象加入结果数组
 * 特点：
 * - 保留第一次出现的元素
 * - 原数组顺序不变
 */
export function filterReduce(data, key) {
    const obj = {};
    const list = data.reduce((item, next) => {
        obj[next[key]] ? '' : obj[next[key]] = true && item.push(next);
        return item;
    }, [])
    return list;
}


/**********************************************************
 * 功能：组件间事件派发器 (Vue 3 版本)
 * @param {string} componentName - 目标组件名称（需与组件定义的name匹配）
 * @param {string} eventName - 要触发的事件名称
 * @param {...any} params - 传递给事件的参数
 * @description
 * 实现原理：
 * 1. 向上查找指定名称的父组件
 * 2. 找到后通过emit触发事件
 * 典型使用场景：
 * - 跨层级组件通信
 * - 子组件触发父组件方法
 * 注意事项：
 * - 依赖组件选项中的name属性
 * - 需确保目标组件在父级链中存在
 */
export function dispatch(componentName, eventName, ...params) {
    // 在Vue3中，使用getCurrentInstance获取当前组件实例
    const instance = getCurrentInstance();
    let parent = instance?.parent || instance?.root;
    let name = parent?.type?.name;

    while (parent && (!name || name !== componentName)) {
        parent = parent.parent;
        if (parent) {
            name = parent.type.name;
        }
    }
    if (parent) {
        parent.emit(eventName, ...params);
    }
}


/***************************************************************************
 * 判断当前界面的表单是否被修改,
 * @param {object} editJSON 由修改的表单封装成的JSON对象
 * @param {object} originalJSON 原始数据封装成的JSON对象
 * @return {boolean} true：被修改，false：没有修改
 */
export function isModify(editJSON, originalJSON) {
    let isUpdated = false;
    if (!editJSON && !originalJSON) {
        return false;
    } else if (!editJSON && originalJSON || editJSON && !originalJSON) {
        return true;
    } else if (typeOf(editJSON) !== typeOf(originalJSON)) {
        return true;
    } else if (typeOf(editJSON) === 'array') {
        if (editJSON.length !== originalJSON.length) {
            return true;
        }
        for (let i = 0; i < editJSON.length; i++) {
            if (typeof editJSON[i] === 'object') {
                if (isModify(editJSON[i], originalJSON[i])) {
                    isUpdated = true;
                    break;
                }
            } else if (editJSON[i] !== originalJSON[i]) {
                isUpdated = true;
                break;
            }
        }
    } else if (typeOf(typeOf(editJSON) === 'object')) {
        for (const key in editJSON) {
            if (typeof editJSON[key] === 'object') {
                if (isModify(editJSON[key], originalJSON[key])) {
                    isUpdated = true;
                    break;
                }
            } else if (editJSON[key] !== originalJSON[key]) {
                isUpdated = true;
                break;
            }
        }
    }
    return isUpdated;
}


/***************************************************************************
 * 判断+0（0就是+0）和-0
 * @returns true,则为-0
 */
export function isNegativeZero(num) {
    return num === 0 && 1 / num < 0; //1与+0的商为Infinite; 1与-0的商为-Infinite
}


/**
 * 判断是否全为中文字符串
 * @param {*} str
 */
export function isChn(str) {
    const reg = /^[\u4E00-\u9FA5]+$/;
    return reg.test(str);
}

