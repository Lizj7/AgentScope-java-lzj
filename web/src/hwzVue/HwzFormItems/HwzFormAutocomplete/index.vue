<template>
  <hz-select
    v-model="visible"
    v-bind="transAttrs"
    :loading="asLoading"
    v-on="listeners"
  >
    <template v-if="urlType === 'prod'">
      <hz-option
        v-for="(k, i) in orderList"
        :key="i"
        :value="asOptions[k].productCustomerNo"
        :label="`${asOptions[k].productCustomerName}-${k}`"
      />
    </template>
    <template v-else-if="urlType === 'label'">
      <hz-option
        v-for="(k, i) in orderList"
        :key="i"
        :value="asOptions[k].sortNo"
        :label="asOptions[k].sortName"
      />
    </template>
    <template v-else>
      <hz-option
        v-for="(k, i) in orderList"
        :key="i"
        :value="isShowLabelValue ? `${asOptions[k][kn]}-${k}` : k"
        :label="onlyName ? `${asOptions[k][kn]}` : `${asOptions[k][kn]}-${k}`"
      />
    </template>
  </hz-select>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import HzFormMixins from "../HzFormMixins";
import { remoteMethodApi } from "@/apis/common";
defineOptions({
  name: "HwzFormAutocomplete",
});
// 1. 定义props和emit
const props = defineProps({
  remoteMethod: Function,
  urlType: String,
  keyWord: {
    type: String,
    default: "keyword",
  },
  placeholder: String,
  translation: Function,
  query: {
    type: Object,
    default: () => null,
  },
  sortName: {
    type: String,
    default: "sortName",
  },
  isShowLabelValue: {
    type: Boolean,
    default: false,
  },
  onlyName: {
    type: Boolean,
    default: false,
  },
  baseURL: String,
});
const emit = defineEmits(["change", "input"]);

// 2. 定义refs和常量
const visible = ref(undefined);
const asOptions = ref({});
const asLoading = ref(false);
const transList = ref([]);
const orderList = ref([]);

const typeKey = {
  node: "nodeName",
  oper: "operName",
  cust: "customerName",
  prod: "productCustomerName",
  post: "detailDesc",
  label: "labelName",
  indicator: "keyName",
};

// 4. 定义计算属性
const kn = computed(() =>
  props.urlType ? typeKey[props.urlType] : props.sortName,
);
// 3. 定义函数
const getName = (v) => {
  if (!v) {
    return null;
  }
  if (props.urlType === "prod") {
    const item = (Object.values(asOptions.value) || []).find(
      ({ productCustomerNo }) => productCustomerNo === v,
    );
    return item?.productCustomerName || null;
  }
  if (props.urlType === "label") {
    const item = (Object.values(asOptions.value) || []).find(
      ({ sortName }) => sortName === v,
    );
    return item?.sortName || null;
  }
  return asOptions.value[v]?.[kn.value];
};

const initValue = (v) => {
  visible.value = v || "";
  emit("input", visible.value);
};

const aliasRemoteMethod = async (qs) => {
  let queryString = (qs || "").trim();
  let onAuto;

  if (
    ["oper", "cust", "post", "node", "indicator", "prod"].includes(
      props.urlType,
    )
  ) {
    queryString = queryString.trim();
    onAuto = remoteMethodApi;
  } else {
    onAuto = props.remoteMethod;
  }

  if (queryString) {
    asLoading.value = true;
    const params =
      props.urlType === "label"
        ? {
            ...props.query,
            params: {
              ...props.query?.params,
              [props.keyWord]: queryString,
            },
          }
        : {
            [props.keyWord]: queryString,
            ...props.query,
          };

    try {
      const res = (await onAuto(params, props.urlType, props.baseURL)) || {};
      // 处理返回结果...
    } catch {
      orderList.value = [];
      asOptions.value = {};
    } finally {
      asLoading.value = false;
    }
  } else {
    orderList.value = [];
    asOptions.value = {};
    asLoading.value = false;
  }
};

const transAttrs = computed(() => ({
  disabled: Boolean(props.disabled),
  remote: true,
  clearable: true,
  filterable: true,
  placeholder: props.placeholder || "请输入选择",
  defaultFirstOption: false,
  remoteMethod: aliasRemoteMethod,
  ...props.attrs,
}));

const listeners = computed(() => ({
  change: (v) => {
    emit(
      "change",
      v,
      getName(v),
      typeof props.translation === "function"
        ? transList.value
        : asOptions.value,
    );
  },
  input: (v) => {
    emit(
      "input",
      v,
      getName(v),
      typeof props.translation === "function"
        ? transList.value
        : asOptions.value,
    );
  },
}));

// 5. 生命周期钩子
onMounted(() => {
  visible.value && aliasRemoteMethod(visible.value);
});
</script>

<style scoped></style>
