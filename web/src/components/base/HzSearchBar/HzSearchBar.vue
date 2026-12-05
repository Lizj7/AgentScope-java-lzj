<template>
  <div class="hz-search-bar">
    <div class="hz-search-form" :class="formItemClass">
      <slot name="search-form" />
    </div>
    <div class="hz-search-btn">
      <div>
        <HzButton type="primary" @click="handleSubmit"> 查 询 </HzButton>
        <HzButton v-if="showReset" @click="handleReset"> 重 置 </HzButton>
        <div v-if="multi" class="hz-search-control-btn">
          <HzButton v-if="!toggle" type="primary" link @click="handleToggle">
            高级查询
            <hz-icon>
              <ArrowDown />
            </hz-icon>
          </HzButton>
          <HzButton v-else type="primary" link @click="handleToggle">
            收起
            <hz-icon>
              <ArrowUp />
            </hz-icon>
          </HzButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, getCurrentInstance, inject } from "vue";
defineOptions({
  name: "HzSearchBar",
});
const props = defineProps({
  multi: {
    //是否显示高级搜索
    type: Boolean,
    default: true,
  },
  showReset: {
    //是否显示重置按钮
    type: Boolean,
    default: true,
  },
  expand: {
    //初始化展开还是收起
    type: Boolean,
    default: false,
  },
  num: {
    type: Number,
    default: 5,
    validator(value) {
      return /^[0-9]+$/.test(value) && value < 23;
    },
  },
  span: Number,
  injectKey: {
    type: String,
    default: "searchFormRef",
  },
});
const formRef = inject(props.injectKey);

const toggle = ref(props.expand);

const formItemClass = computed(() => ({
  [`form-item-show${props.num + 2}`]: Boolean(props.multi) && !toggle.value,
}));

const emit = defineEmits(["on-query", "on-reset"]);

function handleSubmit() {
  emit("on-query");
}

function handleReset() {
  formRef.value?.resetFields?.();
  emit("on-reset");
}

/**
 * 高级搜索展开收起
 */
function handleToggle() {
  toggle.value = !toggle.value;
}
</script>

<style scoped lang="scss">
.hz-search-bar {
  display: flex;
  /*min-height:97px;*/
  .hz-search-form {
    flex: 1;
    display: flex;
    justify-content: center;
    align-items: center;
    ::v-deep .el-form {
      width: 100%;
      display: flex;
      flex-wrap: wrap;
    }

    ::v-deep .el-form-item {
      margin: 8px 0;

      .el-form-item__error {
        padding-top: 2px;
      }
    }
  }

  .hz-search-btn {
    display: flex;
    justify-content: center;
    align-items: center;
    margin-left: 14px;
    .hz-search-control-btn {
      margin-top: 8px;

      ::v-deep .el-button + .el-button {
        margin-left: 8px;
      }
      .el-icon {
        margin-left: 4px;
      }
    }
  }
}
</style>
<style lang="scss">
$i: 24;
@while $i > 0 {
  .form-item-show#{$i} {
    .el-form > div:nth-child(n + #{$i}) {
      display: none;
    }
  }
  $i: $i - 1;
}
</style>
