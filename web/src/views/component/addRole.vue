<template>
    <div>
        <HzDialog
            v-model="addRoleVisibleModel"
            :close-on-click-modal="false"
            :modal="false"
            :before-close="cancel"
            :add-role-app-name-menu-no="addRoleAppNameMenuNo"
            :app-name="appName"
            width="800px"
            top="10px"
        >
            <HzSelect
                v-model="operName"
                style="width: 200px; margin-right: 10px"
                placeholder="请输入角色名称"
                remote
                filterable
                clearable
                :remote-method="remoteMethod"
            >
                <HzOption
                    v-for="v in searchOption"
                    :key="v.roleNo"
                    :label="v.roleName"
                    :value="v"
                ></HzOption>
            </HzSelect>
            <HzButton class="filter-item" type="primary" @click="search">
                搜索
            </HzButton>
            <HzButton type="default" @click="reset">重置</HzButton>
            <HzButton class="filter-item" type="primary" @click="cacheRoleList">
                绑定角色
            </HzButton>
            <div v-if="cacaheFlag">
                <h4 style="margin-top: 5px">已暂存角色</h4>
                <hwz-table-page
                    ref="hzTable"
                    :columns="columns"
                    :data="cacheTableData"
                    height="200"
                ></hwz-table-page>
                <HzButton
                    class="filter-item"
                    type="primary"
                    @click="confirmAdd"
                >
                    确认绑定
                </HzButton>
                <HzButton type="default" @click="cancelCache">取消</HzButton>
            </div>
            <hwz-table-page
                ref="hzTable1"
                show-pagination
                :columns="columns1"
                :data="tableData"
                :total="total"
                :current="current"
                @on-page="changeCurrent"
            ></hwz-table-page>
        </HzDialog>
    </div>
</template>

<script setup>
import { ref, onMounted, watch, computed } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import {
    getRolesList,
    findRoleByMenuNo,
    cryptoAddRoleByMenuNo,
    cryptoupdateRolesMenuOne,
} from "@/apis/system/role";

// 定义组件名称
defineOptions({
    name: "Job21211",
});

// 定义props
const props = defineProps({
    addRoleVisible: Boolean,
    appName: null,
    addRoleAppNameMenuNo: null,
    addMenuName: null,
});

// 定义emits
const emit = defineEmits(["input"]);

// 响应式数据
const current = ref(1);
const pageSize = ref(10);
const total = ref(0);
const operName = ref("");
const tableData = ref([]);
const cacheTableData = ref([]);
const searchOption = ref({});
const cacaheFlag = ref(false);
const tableRef = ref(null);
const addRoleVisibleModel = ref(props.addRoleVisible);

// 表单数据
const form = ref({
    roleNo: "",
});

const roleNo = ref(null);

const sysMenuFindRoleByMenuNo = (menuNo, roleNo, roleNoCrypto) => {
    let data = {};
    data.menuNo = menuNo;
    data.current = current.value;
    data.size = pageSize.value;
    data.roleNo = roleNo;
    data.roleNoCrypto = roleNoCrypto;
    findRoleByMenuNo(data).then((res) => {
        if (res.result && res.result.list) {
            for (let i = 0, len = res.result.list.length; i < len; i++) {
                res.result.list[i].name = props.addMenuName;
            }
        }
        tableData.value = res.result.list || [];
        total.value = res.result.total;
    });
};

const getOperByQuery = (keyword, appName) => {
    let data = {};
    data.current = 1;
    data.size = 1000;
    data.appName = appName;
    data.roleName = keyword;
    getRolesList(data).then((res) => {
        if (res.success) {
            searchOption.value = res.result.list;
        } else {
            searchOption.value = [];
        }
    });
};

// 方法定义
const cacheRoleList = () => {
    if (!operName.value) {
        return;
    }
    cacaheFlag.value = true;
    if (cacheTableData.value.length == 0) {
        cacheTableData.value.push({
            name: props.addMenuName,
            roleName: operName.value.roleName,
            menuNo: props.addRoleAppNameMenuNo,
            roleNoCrypto: operName.value.roleNoCrypto,
            validFlag: 0,
        });
    } else {
        let roleNames = cacheTableData.value.map((item) => {
            return item.roleName;
        });
        if (roleNames.includes(operName.value.roleName)) {
            ElMessage.error("该角色已存在!");
        } else {
            cacheTableData.value.push({
                roleName: operName.value.roleName,
                menuNo: props.addRoleAppNameMenuNo,
                roleNoCrypto: operName.value.roleNoCrypto,
                validFlag: 0,
            });
        }
    }
};

