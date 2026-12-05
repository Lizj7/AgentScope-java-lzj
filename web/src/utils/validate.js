

/**
 * 校验是否为ip地址的格式
 * @param ip {String} 需要校验的地址
 * @return {Boolean} 校验之后的结果
 */
export function validateIp(ip) {
    if (ip.indexOf('.') > 0) {
        const pattern = /^(([0-9]|[1-9][0-9]|1[0-9]{2}|2[0-4][0-9]|25[0-5])\.){3}([0-9]|[1-9][0-9]|1[0-9]{2}|2[0-4][0-9]|25[0-5])$/;
        if (pattern.test(ip)) {
            return true;
        }
        return false;
    } else if (ip.indexOf(':') > 0) {
        const pattern = /^\s*((([0-9A-Fa-f]{1,4}:){7}([0-9A-Fa-f]{1,4}|:))|(([0-9A-Fa-f]{1,4}:){6}(:[0-9A-Fa-f]{1,4}|((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3})|:))|(([0-9A-Fa-f]{1,4}:){5}(((:[0-9A-Fa-f]{1,4}){1,2})|:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3})|:))|(([0-9A-Fa-f]{1,4}:){4}(((:[0-9A-Fa-f]{1,4}){1,3})|((:[0-9A-Fa-f]{1,4})?:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}))|:))|(([0-9A-Fa-f]{1,4}:){3}(((:[0-9A-Fa-f]{1,4}){1,4})|((:[0-9A-Fa-f]{1,4}){0,2}:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}))|:))|(([0-9A-Fa-f]{1,4}:){2}(((:[0-9A-Fa-f]{1,4}){1,5})|((:[0-9A-Fa-f]{1,4}){0,3}:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}))|:))|(([0-9A-Fa-f]{1,4}:){1}(((:[0-9A-Fa-f]{1,4}){1,6})|((:[0-9A-Fa-f]{1,4}){0,4}:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}))|:))|(:(((:[0-9A-Fa-f]{1,4}){1,7})|((:[0-9A-Fa-f]{1,4}){0,5}:((25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(\.(25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)){3}))|:)))(%.+)?\s*$/;
        if (pattern.test(ip)) {
            return true;
        }
        return false;
    }
    return false;
}

/**
 * 校验是否为组织机构代码
 * @param code {String} 需要校验的代码
 * @return {Boolean} 校验之后的结果
 */
export function validateOrgCode(code) {
    let code1 = String(code);
    if (/^[0-9A-Z]{2}[0-9]{6}-[0-9A-Z]$/.test(code1) && code1.length === 10) {
        code1 = code1.substring(0, 16);
        let wv = 0;
        wv += code1.charCodeAt(0) + (/[A-Z]/.test(code1[0]) ? -55 : -48);
        wv += code1.charCodeAt(1) + (/[A-Z]/.test(code1[1]) ? -55 : -48);
        for (let i = 2; i < 8; i++) {
            wv += code1.charCodeAt(i) - 48;
        }
        wv = 11 - wv % 11;
        return 10 === wv && 'X' === code1[9] || 11 === wv && '0' === code1[9] || code1.charCodeAt(9) - 48 === wv;
    }
    return false;
}

/**
 * 校验是否为贷款证编号
 * @param card {String} 需要校验的编号
 * @return {Boolean} 校验之后的结果
 */
export function validateLoanCard(card) {
    const WEIGHT = [1, 3, 5, 7, 11, 2, 13, 1, 1, 17, 19, 97, 23, 29];
    let card1 = String(card);
    if (/^[0-9A-Z]*$/.test(card) && card1.length >= 16) {
        card1 = card1.substring(0, 16);
        let wv = 0;
        for (let i = 0; i < 14; i++) {
            wv += (card1.charCodeAt(i) - (/[A-Z]/.test(card1[i]) ? 55 : 48)) * WEIGHT[i];
        }
        return wv % 97 + 1 === (card1.charCodeAt(14) - 48) * 10 + (card1.charCodeAt(15) - 48);
    }
    return false;
}

/**
 * 校验是否为身份证
 * @param id {String} 需要校验的编号
 * @return {Boolean} 校验之后的结果
 */
export function validateID(id) {
    return /^\d{15}|(\d{17})(\d|X|x)$/.test(id);
}

/**
 * 校验是否为邮编格式
 * @param pc {String} 需要校验的编号
 * @return {Boolean} 校验之后的结果
 */
export function validatePostCode(pc) {
    return /^[1-9][0-9]{5}$/.test(pc);
}

/**
 * 判断字符串是否为日期
 * @param ds {String} 需要校验的日期
 * @return {Boolean} 校验之后的结果
 * */
export function isDate(ds) {
    //不考虑年
    return isNaN(ds) && !isNaN(Date.parse(ds));
}

/**
 * 判断字符串是否为有效日期
 * @param date {String} 需要校验的日期
 * @return {Boolean} 校验之后的结果
 * */
export function isTimeDate(date) {
    if (date === null || date === undefined) {
        return false;
    }
    if (isNaN(new Date(date).getTime())) {
        return false;
    }
    if (Array.isArray(date)) {
        return false; // deal with `new Date([ new Date() ]) -> new Date()`
    }
    return true;
}

/**
 * 校验是否为数字
 * @param value {String} 需要校验的数字
 * @return {Boolean} 校验之后的结果
 * */
export function onlyNumber(value) {
    if (!Number.isInteger(Number(value))) {
        return false;
    }
    return true;
}

/**
 * 用于判断数据是否修改
 * @param newData {Object} 需要校验的新对象数据
 * @param oldData {Object} 需要比对的原对象数据
 * @return isUpdated {Boolean} 校验之后的结果
 * */
export function isModify(newData, oldData) {
    // 两者都不存在
    if (!newData && !oldData) {
        return false;
    }
    // 只有一方存在
    if (!newData || !oldData) {
        return true;
    }
    // 类型不同
    if (typeof newData !== typeof oldData) {
        return true;
    }
    // 数组比较
    if (Array.isArray(newData)) {
        if (newData.length !== oldData.length) {
            return true;
        }
        return newData.some((item, i) => isModify(item, oldData[i]));
    }
    // 对象比较
    if (typeof newData === 'object') {
        const keys = Object.keys(newData);
        if (keys.length !== Object.keys(oldData).length) {
            return true;
        }
        return keys.some(key => isModify(newData[key], oldData[key]));
    }
    // 基本类型比较
    return newData !== oldData;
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

/**
 * 功能：判断值是否存在
 * @param v 需要判断的值
 * @return {boolean} 存在返回true 不存在返回false
 * */
export function isExistValue(v) {
    return ![undefined, null, ''].includes(v);
}
