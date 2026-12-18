<template>
  <img src="~@/assets/images/base/docLink.svg" alt @click.stop="openDoc" />
</template>

<script setup>
const props = defineProps({
  linkParams: {
    type: Object,
  },
  // 要求父组件传入openWebOffice方法
  openWebOffice: {
    type: Function,
    required: true,
  },
});

const openDoc = () => {
  const { start, end, fileSerialNo, manualNo } = props.linkParams;
  props.openWebOffice({
    remark: 0,
    fileSerialNo,
    isSplit: true,
    splitType: "RANGE",
    ranges: [{ start, end }],
    onlineParams: {
      manualNo,
    },
  });
};
</script>

<style lang="scss" scoped></style>
