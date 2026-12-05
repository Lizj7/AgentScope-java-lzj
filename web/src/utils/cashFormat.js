/***************************************************************************
 * 为金额移除,分割符
 * @param {String} 要转换的金额字符串
 * @return {String} 转换后的金额字符串
 */
function removeComma(cash) {
    return cash.replace(/\,/g, '');
}

/***************************************************************************
 * 判断是否为浮点数
 * @param {String} 要判断的的值
 */
function isFloat(val) {
    return val.indexOf('.') >= 0;
}

/***************************************************************************
 * 将小数点前的数字转换为中文货币表示
 * @param {String} 要转换的金额
 * @return {String} 转换后的金额
 */
function convertIntegerToChineseCash(cash) {
    if (cash === '0'){
        return '零元';
    }

    let S = ''; // 返回值
    let p = 0; // 字符位置指针
    const m = cash.length % 4; // 取模
    const Units = ['', '万', '亿', '万亿'];
    const Nums = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖'];
    const Digits = ['', '拾', '佰', '仟'];
    
    // 四位一组得到组数
    const k = m > 0 ? Math.floor(cash.length / 4) + 1 : Math.floor(cash.length / 4);
    let hasZero = false; // 标记前一位是否是零
    // 外层循环在所有组中循环
    // 从左到右 高位到低位 四位一组 逐组处理
    // 每组最后加上一个单位: '[万亿]','[亿]','[万]'
    for (let i = k; i > 0; i--) {
        let L = 4;
        if (i === k && m !== 0) {
            L = m;
        }
        // 得到一组四位数 最高位组有可能不足四位
        const s = cash.substring(p, p + L);
        const l = s.length;
        const groupValue = parseInt(s);
        let groupStr = '';

        // 内层循环在该组中的每一位数上循环 从左到右 高位到低位
        for (let j = 0; j < l; j++) {
            const n = parseInt(s.charAt(j));
            if (n === 0) {
                if (!hasZero && j < l - 1 && parseInt(s.charAt(j + 1)) > 0) {
                    groupStr += Nums[n];
                    hasZero = true;
                }
            } else {
                // 处理"壹拾"简化为"拾"的情况
                if (!(n === 1 && (j === l - 2) && (groupStr === '' || hasZero))) {
                    groupStr += Nums[n];
                }
                groupStr += Digits[l - j - 1];
                hasZero = false;
            }
        }
        
        // 添加组单位
        if (groupValue > 0 || i === 1) { // 只有当组不为0或是最后一组时才添加单位
            S += groupStr;
            // 添加万/亿单位，但需确保不是全零组
            if (i > 1 && groupValue > 0) {
                S += Units[i - 1];
            }
        }
        p += L;
        hasZero = false; // 重置零标记
    }

    // 特殊处理"壹拾..."开头的情况
    if (S.startsWith('壹拾')) {
        S = S.substring(1);
    }

    return S + '元';
}

/***************************************************************************
 * 将小数点后的数字转换为中文货币表示，只限2位
 * @param {String} 要转换的金额的小数部分
 * @return {String} 转换后的金额
 */
function convertDecimalToChineseCash(cash) {
    var returnCash = '';
    var Nums = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖'];
    if (cash === '0' || cash === '00') {
        returnCash = '整';
    } else {
        for (let i = 0; i < cash.length; i++) {
            if (i >= 2) {
                break;
            }
            const intValue = parseInt(cash.charAt(i));

            switch (i) {
            case 0:
                if (intValue !== 0) {
                    returnCash += Nums[intValue] + '角';
                } else {
                    returnCash += Nums[intValue]
                }

                break;
            case 1:
                if (intValue !== 0) {
                    returnCash += Nums[intValue] + '分';
                }
                break;
            default:
                break;
            }
        }
    }
    return returnCash;
}

/***************************************************************************
 * 为数字添加逗号分隔符
 * @param {String} 要添加逗号分隔符的值
 */
function addComma(str) {
    let hasMinus = false;
    let str1 = str;
    if (str.indexOf('-') !== -1) {
        str1 = str.replace(/[-]/g, '');
        hasMinus = true;
    }
    if (str1.length > 3) {
        const mod = str1.length % 3;
        let output = mod > 0 ? str1.substring(0, mod) : '';
        for (let i = 0; i < Math.floor(str1.length / 3); i++) {
            if (mod === 0 && i === 0) {
                output += str1.substring(mod + 3 * i, mod + 3 * i + 3);
            } else {
                output += ',' + str1.substring(mod + 3 * i, mod + 3 * i + 3);
            }
        }
        if (hasMinus === true) {
            return '-' + output;
        }
        return output;
    }
    if (hasMinus === true) {
        return '-' + str1;
    }
    return str1;
}

/***************************************************************************
 * 转换为中文金额表示
 * @param cash {String} 要转换的金额字符串
 * @return {String} 转换后的金额字符串
 */
