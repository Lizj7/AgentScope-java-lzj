<template>
    <div class="hz-container-box">
        <!-- 主体 -->
        <!-- <section>
            <div class="content-box">
                <div class="content-box-left-right">
                    <div class="content-box-right">
                        <messageNotice></messageNotice>
                    </div>
                </div>
            </div>

            <workFinishEchart></workFinishEchart>
        </section> -->
    </div>
</template>

<script setup>
import workFinishEchart from "./welcomeChildPage/workFinishEchart.vue";
import messageNotice from "./welcomeChildPage/messageNotice.vue";
</script>
<style lang="scss" scoped>
/* 主体部分 */
.content-box {
    padding-top: 1rem;
    // background: #f6f9fd;
    // box-shadow: 1rem 1rem 1rem #f6f9fd;
}
.content-box-left-right {
    display: flex;
    /* justify-content: space-between; */
}
.content-box-left {
    width: calc(50% - 0.5rem);
    display: flex;
    flex-direction: column;
    margin-right: 1rem;
}
.content-box-right {
    width: calc(50% - 0.5rem);
    display: flex;
    flex-direction: column;
}
.footer {
    position: fixed;
    bottom: 0;
    left: 5.6rem;
    text-align: center;
    width: 100%;
}
</style>
