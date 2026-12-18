<template>
    <hz-cascader ref="cascader" v-model="visible" style="width: 100%"
        :popper-class="props.multiple ? 'hwz_cascader_multi' : ''" :options="
      props.lazy
        ? null
        : (mixinsProps.attrs || {}).options ||
          mixinsMethods.commonParams[props.selectKey]
    " v-bind="transAttrs" v-on="listeners" />
</template>

<script setup>
import { computed, ref } from "vue";
import comCascader from "@/assets/mixins/commonCascader";
import HzFormMixins from "../HzFormMixins";
defineOptions({
    name: "HwzFormCascader",
});
const emit = defineEmits(["change", "input"]);

// 合并mixins逻辑
const mixinsProps = HzFormMixins.props;
const mixinsMethods = {
    ...HzFormMixins.methods,
    ...comCascader.methods,
};

const props = defineProps({
    selectKey: {
        type: [Array, Object, String],
        required: true,
    },
    lazyLoad: Function,
    defaultProps: {
        default() {
            return {
                label: "sortName",
                value: "sortNo",
            };
        },
    },
    multiple: Boolean,
    checkStrictly: {
        type: Boolean,
        default: true,
    },
    //集成非懒加载级联  lazy=>false
    lazy: {
        type: Boolean,
        default: true,
    },
    //级联字典表形式  true-所有字典配置在同一个字典类别下，以父节点编码区分  false-根据层级分别配置不同的字典类别，以父节点编码做关联
    isSingleType: {
        type: Boolean,
        default: true,
    },
    baseURL: String,
});

const visible = ref([]);
const cascader = ref(null);

const transAttrs = computed(() => {
    return {
        // disabled: Boolean(mixinsProps.disabled),
        clearable: true,
        placeholder: "请选择",
        props: {
            lazy: Boolean(props.lazy),
            checkStrictly: Boolean(props.checkStrictly),
            multiple: props.multiple || false,
            expandTrigger: "hover",
            lazyLoad: (node, resolve) => {
                if (props.lazyLoad) {
                    return props.lazyLoad(
                        node,
                        resolve,
                        props.selectKey,
                        cascader.value
                    );
                }
                return mixinsMethods.getCascaderCommon(
                    node,
                    resolve,
                    props.selectKey,
                    cascader.value,
                    props.isSingleType,
                    props.baseURL
                );
            },
            ...props.defaultProps,
        },
        ...mixinsProps.attrs,
    };
});

const listeners = computed(() => {
    return Object.assign({}, mixinsProps.$listeners, {
        change: (v) => {
            let labels = cascader.value
                .getCheckedNodes()
                .map((item) =>
                    item.pathLabels.join(
                        (mixinsProps.attrs || {}).separator || "/"
                    )
                );
            labels = props.multiple ? labels : labels[0] || "";
            emit("change", v, labels);
        },
    });
});

const initValue = (v) => {
    visible.value = v || [];
    emit("input", visible.value);
};
</script>

<style lang="scss">
.hwz_cascader_multi {
    .el-checkbox {
        width: 100%;
        height: 100%;
        z-index: 10;
        position: absolute;
        top: 0;
        right: 0;
        .el-checkbox__input {
            margin-left: 5px;
        }
    }
    // .el-checkbox__input {
    //     /*visibility: hidden;*/
    // }
    .el-cascader-node__postfix {
        top: 10px;
    }
    .el-cascader-node__label {
        padding-left: 15px;
    }
    .el-scrollbar__wrap {
        overflow-x: hidden !important;
    }
    .el-cascader-menu {
        max-width: 330px;
    }
    .el-checkbox .el-checkbox__input.is-disabled .el-checkbox__inner {
        display: none;
    }
}
</style>