function toChineseCash(cash) {
    const noCommaCash = removeComma(cash);
    if (!isFloat(noCommaCash)) {
        let myValCash = convertIntegerToChineseCash(noCommaCash) + '整';
        myValCash.substring(0, 1) === '拾' && (myValCash = '壹' + myValCash);
        return myValCash.replace(/零拾/g, '零壹拾');
    }
    const dotIndex = noCommaCash.indexOf('.');
    const integerCash = noCommaCash.substring(0, dotIndex);
    const decimalCash = noCommaCash.substring(dotIndex + 1);
    let myValCash = convertIntegerToChineseCash(integerCash) + convertDecimalToChineseCash(decimalCash);
    myValCash.substring(0, 1) === '拾' && (myValCash = '壹' + myValCash);
    return myValCash.replace(/零拾/g, '零壹拾');
}

/***************************************************************************
 * 为金额添加,分割符
 * @param {String} 要转换的金额字符串
 * @return {String} 转换后的金额字符串
 */
function toCashWithComma(cash) {
    if (!isFloat(cash)) {
        return addComma(cash);
    }
    const dotIndex = cash.indexOf('.');
    const integerCash = cash.substring(0, dotIndex);
    const decimalCash = cash.substring(dotIndex);

    return addComma(integerCash) + decimalCash;
}

/***************************************************************************
 * 为金额添加,分割符
 * @param {String}  要转换的金额字符串
 * @return {String} 转换后的金额字符串
 * @modify for toCashWithComma
 */
function toCashWithCommaForNew(cash) {
    let retvalue = '';
    let flag = '';
    let cash1 = cash;
    if (!isFloat(cash) && cash.length > 0) {
        cash1 = cash.substring(1, cash.length);
        flag = '-';
    }
    if (!isFloat(cash1)) {
        retvalue = addComma(cash1);
    }
    const dotIndex = cash1.indexOf('.');
    const integerCash = cash1.substring(0, dotIndex);
    const decimalCash = cash1.substring(dotIndex);

    retvalue = addComma(integerCash) + decimalCash;

    return flag + retvalue;
}

/***************************************************************************
 * 非浮点数转中文汉字
 * @param {String} 要转换的一般数字
 * @return {String} 返回的中文汉字
 */
function numToChineseNor(str) {
    const Nums = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖', '拾', '佰', '仟', '万', '亿', '万亿'];
    const NumC = ['零', '一', '二', '三', '四', '五', '六', '七', '八', '九', '十', '百', '千', '万', '亿', '万亿'];
    const norNumBig = convertIntegerToChineseCash(str);
    let newStr = '';
    for (let i = 0; i < norNumBig.length; i++) {
        const strObj = norNumBig.substring(i, i + 1);
        const strIndex = Nums.indexOf(strObj);
        if (strIndex === -1) {
            continue;
        }
        //strIndex == -1 && continue;
        newStr += NumC[strIndex];
    }
    return newStr;
}

/***************************************************************************
 * 小数点后面的转中文
 * @param {String} 要转换的一般数字
 * @return {String} 返回的中文汉字
 */
function numToChinesePoint(str) {
    const Nums = ['0', '1', '2', '3', '4', '5', '6', '7', '8', '9'];
    const NumC = ['零', '一', '二', '三', '四', '五', '六', '七', '八', '九'];
    const norNumBig = str;
    let newStr = '';
    for (let i = 0; i < norNumBig.length; i++) {
        const strObj = norNumBig.substring(i, i + 1);
        const strIndex = Nums.indexOf(strObj);
        if (strIndex === -1) {
            continue;
        }
        //strIndex == -1 && continue;
        newStr += NumC[strIndex];
    }
    return newStr;
}

/***************************************************************************
 * 浮点数转中文汉字
 * @param {String} 要转换的浮点数
 * @return {String} 返回的中文汉字
 */
function numToChineseFloat(str) {
    var numPointBefore = str.split('.')[0];
    var numPointAfter = str.split('.')[1];
    var newNumChange = numToChineseNor(numPointBefore) + '点' + numToChinesePoint(numPointAfter);
    return newNumChange;
}

/***************************************************************************
 * 阿拉伯数字转换为普通中文汉字形式
 * @param {String} 要转换的阿拉伯数字字符串
 * @return {String} 返回转换后的中文字符串
 */
function numToChinese(str) {
    let minusFlag = false;
    let str1 = str;
    let returnNum;
    //判断是否为负数
    if (str.indexOf('-') !== '-1') {
        str1 = str.replace(/[-]/g, '');
        minusFlag = true;
    }
    //判断是否为浮点数
    if (isFloat(str)) {
        //是浮点数执行
        returnNum = numToChineseFloat(str);
    } else {
        //非浮点数执行
        returnNum = numToChineseNor(str);
    }
    if (minusFlag) {
        return '负' + returnNum;
    }
    return returnNum;
}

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
    /** 阿拉伯数字转换为普通中文汉字形式 **/ //重点
    numToChinese,
    /** 浮点数转中文汉字 **/
    numToChineseFloat,
    /** 非浮点数转中文汉字 **/
    numToChineseNor,
    /** 小数点后面的转中文 **/
    numToChinesePoint
};
