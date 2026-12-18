<template>
  <hz-dialog
    v-dialogDrag
    :visible="visible"
    title="下载参数配置"
    width="500px"
    @close="cancel"
  >
    <div class="f-plr8">
      <div>
        <hz-radio v-model="radio" label="1"> 全部数据 </hz-radio>
      </div>
      <div class="f-ptb8">
        <hz-radio v-model="radio" label="2">
          第
          <hz-select
            v-model="value"
            class="f-dpib"
            size="small"
            style="width: 100px"
            placeholder="请选择"
          >
            <hz-option
              v-for="item in options"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </hz-select>
          份数据
        </hz-radio>
      </div>
      <p>注: 当前每份下载文件的数据量为{{ pageSize }}条</p>
    </div>
    <template #footer>
      <div class="f-tar">
        <hz-button :loading="loading" type="primary" ghost @click="onOk">
          确 定
        </hz-button>
        <hz-button :disabled="loading" ghost @click="cancel"> 取 消 </hz-button>
      </div>
    </template>
  </hz-dialog>
</template>

<script setup>
import { computed, ref } from "vue";
defineOptions({
  name: "HwzDownloadOwn",
});
const props = defineProps({
  visible: {
    type: Boolean,
    default: false,
  },
  total: {
    type: Number,
    required: true,
    default: 0,
  },
  pageSize: {
    type: Number,
    default: 4000,
    validator(value) {
      return value > 0;
    },
  },
});

const loading = ref(false);
const radio = ref("1");
const value = ref(1);

const options = computed(() => {
  let num = Math.ceil(props.total / props.pageSize);
  let list = [],
    i = 1;
  while (i <= num) {
    list.push({
      value: i,
      label: i,
    });
    i++;
  }
  return list;
});

const emit = defineEmits([
  "update:visible",
  "on-cancel",
  "on-ok",
  "on-download",
]);

function cancel() {
  emit("update:visible", false);
  emit("on-cancel");
}

function ok() {
  emit("update:visible", false);
  emit("on-ok");
}

function onOk() {
  emit("on-download", {
    type: radio.value,
    title: radio.value === "1" ? "全部下载" : "分页下载",
    current: value.value,
    pageSize: props.pageSize,
    size: Math.ceil(props.total / props.pageSize),
  });
  ok();
}
</script>

<style scoped lang="scss"></style>
