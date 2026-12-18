const directiveList = {
  windowDrag: {
    mounted(el, binding) {
      const dialogHeaderEl = el.querySelector(".el-card__header");
      dialogHeaderEl.style.cursor = "move";
      const oDiv = el;
      // 确保元素有定位属性才能拖动
      if (getComputedStyle(oDiv).position === "static") {
        oDiv.style.position = "absolute";
      }

      oDiv.onmousedown = (e) => {
        const disX = e.clientX - oDiv.offsetLeft;
        const disY = e.clientY - oDiv.offsetTop;

        document.onmousemove = (e) => {
          const left = e.clientX - disX;
          const top = e.clientY - disY;
          oDiv.style.left = left + "px";
          oDiv.style.top = top + "px";
        };

        document.onmouseup = () => {
          document.onmousemove = null;
          document.onmouseup = null;
        };
      };
    },
  },
};

export default {
  install(app) {
    Object.keys(directiveList).forEach((key) => {
      app.directive(key, directiveList[key]);
    });
  },
};
