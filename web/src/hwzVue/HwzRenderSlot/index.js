import { h, defineComponent } from "vue";

export default defineComponent({
  name: "HwzRenderSlot",
  props: {
    render: {
      type: Function,
      required: true,
    },
    row: {
      type: Object,
      default: () => ({}),
    },
  },
  setup(props) {
    return () => {
      const obj = {
        row: props.row.row,
        index: props.row.$index,
      };
      return props.render(h, obj);
    };
  },
});
