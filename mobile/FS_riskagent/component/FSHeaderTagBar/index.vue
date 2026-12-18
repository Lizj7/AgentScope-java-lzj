<script setup>
import { ref, onMounted, watch } from "vue"
import { useRouter } from "vue-router"
import { mobiletype } from "@/common/utils/toolJS/mobileidentify"
import { tt_common_api } from "@/common/utils/toolJS/JS_SDK_API"

const router = useRouter()
let marginTop = ref(0)
let popIcon = ref(
  "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAACgAAAAoCAYAAACM/rhtAAAAAXNSR0IArs4c6QAAAERlWElmTU0AKgAAAAgAAYdpAAQAAAABAAAAGgAAAAAAA6ABAAMAAAABAAEAAKACAAQAAAABAAAAKKADAAQAAAABAAAAKAAAAAB65masAAABcElEQVRYCe3YzUrDQBAH8Ca9tFAMOXnJ1wsIHnroQU8ivoEPY+/2SfoKLYgP4NGjl0KSkyBIIniRQPxPaSG0RbObmbXgLoTsprO7v0whk7bXs81mwGbg7zOQJMlAV+HqTmw7LwzDy7quV0BO2s5pxjnNAXefcK7rLrDuCMeH4zg3aZo+qewjlsEdHJlOkMlrFRzFimTwAI72us+ybEodlcYO5MTRjbACuXGsQAkcG1AKxwKUxHUGSuM6AU3gtIGmcFpAkzhlYBRFF6inS0yk2rpuKF+zPM/vtmPus1ItBu4TgK8dhI8x6wO/uX6/OfitX5blq+/7D4i7xTGkeKDHnued4jN6a2FvSkDavSgKo0hloGmkFtAkUhtoCtkJaALZGSiNZAFKItmAUkhWoASSHfgTElVogAf9I8W0bUq1uO2iFIcf6M8og1fovm/mvVVVNd/0j+eEvzzO4zh+CYLg7HhU+xKxb2p/K3vFZuCfZeAbl4W7Gd1vMREAAAAASUVORK5CYII="
)

const props = defineProps({
  titleText: {
    // 文本内容
    type: String,
    default: ""
  },
  leftIcon: {
    type: Boolean,
    default: true
  },
  rightIcon: {
    type: String,
    default: ""
  },
  iconWidth: {
    type: Number,
    default: 0
  },
  iconHeight: {
    type: Number,
    default: 0
  },
  rightText: {
    type: String,
    default: ""
  },
  textColor: {
    type: String,
    default: "#333"
  },
  leftBackCallBack: {
    type: Boolean,
    default: false
  },
  // 标题对齐方式：center（默认居中）| left（靠左，适配长标题或右侧宽状态区）
  titleAlign: {
    type: String,
    default: "center"
  },
  // 右侧宽度是否自适应内容（避免「进入工作台」「分析中/已用时 mm:ss」被 158px 裁切）
  flexibleRight: {
    type: Boolean,
    default: false
  }
})
const emit = defineEmits(["clickEvent", "leftIconCallBack"])

onMounted(() => {
  if (mobiletype() === 1 || mobiletype() === 3) {
    marginTop.value = 0
  } else if (mobiletype() === 2) {
    marginTop.value = 90
  } else if (mobiletype() === 4) {
    marginTop.value = 60
  }
})

const goBack = () => {
  if (window.history.state.back == null) {
    if (navigator.userAgent.indexOf("Feishu") > -1) {
      tt.closeWindow({
        fail: () => {}
      })
    } else {
      tt_common_api("closePage", {
        closeType: 3
      })
    }
  } else {
    router.back()
  }
}

const goHome = () => {
  if (props.leftBackCallBack) {
    emit("leftIconCallBack", "")
  } else {
    if (navigator.userAgent.indexOf("Feishu") > -1) {
      tt.closeWindow({
        fail: () => {}
      })
    } else {
      tt_common_api("closePage", {
        closeType: 3
      })
    }
  }
}

const handleLeftClick = () => {
  if (props.leftBackCallBack) {
    emit("leftIconCallBack", "")
    return
  }
  if (props.leftIcon) {
    goBack()
  } else {
    goHome()
  }
}

const pxToVw = px => {
  return px / 7.5 + "vw"
}

const toClick = () => {
  emit("clickEvent", "")
}
</script>

<template>
  <div>
    <div
      class="header"
      :class="{
        'is-flexible': flexibleRight,
        'is-align-left': titleAlign === 'left',
      }"
      :style="{ paddingTop: pxToVw(marginTop) }"
    >
      <div class="header-left" @click="handleLeftClick">
        <img :src="popIcon" />
      </div>
      <div class="header-center">
        <span>{{ titleText }}</span>
      </div>
      <div
        class="header-right"
        v-if="$slots.right || !!rightIcon || !!rightText"
        @click="toClick"
      >
        <slot name="right">
          <img
            :src="rightIcon"
            v-show="!!rightIcon"
            :style="{ width: pxToVw(iconWidth), height: pxToVw(iconHeight) }"
          />
          <span v-show="!!rightText" :style="{ color: textColor }">{{ rightText }}</span>
        </slot>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.header {
  display: flex;
  flex-direction: row;
  justify-content: flex-start;
  align-items: center;
  width: 750px;
  box-sizing: border-box;
  border-bottom: none;
  background: transparent;

  &-right,
  &-left {
    width: 158px;
    height: 88px;
    display: flex;
    flex-direction: row;
    box-sizing: border-box;
  }

  &-left {
    padding-left: 32px;
    justify-content: flex-start;
    align-items: center;
    flex-shrink: 0;

    img {
      width: 40px;
      height: 40px;
    }
  }

  &-right {
    justify-content: flex-end;
    align-items: center;
    padding-right: 32px;
    flex-shrink: 0;

    span {
      font-family: PingFangSC-Regular;
      font-size: 28px;
      color: #1f1f1f;
      text-align: left;
      font-weight: 400;
      margin-left: 8px;
      white-space: nowrap;
    }
  }

  &-center {
    width: 434px;
    height: 88px;
    display: flex;
    flex-direction: row;
    justify-content: center;
    align-items: center;
    min-width: 0;

    span {
      font-family: PingFangSC-Medium;
      font-size: 34px;
      color: #1f1f1f;
      text-align: center;
      font-weight: 500;
      // 文字超出区域时省略号处理
      max-width: 100%;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  /* 自适应布局：左侧返回图标紧凑，中间标题自适应省略，右侧放宽承接文本/状态栏 */
  &.is-flexible {
    .header-left {
      width: auto;
      padding-left: 24px;
      padding-right: 12px;
    }

    .header-center {
      width: auto;
      flex: 1;
      min-width: 0;
      padding-right: 16px;
    }

    .header-right {
      width: auto;
      padding-right: 28px;
      padding-left: 8px;
    }
  }

  &.is-align-left {
    .header-center {
      justify-content: flex-start;

      span {
        text-align: left;
      }
    }
  }
}
</style>
