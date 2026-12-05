import { h, defineComponent } from "vue";

export default defineComponent({
  name: "HwzRenderDetails",
  props: {
    render: Function,
    keyName: {
      type: String,
    },
    obj: {
      type: Object,
      default: () => ({}),
    },
    className: [String, Function],
  },
  setup(props) {
    return () => {
      if (props.render) {
        return props.render(h, props.obj, props.className);
      }
      const v = props.obj[props.keyName];
      return h(
        "span",
        {
          title: v,
          class: props.className,
        },
        v,
      );
    };
  },
});
