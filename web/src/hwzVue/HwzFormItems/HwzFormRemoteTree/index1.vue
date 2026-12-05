<template>
    <div>
        <hz-select v-model="value1" :remote-method="filterMethod" :disabled="disabled" :loading="loading" remote
            :filterable="(props.filter || filterable) && props.filterAbsolute" clearable style="width: 100%;"
            @clear="clearTree" @change="onChange" @blur="onBlur" @visible-change="visibleChange" v-on="listeners">
            <template v-if="toggle">
                <hz-option v-for="(v, i) in asOptions" :key="i" :class="v.nodeName === value1 ? 'selected' : ''"
                    :value="v.nodeNo" :label="`${v.nodeName}-${v.nodeNo}`" :disabled="v.disabled" />
                <hz-option v-if="!asOptions.length" key="zh" class="remote-list-empty" label="未查询到数据"
                    :value="undefined" />
            </template>
            <hz-option v-show="!toggle" key="hwz" style="height: unset; padding: 0" :value="undefined">
                <hz-tree ref="tree" node-key="id" class="el-scrollbar__wrap" v-bind="defaultTreeProps"
                    :current-node-key="visible" highlight-current @node-click="handleNodeClick">
                    <template #default="{ node, data }">
                        <span class="custom-tree-node">
                            <span :class="{ 'node-disabled': data.disabled }">{{
                node.label
              }}</span>
                        </span>
                    </template>
                </hz-tree>
            </hz-option>
        </hz-select>
    </div>
</template>

<script setup>
import { ref, computed, watch } from "vue";
import HzFormMixins from "../HzFormMixins";
import { getNodeTree, searchOrg } from "@/apis/common";

defineOptions({
    name: "HwzFormRemoteTree",
});
const props = defineProps({
    //默认展示
    default: {
        //默认初始展示树还是列表
        type: String,
        validator(value) {
            //default 自定义传值,及中文
            return ["list", "tree", "default"].includes(value);
        },
    },
    //配合上面的 default: default使用
    defaultKeyValue: {
        type: Object,
        default: () => ({
            label: "",
            value: "",
        }),
    },
    getNodeUrl: Function,
    isLeaf: Function,
    filter: Boolean,
    filterAbsolute: {
        type: Boolean,
        default: true,
    },
    baseURL: String,
    disabledList: {
        type: Array,
        default: () => [],
    },
    commonParams: {
        type: Object,
        default: () => ({}),
    },
});

const emit = defineEmits(["input", "change", "fieldReset"]);

const treeRef = ref(null);
const value1 = ref("");
const dv = ref(""); //默认中文
const visible = ref();
const asOptions = ref([]);
const toggle = ref(false);
const asLoading = ref(true);
const loading = ref(false);
const filterable = ref(!props.$userInfo?.nodeSelect);

// 首先定义filterMethod
const filterMethod = async (v) => {
    toggle.value = true;
    loading.value = true;

    if (!v) {
        asOptions.value = [];
        loading.value = false;
        return asOptions.value;
    }

    try {
        const res = await searchOrg({ customerNameSearch: v }, props.baseURL);

        const filterRes = (val) => {
            let { keyNos, map } = val;
            return keyNos.map((item) => map[item]);
        };

        let options = filterRes(res);
        if (props.disabledList?.length > 0) {
            options.forEach((item) => {
                if (props.disabledList.includes(item.nodeNo)) {
                    item.disabled = true;
                }
            });
        }
        asOptions.value = options || [];
    } catch {
        asOptions.value = [];
    } finally {
        loading.value = false;
    }

    return asOptions.value;
};

// 所有其他函数定义
const init = (value, setDefault = true) => {
    const { value: val, label } = props.defaultKeyValue || {};

    if (props.default === "default" && val && val === value) {
        value1.value = label;
        dv.value = label;
    } else if (props.default && value) {
        filterMethod(label)
            .then(() => {
                toggle.value = props.default === "list";
                value1.value = label;
                if (setDefault) {
                    dv.value = label;
                }
            })
            .catch(() => {
                toggle.value = props.default === "list";
                value1.value = value;
                dv.value = value;
            });
    }
};

const onGetNode = async ({ data = {} }, resolve) => {
    const loader = props.getNodeUrl || getNodeTree;
    toggle.value = false;

    try {
        const res = await loader({
            id: data.id || "",
            isLimitAuth: true,
            baseURL: props.baseURL,
        });

        if (props.disabledList?.length > 0) {
            res.forEach((item) => {
                if (props.disabledList.includes(item.id)) {
                    item.disabled = true;
                }
            });
        }
        resolve(res || []);
    } catch {
        resolve([]);
    }
};

// 然后定义使用onGetNode的computed属性
const defaultTreeProps = computed(() => ({
    props: {
        label: "name",
        isLeaf: props.isLeaf || ((data) => !data.parent),
        disabled: (data) => data.disabled,
    },
    nodeKey: "id",
    lazy: true,
    load: onGetNode,
}));

const transAttrs = computed(() => ({
    remote: true,
    clearable: true,
    filterable: true,
    placeholder: "请输入选择",
    ...props.attrs,
}));

const listeners = computed(() => ({
    ...props.$listeners,
    change: (v) => emit("change", v),
}));

const visibleChange = (v) => {
    if (!v && !value1.value) {
        asOptions.value = [];
        toggle.value = false;
    }
};

const initValue = (v) => {
    visible.value = v;
    emit("input", visible.value || "");
};

const clearTree = () => {
    toggle.value = false;
    visible.value = "";
    treeRef.value?.setCurrentKey(null);
    treeRef.value?.setCheckedKeys([]);
    emit("input", "");
};

const handleNodeClick = (data) => {
    if (data.disabled) {
        return;
    }

    asOptions.value = [];
    toggle.value = false;
    value1.value = data.name;
    emit("input", data.id);
    treeRef.value?.setCurrentKey(data.id);
    visible.value !== data.id && emit("change", data.id);
};

const onChange = (v) => {
    if (v) {
        asOptions.value.forEach((item) => {
            if (item.nodeNo === v) {
                value1.value = item.nodeName;
            }
        });
    } else {
        value1.value = "";
    }
    emit("input", v);
};

function onBlur() {
    if (!asOptions.value.length) {
        toggle.value = false;
    }
}
</script>

<style scoped lang="scss">
@use "@/styles/base/variables" as vars;
.select-tree {
    max-height: 274px;
    overflow-y: auto;
}
::v-deep .el-checkbox .el-checkbox__input {
    .el-checkbox__inner {
        border-color: #cddbee;
    }

    &.is-indeterminate .el-checkbox__inner::before {
        top: 6px;
    }
}
.remote-list-empty {
    background: #ffffff !important;
    height: 41px !important;
    line-height: 41px !important;
}
::v-deep .el-tree {
    .el-tree-node.is-current > .el-tree-node__content > .el-tree-node__label {
        color: vars.$theme;
        font-weight: bold;
    }
    .node-disabled {
        cursor: not-allowed;
        color: #8695b0;
        opacity: 0.5;
    }
    /*.el-tree-node__content {
            &:hover {
                background: #DDEDFC;
            }

            .el-tree-node__expand-icon {
                padding: 0;
                font-size: 17px;
                @include color($font-theme-color, 'color');
                margin-right: 0.4rem;

                &.expanded {
                    transform: rotate(0deg);

                    &:before {
                        content: "\e7a2";
                    }
                }

                &.is-leaf {
                    color: transparent;
                    cursor: default;
                }
            }

            .el-checkbox {
                height: 1.6rem;

                .el-checkbox__input {
                    vertical-align: top;
                }
            }
        }*/
}
</style>
