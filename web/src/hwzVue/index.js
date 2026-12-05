import HwzButton from "./HwzButton/index.vue";
import HwzTablePage from "./HwzTablePage/index.vue";
import HwzFormItems from "./HwzFormItems/index.vue";
import HwzRenderSlot from "./HwzRenderSlot/index.js";
import HwzRenderDetails from "./HwzRenderDetails/index.js";
import HwzUpload from "./HwzUpload/index.vue";
import HwzSplit from "./HwzSplit/index.vue";
import HwzSimpleCharts from "./HwzSimpleCharts/index.vue";
import HwzChartsPart from "./HwzChartsPart/index.vue";
import EventConnect from "./EventConnect.vue";
import Socket from "./Socket.vue";
import HwzPageTip from "./HwzPageTip/index.vue";
import HwzCalendar from "./HwzCalendar/index.vue";
import HwzDownloadOwn from "./HwzDownloadOwn/index.vue";
import HwzSteps from "./HwzSteps/index.vue";
import HwzCheckbox from "./HwzCheckbox/index.vue";
import HwzInput from "./HwzInput/index.vue";
import HwzRadio from "./HwzRadio/index.vue";
import HwzSelect from "./HwzSelect/index.vue";
import HwzNumber from "./HwzNumber/index.vue";
import HwzDate from "./HwzDate/index.vue";
import HwzInputNumber from "./HwzInputNumber/index.vue";
import HwzSelectTree from "./HwzSelectTree/index.vue";
import HwzRemoteTree from "./HwzRemoteTree/index.vue";

const components = {
  HwzButton,
  HwzTablePage,
  HwzFormItems,
  HwzRenderSlot,
  HwzRenderDetails,
  HwzUpload,
  HwzSplit,
  HwzSimpleCharts,
  HwzChartsPart,
  EventConnect,
  Socket,
  HwzPageTip,
  HwzCalendar,
  HwzDownloadOwn,
  HwzSteps,
  HwzCheckbox,
  HwzInput,
  HwzRadio,
  HwzSelect,
  HwzNumber,
  HwzDate,
  HwzInputNumber,
  HwzSelectTree,
  HwzRemoteTree,
};

export default {
  install(app) {
    Object.keys(components).forEach((key) => {
      app.component(key, components[key]);
    });
  },
};
