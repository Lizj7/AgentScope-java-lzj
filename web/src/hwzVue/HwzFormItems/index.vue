<template>
  <hz-form-item
    v-if="show"
    :label="label"
    :label-width="labelWidth"
    :prop="prop"
    :rules="rules"
    :class="itemClassesItem"
  >
    <template v-if="label" #label>
      <div class="hwz-form-label" :title="label">
        {{ label }}{{ details && itemDetails ? ":" : "" }}
      </div>
    </template>
    <component
      :is="coms[type]"
      v-model="visible"
      v-bind="$attrs"
      :attrs="attrsObj"
      :search="search"
      :select-key="selectKey"
      :type="type"
      :prop="prop"
      :details="details"
      :common-params="common"
      style="width: 100%"
      v-on="listeners"
    />
    <slot
      v-if="type === 'slot'"
      :name="prop"
      :form="elForm.model"
      :prop="prop"
    />
    <slot :form="elForm.model" :index="index" :prop="prop" />
  </hz-form-item>
</template>

<script setup>
import { computed, inject, ref, watch, shallowRef } from "vue";

import HwzFormInput from "./HwzFormInput/index.vue";
import HwzFormCheckbox from "./HwzFormCheckbox/index.vue";
import HwzFormRadio from "./HwzFormRadio/index.vue";
import HwzFormSelect from "./HwzFormSelect/index.vue";
import HwzFormDate from "./HwzFormDate/index.vue";
import HwzFormSpan from "./HwzFormSpan/index.vue";
import HwzFormCascader from "./HwzFormCascader/index.vue";
import HwzFormAutocomplete from "./HwzFormAutocomplete/index.vue";
import HwzFormRemoteTree from "./HwzFormRemoteTree/index.vue";
import HwzFormInputNumber from "./HwzFormInputNumber/index.vue";
import HwzFormNumber from "./HwzFormNumber/index.vue";
import HwzFormUpload from "./HwzFormUpload/index.vue";
import HwzFormButtonList from "./HwzFormButtonList/index.vue";
import HwzFormSelectTree from "./HwzFormSelectTree/index.vue";

const emit = defineEmits(["update:modelValue"]);
const prefixCls = "hwz-form-item";

// props定义
const props = defineProps({
  value: {},
  show: {
    type: Boolean,
    default: true,
  },
  showQuaIcon: {
    type: Boolean,
    default: false,
  },
  model: {
    type: String,
    required: true,
  },
  prop: {
    type: String,
    required: true,
  },
  selectKey: {
    type: String,
    required: false,
  },
  index: Number,
  span: Number,
  label: {
    type: String,
    required: true,
  },
  labelWidth: String,
  type: {
    type: String,
    required: true,
  },
  classes: {
    type: Array,
    default: () => [],
  },
  attrs: {
    type: Object,
    default: () => {},
  },
  events: {
    type: Object,
    default: () => {},
  },
  search: {
    type: Boolean,
    default: true,
  },
  //公共参数----字典值为数字,不得从0开始配置
  common: {
    type: Object,
    default: () => {},
  },
  //详情
  details: Boolean,
  itemDetails: {
    type: Boolean,
    default: true,
  },
  //必须配置details才生效
  justify: Boolean,
  //默认校验必输
  require: Boolean,
  //只提示非空
  defaultMessage: Boolean,
  //校验----只在required: true
  validate: {
    type: Object,
    default: () => {
      return {
        type: null,
        message: null,
        trigger: ["change"],
      };
    },
  },
  //隔断文字
  wordBreak: {
    type: Boolean,
    default: true,
  },
});

// inject
const elForm = inject("elForm", {
  model: {},
  rules: {},
});

// data
const visible = ref(null);

// methods
const initValue = (v) => {
  visible.value = v;
};
const coms = shallowRef({
  input: HwzFormInput,
  textarea: HwzFormInput,
  checkbox: HwzFormCheckbox,
  radio: HwzFormRadio,
  select: HwzFormSelect,
  date: HwzFormDate,
  datetime: HwzFormDate,
  month: HwzFormDate,
  year: HwzFormDate,
  daterange: HwzFormDate,
  datetimerange: HwzFormDate,
  monthrange: HwzFormDate,
  span: HwzFormSpan,
  cascader: HwzFormCascader,
  aliasAutocomplete: HwzFormAutocomplete,
  inputnumber: HwzFormInputNumber,
  number: HwzFormNumber,
  remoteTree: HwzFormRemoteTree,
  upload: HwzFormUpload,
  slot: null,
  button: HwzFormButtonList,
  selectTree: HwzFormSelectTree,
});

// computed
const attrsObj = computed(() => props.attrs || {});
const listeners = computed(() => ({
  "update:modelValue": (value) => {
    visible.value = value;
    emit("update:modelValue", value);
  },
  ...(props.events || {}),
}));

const itemClasses = computed(() => [
  `${prefixCls}`,
  `${props.details ? "hwz-form-label-span" : ""}`,
  `${props.justify ? "hwz-form-label-justify" : ""}`,
  `${props.wordBreak ? "" : "hwz-form-label-keep"}`,
  `${props.details && props.span !== 24 ? "hwz-form-label-span-ellipsis" : ""}`,
]);

const itemSpan = computed(() => [
  `hwz-col-${props.search ? props.span || 8 : props.span || 24}`,
]);

const itemClassesItem = computed(() => [
  ...itemClasses.value,
  ...itemSpan.value,
  ...props.classes,
  props.showQuaIcon ? "is-required" : "",
]);

const rules = computed(() => {
  if (props.require && elForm.rules) {
    let { type, message, trigger } = props.validate;
    props.defaultMessage && (message = "不能为空!");
    return [
      {
        ...(() => (type ? { type: type } : {}))(),
        required: true,
        message: message || `${props.label}不能为空!`,
        trigger: trigger || ["blur", "change"],
      },
      ...(elForm.rules[props.prop] || []),
    ];
  }
  return null;
});

// watch
watch(
  () => props.value,
  (v) => {
    visible.value = v;
  },
  { immediate: true },
);
</script>

<style scoped lang="scss">
$i: 24;
@while $i > 0 {
  .hwz-col-#{$i} {
    width: calc(100% * #{$i} / 24) !important;
  }
  $i: $i - 1;
}
.hz-search-form .hwz-form-item {
  :deep(.el-form-item__content) {
    padding-right: 10px;
  }
}
@mixin ele {
  overflow: hidden;
  word-wrap: normal;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.hwz-form-label- {
  &span {
    margin-bottom: 8px !important;
    ::v-deep.el-form-item__label {
      line-height: 20px;
      height: 20px;
    }
    ::v-deep.hwz-form-span-item {
      font-size: 13px;
      color: #445c86;
      word-break: break-all;
    }
  }
  &justify {
    ::v-deep.el-form-item__label {
      text-justify: distribute;
      text-align-last: justify;
    }
  }
  &keep {
    ::v-deep.el-form-item__label {
      width: unset !important;
    }
    ::v-deep.el-form-item__content {
      margin-left: unset !important;
    }
  }
  &span-ellipsis {
    ::v-deep.hwz-form-span-item {
      @include ele;
      & > div {
        @include ele;
      }
    }
  }
}
.hwz-form {
  &-label {
    flex: 1;
    overflow: hidden;
    max-height: 32px;
    //padding-right: 1px;
  }
}
</style>
