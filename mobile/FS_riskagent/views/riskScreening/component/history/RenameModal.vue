<template>
  <!-- 重命名弹层（使用已验证的 van-popup，不依赖 van-dialog） -->
  <van-popup
    v-model:show="visible"
    position="center"
    round
    teleport="body"
    :style="{ width: '82%' }"
  >
    <div class="rename-modal">
      <div class="rename-title">重命名对话</div>
      <input
        v-model="inputValue"
        class="rename-input"
        type="text"
        maxlength="120"
        placeholder="请输入新标题（最多 120 字）"
      />
      <div class="rename-actions">
        <button
          type="button"
          class="rename-btn"
          @click="visible = false"
        >
          取消
        </button>
        <button
          type="button"
          class="rename-btn is-primary"
          :disabled="!inputValue.trim()"
          @click="$emit('confirm')"
        >
          确定
        </button>
      </div>
    </div>
  </van-popup>
</template>

<script setup>
const visible = defineModel('show', { type: Boolean, default: false });
const inputValue = defineModel('inputValue', { type: String, default: '' });

defineEmits(['confirm']);
</script>

<style scoped lang="scss">
.rename-modal {
  padding: 28px;
  background: #ffffff;

  .rename-title {
    font-size: 30px;
    font-weight: 600;
    color: #1f2d3d;
    margin-bottom: 20px;
    text-align: center;
  }

  .rename-input {
    width: 100%;
    box-sizing: border-box;
    padding: 16px 18px;
    border-radius: 12px;
    border: 1px solid #d9e4f5;
    font-size: 26px;
    color: #1f2d3d;
    user-select: text !important;
    -webkit-user-select: text !important;
  }

  .rename-actions {
    margin-top: 24px;
    display: flex;
    gap: 16px;
  }

  .rename-btn {
    flex: 1;
    height: 74px;
    border-radius: 12px;
    border: 1px solid #dce5f2;
    background: #ffffff;
    color: #5b6d85;
    font-size: 26px;

    &.is-primary {
      border-color: #2a7aff;
      background: #2a7aff;
      color: #ffffff;
      font-weight: 600;
    }

    &:disabled {
      opacity: 0.55;
    }
  }
}
</style>
