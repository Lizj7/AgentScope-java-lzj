export default {
  mounted(el, binding) {
    let startY = 0; // 记录触摸起始位置
    let startX = 0;
    el.addEventListener(
      "touchstart",
      (e) => {
        startY = e.touches[0].pageY; // 记录起始 Y 坐标
        startX = e.touches[0].pageX;
      },
      { passive: false }
    );
    // 判断是否是垂直滚动
    function isVerticalScroll(e) {
      const { touches } = e;
      if (touches && touches.length > 0) {
        const touch = touches[0];
        const x = touch.clientX;
        const y = touch.clientY;
        const dx = Math.abs(x - startX);
        const dy = Math.abs(y - startY);
        return dy > dx && dy > 5; // 垂直滚动距离 > 水平滚动距离
      }
      return false;
    }

    el.addEventListener(
      "touchmove",
      (e) => {
        // 禁止垂直滚动
        if (isVerticalScroll(e)) {
          e.preventDefault();
        }
      },
      { passive: false }
    );
  },
};