const cancelCache = () => {
    cacheTableData.value = [];
    cacaheFlag.value = false;
};

const cancel$index = (row) => {
    cacheTableData.value.splice(row.$index, 1);
};

const confirmDel = (roleNoCrypto) => {
    ElMessageBox.confirm(
        '<span style="color:red">此操作将解除关系, 是否继续?</span>',
        "解除提示",
        {
            confirmButtonText: "确定",
            cancelButtonText: "取消",
            dangerouslyUseHTMLString: true,
            type: "error",
        }
    )
        .then(() => {
            cryptoupdateRolesMenuOne({
                id: props.addRoleAppNameMenuNo,
                roleNoCrypto,
            }).then((res) => {
                if (res.success) {
                    sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
                    ElMessage.success("解除成功");
                } else {
                    ElMessage.error(res.message);
                }
            });
        })
        .catch(() => {});
};

const remoteMethod = (query) => {
    if (query !== "" && props.appName) {
        getOperByQuery(query, props.appName);
    } else {
        searchOption.value = {};
    }
};

const confirmAdd = () => {
    if (!cacheTableData.value.length) {
        ElMessage.error("请输入选择角色");
        return;
    }
    let rolesList = cacheTableData.value;
    cryptoAddRoleByMenuNo(rolesList).then((res) => {
        if (res.success) {
            ElMessage.success("绑定成功");
            searchOption.value = [];
            operName.value = "";
            sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
            cancelCache();
        } else {
            ElMessage.error(res.message);
        }
    });
};

const search = () => {
    current.value = 1;
    pageSize.value = 10;
    if (operName.value) {
        sysMenuFindRoleByMenuNo(
            props.addRoleAppNameMenuNo,
            operName.value.roleNo,
            operName.value.roleNoCrypto
        );
    } else {
        sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
    }
};

const cancel = () => {
    emit("input");
    addRoleVisibleModel.value = false;
    current.value = 1;
    pageSize.value = 10;
};

// 监听页数变化
const changeCurrent = (currentVal) => {
    current.value = currentVal;
    sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
};

// 监听条数变化
const changeSize = (pageSizeVal) => {
    pageSize.value = pageSizeVal;
    sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
};

// 重置
const reset = () => {
    current.value = 1;
    pageSize.value = 10;
    operName.value = "";
    sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
};

const columns1 = computed(() => [
    {
        title: "序号",
        type: "index",
        minWidth: 80,
    },
    {
        title: "菜单名称",
        key: "name",
        minWidth: 120,
    },
    {
        title: "绑定角色",
        key: "roleName",
        minWidth: 120,
    },
    {
        title: "操作",
        align: "center",
        minWidth: 120,
        render: (h, params) => {
            let del = h(
                "span",
                {
                    class: ["red"],
                    onClick: () => {
                        confirmDel(params.row.roleNoCrypto);
                    },
                },
                "解除"
            );
            let btns = [del];
            return h(
                "div",
                {
                    class: ["blue", "f-cp"],
                },
                Array.from(new Set(btns))
            );
        },
    },
]);

const columns = computed(() => [
    {
        title: "序号",
        type: "index",
        minWidth: 80,
    },
    {
        title: "菜单名称",
        key: "name",
        minWidth: 120,
    },
    {
        title: "暂存角色",
        key: "roleName",
        minWidth: 120,
    },
    {
        title: "操作",
        align: "center",
        minWidth: 120,
        render: (h, params) => {
            let del = h(
                "span",
                {
                    class: ["red"],
                    onClick: () => {
                        cancel$index(params.row);
                    },
                },
                "删除"
            );
            let btns = [del];
            return h(
                "div",
                {
                    class: ["blue", "f-cp"],
                },
                Array.from(new Set(btns))
            );
        },
    },
]);

// 生命周期
onMounted(() => {
    sysMenuFindRoleByMenuNo(props.addRoleAppNameMenuNo);
});
</script>

<style>
.margin-right-left20 {
    margin-top: 20px;
    margin-right: 20px;
}
.margin-width200-right {
    width: 200px;
    margin-right: 20px;
}
.input240 {
    width: 240px !important;
    margin-left: 10px !important;
}
.head-container > span {
    font-size: 14px;
}
.el-message-box__wrapper {
    z-index: 10000000 !important;
}
</style>
