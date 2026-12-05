<template>
    <div></div>
</template>
<script setup>
import { ElLoading, ElMessage } from "element-plus";
import useAppStore from "@/stores/base/app";
import { ref, computed, watch, nextTick, onBeforeUnmount } from "vue";
import { onBeforeRouteUpdate, useRoute } from "vue-router";

const route = useRoute();
const title = ref("");
const src = ref("");
const load = ref(null);
const id = ref("");
const iframes = ref({});
const appStore = useAppStore();
const vuexTabsList = computed(() => {
    return appStore.tagNavList;
});
const tabs = computed(() => {
    return vuexTabsList.value.filter((item) => item.name === "HwzIframePage");
});
const srcCompute = computed(() => {
    if (src.value.startsWith("http")) {
        return src.value;
    }
    return src.value;
});
const onDelItem = (list) => {
    const arr = list.map(
        (item) => `IframePage${item.params?.id || item.query?.id}`
    );
    for (const k in iframes.value) {
        if (!arr.includes(k)) {
            delete iframes.value[k];
            const element = document.getElementById(k);
            if (element) {
                document.querySelector(".router2")?.removeChild(element);
            }
        }
    }
};
const onVuex = (v1) => {
    onDelItem(v1);
};
watch(
    tabs,
    (newVal, oldVal) => {
        onVuex(newVal, oldVal);
    },
    { immediate: true }
);
const onload = () => {
    if (load.value) {
        load.value.close();
    }
};
const createIframe = (iframeId) => {
    const iframe = document.createElement("iframe");
    iframe.src = srcCompute.value;
    iframe.height = "100%";
    iframe.width = "100%";
    iframe.allowfullscreen = "allowfullscreen";
    iframe.style.display = "block";
    iframe.onload = onload;
    const his = document.getElementById(`IframePage${iframeId}`);
    if (his) {
        document.querySelector(".router2")?.removeChild(his);
        delete iframes.value[`IframePage${iframeId}`];
    }
    // 嵌套div中
    const iframesDiv = document.createElement("div");
    iframesDiv.id = "IframePage" + iframeId;
    iframesDiv.appendChild(iframe);
    document.querySelector(".router2")?.appendChild(iframesDiv);
    load.value = ElLoading.service({
        target: iframesDiv,
    });
    iframes.value[`IframePage${iframeId}`] = iframesDiv;
};
const onToggleIframe = (iframeId) => {
    for (const k in iframes.value) {
        iframes.value[k].style.display =
            `IframePage${iframeId}` === iframes.value[k].id ? "block" : "none";
    }
};
const onHiddenIframe = () => {
    for (const k in iframes.value) {
        iframes.value[k].style.display = "none";
    }
};
const onToggle = (iframeId) => {
    nextTick(() => {
        if (iframes.value[`IframePage${iframeId}`]) {
            onToggleIframe(iframeId);
        } else {
            onHiddenIframe();
            createIframe(iframeId);
        }
    });
};

function beforeRouteEnter(to, from) {
    const routeTitle = to.query.title;
    const routeSrc = to.query.src;
    const routeId = to.query.id;
    if (routeSrc) {
        src.value = routeSrc;
        id.value = routeId;
        title.value = routeTitle;
        onToggle(routeId);
    } else {
        ElMessage({
            type: "error",
            message: "参数不全，无法正常打开页面",
        });
    }
}

watch(
    () => route.path,
    (to, from) => {
        if (to === "/HwzIframePage") {
            beforeRouteEnter(route, from);
        }
    },
    { immediate: true }
);

onBeforeRouteUpdate((to, from) => {
    if (to.name === "HwzIframePage") {
        beforeRouteEnter(to, from);
    }
});
</script>

<style scoped lang="scss">
iframe {
    overflow: hidden;
    border: 0 none;
    position: absolute;
}
</style>
