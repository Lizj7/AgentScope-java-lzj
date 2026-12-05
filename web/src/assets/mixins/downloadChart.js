import html2canvas from "html2canvas";
export default {
  props: {},
  data() {
    return {};
  },
  methods: {
    //获取chart
    getHtml2Canvas(ele, title) {
      const { width, height } = getComputedStyle(ele);
      html2canvas(ele, {
        useCORS: true,
        width: parseFloat(width),
        height: parseFloat(height),
      }).then((canvas) => {
        const IMG = new Image();
        IMG.src = canvas.toDataURL("image/png");
        const link = document.createElement("a");
        link.href = IMG.src;
        link.download = title || new Date().getTime();
        const e = document.createEvent("MouseEvents");
        e.initEvent("click", false, false);
        link.dispatchEvent(e);
      });
    },
  },
};
