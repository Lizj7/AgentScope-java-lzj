//
/***************************************************************************
 * 判断系统类型,
 * 如果是window系统，默认在html标签添加class sys-win
 * 如果是mac系统，默认在html标签添加class sys-mac
 * base.scss中 sys-win设置字体HanSansCN, Microsoft Yahei, Verdana, Arial, sans-serif； sys-mac设置字体Helvetica, PingFangSC-Regular, sans-serif
 */
function OSnow() {
  var agent = navigator.userAgent.toLowerCase();
  var isMac = /macintosh|mac os x/i.test(navigator.userAgent);
  var $system = "window";
  if (agent.indexOf("win32") >= 0 || agent.indexOf("wow32") >= 0) {
    // alert('这是windows32位系统');
    $system = "sys-win";
  }
  if (agent.indexOf("win64") >= 0 || agent.indexOf("wow64") >= 0) {
    // alert('这是windows64位系统');
    $system = "sys-win";
  }
  if (isMac) {
    // alert('这是mac系统');
    $system = "sys-mac";
  }
  if (document.readyState === "complete") {
    if (document.documentElement.className.length > 0) {
      document.documentElement.className += " " + $system;
    } else {
      document.documentElement.className = $system;
    }
  } else {
    document.addEventListener(
      "DOMContentLoaded",
      function (e) {
        if (document.documentElement.className.length > 0) {
          document.documentElement.className += " " + $system;
        } else {
          document.documentElement.className = $system;
        }
      },
      false,
    );
  }
}
OSnow();
