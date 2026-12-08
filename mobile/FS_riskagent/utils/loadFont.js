const picturePath =
  "https://falcon-nb-publish.hzbank.com.cn:1444/publish/92130934_1/20240108/fallback/20240108/FS_assets/";
export default (fontFamily, format = "ttf", options = {}) => {
  const {
    weight = "normal",
    style = "normal",
    display = "swap",
    timeout = 6000 * 10, // 默认超时 6 秒
  } = options;
  const fontUrl = `${picturePath + fontFamily}.${format}`;
  const font = new FontFace(fontFamily, "url(" + fontUrl + ")", { weight, style, display });

  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      reject(new Error(`字体加载超时: ${fontFamily}`));
    }, timeout);
    font
      .load()
      .then(() => {
        resolve();
        document.fonts.add(font);
        document.body.classList.add("fonts-loaded");
      })
      .catch(reject)
      .finally(() => {
        clearTimeout(timer);
      });
  });
};
