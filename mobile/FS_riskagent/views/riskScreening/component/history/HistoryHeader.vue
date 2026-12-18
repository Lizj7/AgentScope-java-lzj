<template>
  <div class="card-title">
    <div class="card-title-top">
      <div class="text">
        <div class="title">对话历史</div>
      </div>
      <div class="avatar">
        <img src="../../../../assets/smart-child.svg" alt="avatar" />
      </div>
    </div>
    <van-search
      v-model="keyword"
      placeholder="搜索对话"
      @search="$emit('search')"
      @clear="$emit('search')"
    />
  </div>
</template>

<script setup>
const keyword = defineModel({ type: String, default: '' });

defineEmits(['search']);
</script>

<style scoped lang="scss">
.card-title {
  background: url(/assets/card_title.png) top center no-repeat;
  background-size: cover;
  height: auto;
  padding: 68px 30px 16px;
  flex-shrink: 0;

  .card-title-top {
    display: flex;
    justify-content: space-between;
    align-items: center;

    .title {
      font-size: 32px;
      color: #333333;
      font-weight: 700;
    }
  }

  .avatar {
    img {
      width: 98px;
      height: 98px;
      border: 1px solid rgba(255, 255, 255, 1);
      border-radius: 49px;
    }
  }

  .van-search {
    background: transparent;
    padding: 0;
  }
}
</style>
