
// 去除金额格式中的逗号 示例：1,000,000.01 -> 1000000.01
export function isMoney(val) {
  return parseFloat(val.replace(/[^\d\.-]/g, ''));
};

// 利率格式化 示例：19.0101 -> 0.190101
export function isRate(val) {
  return parseFloat(val / 100).toFixed(6);
}