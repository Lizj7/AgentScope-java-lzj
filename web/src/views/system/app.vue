<template>
  <div class="hz-list">
    <hz-card shadow="never" class="my-hz-card">
      <template #header>
        <div class="clearfix">
          <span class="f-16 f-wb">
            <HzDocLink>服务管理</HzDocLink>
          </span>
        </div>
      </template>
      <div class="hz-list-filter">
        <HzSearchBar
          ref="searchBar"
          show-reset
          :multi="false"
          @on-reset="handleReset"
          @on-query="handleSubmit"
        >
          <template #search-form>
            <HzForm
              ref="formValidate"
              :model="formValidateObj"
              :rules="ruleValidate"
              label-width="70px"
            >
              <hwz-form-items
                v-for="(v, i) in formItemList"
                v-bind="v"
                :key="v.model"
                v-model="formValidateObj[v.model]"
                :common="commonParams"
                :index="i"
                :search="true"
                :prop="v.model"
                :span="v.span || 6"
              >
                <template #appName>
                  <HzSelect
                    v-model="formValidateObj.appName"
                    placeholder="请输入服务"
                    remote
                    filterable
                    clearable
                    :remote-method="getRemote"
                  >
                    <HzOption
                      v-for="v in searchOptionList"
                      :key="v.roleNo"
                      :label="v.appCName + '+' + v.appName"
                      :value="v.appName"
                    ></HzOption>
                  </HzSelect>
                </template>
              </hwz-form-items>
            </HzForm>
          </template>
        </HzSearchBar>
      </div>
    </hz-card>
    <div class="hz-list-content">
      <div class="f-btn-group">
        <hwz-button
          icon="Plus"
          value="新增"
          type="primary"
          msg="新增"
          icon-class="el-icon-info"
          @click="onAdd"
        ></hwz-button>
      </div>
      <hwz-table-page
        ref="hzTable"
        show-pagination
        :columns="columns"
        :data="data"
        :total="total"
        :loading="loading"
        :current="page"
        @on-page="handleOnPage"
      ></hwz-table-page>
    </div>

    <HzDialog
      v-model="showVisible"
      :close-on-click-modal="false"
      :before-close="cancel"
      :title="title"
      width="730px"
    >
      <HzForm
        ref="formValidate1"
        :model="form"
        style="margin-top: 20px"
        :rules="rules"
        label-position="left"
        label-width="20px"
      >
        <HzFormItem label="服务名称" prop="appName" label-width="150px">
          <HzInput
            v-model="form.appName"
            placeholder="服务名称"
            class="input240"
          ></HzInput>
        </HzFormItem>
        <HzFormItem label="服务中文名称" prop="appCName" label-width="150px">
          <HzInput
            v-model="form.appCName"
            placeholder="服务中文名称"
            class="input240"
          ></HzInput>
        </HzFormItem>
        <HzFormItem
          label="业务管理员ID操作员号"
          prop="businessNo"
          label-width="150px"
        >
          <HzSelect
            v-model="form.businessNo"
            class="input240"
            placeholder="业务管理员ID操作员号"
            remote
            filterable
            clearable
            :remote-method="remoteMethod"
          >
            <HzOption
              v-for="v in searchOption"
              :key="v.operNo"
              :label="v.operName + '-' + v.operNo"
              :value="v.operName + '-' + v.operNo"
            ></HzOption>
          </HzSelect>
        </HzFormItem>
        <HzFormItem
          v-if="title == '编辑服务'"
          label="业务管理员名称"
          prop="businessNo"
          label-width="150px"
        >
          <HzInput
            v-model="form.businessNoName"
            placeholder="业务管理员名称"
            class="input240"
            disabled
          ></HzInput>
        </HzFormItem>
        <HzFormItem
          label="运行监控通知手机号"
          prop="msgPhone"
          label-width="150px"
        >
          <HzInput
            v-model="form.msgPhone"
            placeholder="运行监控通知手机号"
            class="input240"
          ></HzInput>
          <span style="color: red">(多个手机号以英文半角逗号隔开)</span>
        </HzFormItem>
        <HzFormItem
          label="技术经理ID号"
          label-width="150px"
          prop="techManagerNo"
        >
          <HzSelect
            v-model="form.techManagerNo"
            class="input240"
            placeholder="技术经理ID号"
            remote
            filterable
            clearable
            :remote-method="remoteMethod"
          >
            <HzOption
              v-for="v in searchOption"
              :key="v.operNo"
              :label="v.operName + '-' + v.operNo"
              :value="v.operName + '-' + v.operNo"
            ></HzOption>
          </HzSelect>
        </HzFormItem>
        <HzFormItem
          v-if="title == '编辑服务'"
          label="技术经理名称"
          label-width="150px"
        >
          <HzInput
            v-model="form.techManagerNoName"
            disabled
            placeholder="技术经理名称"
            class="input240"
          ></HzInput>
        </HzFormItem>
        <HzFormItem label="按钮通道" prop="channel" label-width="150px">
          <el-radio-group v-model="form.channel" style="width: 300px">
            <el-radio :value="0" :disabled="title == '编辑服务'">
              角色-用户
            </el-radio>
            <el-radio :value="1" :disabled="title == '编辑服务'">
              角色-岗位
            </el-radio>
            <el-radio :value="3" :disabled="title == '编辑服务'">
              全部
            </el-radio>
          </el-radio-group>
          <span style="color: red">(请谨慎选择通道,不允许修改)</span>
        </HzFormItem>
      </HzForm>
      <template #footer>
        <HzButton type="default" @click="cancel">取消</HzButton>
        <HzButton
          type="primary"
          @click="submitForm('form', submit, editSubmit)"
        >
          确认
        </HzButton>
      </template>
    </HzDialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick, provide } from "vue";
import { getAppList, getOperByQueryApi } from "@/apis/system/user";
import {
  findAppListPage,
  addAppCoperate,
  updateAppCoperate,
  delMicroService,
} from "@/apis/system/app";
import { ElMessage, ElMessageBox } from "element-plus";

const formItemList = reactive([
  {
    type: "slot",
    label: "服务名称",
    model: "appName",
  },
  {
    type: "input",
    label: "服务中文名称",
    model: "appCName",
  },
]);

const commonParams = ref({});
const formValidateObj = ref({});
const data = ref([]);
const total = ref(0);
const page = ref(1);
const rows = ref(10);
const searchOptionList = ref([]);
const ruleValidate = ref({});
const loading = ref(false);
const title = ref("");
const form = ref({
  appName: "",
  appCName: "",
  businessNo: "",
  msgPhone: "",
  techManagerNo: "",
  channel: 1,
});
const searchOption = ref([]);
const isLoading = ref(false);
const showVisible = ref(false);
const formValidate1 = ref();
const rules = ref({
  appName: [
    { required: true, message: "请输入服务名称", trigger: "blur" },
    { pattern: /^[A-Za-z-]+$/, message: "请输入英文字符" },
  ],
  appCName: [
    { required: true, message: "请输入服务中文名称", trigger: "blur" },
    { pattern: /^[\u0391-\uFFFE5]+$/, message: "请输入中文" },
  ],
  techManagerNo: [
    { required: true, message: "请输入技术经理", trigger: "change" },
  ],
});
// 表单引用
const formValidate = ref(null);
provide("searchFormRef", formValidate);

const getAppQuery = (keyword) => {
  let reg = /[\u4e00-\u9fa5]/;
  let data = {};
  data.current = 1;
  data.size = 1000;
  data.appCName = reg.test(keyword) ? keyword : "";
  data.appName = reg.test(keyword) ? "" : keyword;
  getAppList(data).then((res) => {
    if (res.success) {
      searchOptionList.value = res.result;
    } else {
      searchOptionList.value = [];
    }
  });
};

// 初始化表格
const initTable = () => {
  loading.value = true;
  const params = {
    current: page.value,
    size: rows.value,
    ...formValidateObj.value,
  };
  findAppListPage(params)
    .then((res) => {
      if (res.success) {
        if (Array.isArray(res.result.list)) {
          res.result.list.forEach((item, index) => {
            item.serialNo =
              (data.value.current - 1) * data.value.size + index + 1;
          });
        }
        data.value = res.result.list || [];
        total.value = res.result.total;
      }
    })
    .finally(() => {
      loading.value = false;
    });
};

const handleOnPage = (obj) => {
  page.value = obj.page;
  rows.value = obj.rows;
  initTable();
};

const handleReset = () => {
  formValidateObj.value = {};
  initTable();
};

const handleSubmit = () => {
  console.log("formValidateObj", formValidateObj);
  formValidate.value?.validate((valid) => {
    if (valid) {
      page.value = 1;
      initTable();
    }
  });
};

const getRemote = (query) => {
  if (query !== "") {
    getAppQuery(query);
  }
};

const onAdd = () => {
  showVisible.value = true;
  title.value = "新增服务";
  for (let i in form.value) {
    form.value[i] = "";
  }
  form.value.channel = 1;
  form.value.techManagerNo = "";
};

const cancel = () => {
  if (title.value == "新增服务") {
    nextTick(() => {
      for (let i in form.value) {
        form.value[i] = "";
      }
    });
  }
  searchOption.value = [];
  searchOptionList.value = [];
  form.value.channel = 1;
  isLoading.value = false;
  showVisible.value = false;
};

const getOperByQuery = (keyword) => {
  getOperByQueryApi({ keyword }).then((res) => {
    if (res.success) {
      searchOption.value = res.result;
    } else {
      searchOption.value = [];
    }
  });
};

const remoteMethod = (query) => {
  if (query !== "") {
    getOperByQuery(query);
  } else {
    searchOption.value = [];
  }
};

const submitForm = (formName, add, edit) => {
  isLoading.value = true;
  formValidate1.value.validate((valid) => {
    if (valid) {
      if (title.value.includes("新增")) {
        add();
      } else {
        edit();
      }
    } else {
      isLoading.value = false;
      return false;
    }
  });
};

const checkIphoneNumber = (str) => {
  let reg = /^1[3|5|7|8|9][0-9]\d{8}$/;
  if (str.length == 0) {
    return true;
  }
  if (str == "null") {
    return true;
  }
  if (str.includes(",")) {
    let arr = [];
    arr = str.split(",");
    let flag = false;
    for (let i = 0, len = arr.length; i < len; i++) {
      if (arr[i]) {
        if (reg.test(arr[i])) {
          flag = true;
        } else {
          flag = false;
          ElMessage.error("第" + (i + 1) + "项手机号不正确,请重新填写！");
          return false;
        }
      }
    }
    if (flag) {
      return true;
    }
  } else {
    if (reg.test(str)) {
      return true;
    }
    ElMessage.error("手机号不正确,请重新填写！");
    return false;
  }
};

//增加微服务提交
const submit = () => {
  let data = {};
  data.appName = form.value.appName;
  data.appCName = form.value.appCName;
  data.techManagerNo = form.value.techManagerNo
    ? form.value.techManagerNo.split("-")[1]
    : "";
  data.msgPhone = String(form.value.msgPhone);
  data.businessNo = form.value.businessNo
    ? form.value.businessNo.split("-")[1]
    : "";
  data.channel = form.value.channel;
  if (!checkIphoneNumber(data.msgPhone)) {
    return;
  }
  addAppCoperate(data).then((res) => {
    if (res.success) {
      showVisible.value = false;
      isLoading.value = false;
      form.value.appName = "";
      initTable();
    } else {
      isLoading.value = false;
    }
  });
};

//编辑微服务提交
const editSubmit = () => {
  let data = {};
  data.appName = form.value.appName;
  data.appNo = form.value.appNo;
  data.appCName = form.value.appCName;
  data.techManagerNo = form.value.techManagerNo
    ? form.value.techManagerNo.split("-")[1]
    : "";
  data.msgPhone = form.value.msgPhone ? String(form.value.msgPhone) : "";
  data.businessNo = form.value.businessNo
    ? form.value.businessNo.split("-")[1]
    : "";
  data.channel = form.value.channel;
  if (!checkIphoneNumber(data.msgPhone)) {
    return;
  }
  updateAppCoperate(data).then((res) => {
    if (res.success) {
      isLoading.value = false;
      form.value.appName = "";
      initTable();

      nextTick(() => {
        showVisible.value = false;
      });
    } else {
      isLoading.value = false;
    }
  });
};
//编辑微服务
const handleEdit = (row) => {
  showVisible.value = true;
  title.value = "编辑服务";
  form.value = JSON.parse(JSON.stringify(row));
  form.value.businessNo = `${
    form.value.businessNoName + "-" + form.value.businessNo
  }`;
  form.value.techManagerNo = `${
    form.value.techManagerNoName + "-" + form.value.techManagerNo
  }`;
};

const onDelete = (row) => {
  ElMessageBox.confirm("此操作将删除该数据, 是否继续?", {
    type: "warning",
  }).then(() => {
    let data = {};
    data.appNo = row.appNo;
    delMicroService(data).then((res) => {
      if (res.success) {
        ElMessage.success("删除成功");
        initTable();
      } else {
        //              3111072 请先删除子节点
        //              删除服务 3111060 状态码，提示用户   请先删除服务下对应的角色和菜单
        if (res.errorCode == 3111072) {
          ElMessage.error("请先删除服务子节点");
        } else if (res.errorCode == 3111060) {
          ElMessage.error("请先删除服务下对应的角色和菜单");
        }
      }
    });
  });
};

const columns = computed(() => [
  {
    title: "序号",
    key: "dataNo",
    minWidth: 60,
    render: (h, params) => {
      return h("span", {}, (page.value - 1) * rows.value + params.index + 1);
    },
  },
  {
    title: "服务名称",
    key: "appName",
    minWidth: 180,
  },
  {
    title: "服务中文名称",
    key: "appCName",
    minWidth: 120,
  },
  {
    title: "业务管理员",
    key: "businessNoName",
    minWidth: 160,
  },
  {
    title: "运行监控通知手机号",
    key: "msgPhone",
    minWidth: 150,
  },
  {
    title: "技术经理",
    key: "techManagerNoName",
    minWidth: 120,
  },
  {
    title: "按钮通道",
    key: "channel",
    minWidth: 120,
    render: (h, params) => {
      return h(
        "span",
        {},
        params.row.channel == 1
          ? "角色-岗位"
          : params.row.channel == 3
            ? "全部"
            : "角色-用户",
      );
    },
  },
  {
    title: "创建人",
    key: "createOper",
    minWidth: 120,
  },
  {
    title: "创建时间",
    key: "createDate",
    minWidth: 120,
  },
  {
    title: "修改人",
    key: "modifyOper",
    minWidth: 120,
  },
  {
    title: "修改时间",
    key: "modifyDate",
    minWidth: 120,
  },
  {
    title: "操作",
    align: "center",
    minWidth: "180px",
    fixed: "right",
    render: (h, params) => {
      let edit = h(
        "span",
        {
          class: ["f-mr16"],
          onClick: () => {
            handleEdit(params.row);
          },
        },
        "编辑",
      );
      let del = h(
        "span",
        {
          class: ["f-mr16", "red"],
          onClick: () => {
            onDelete(params.row);
          },
        },
        "删除",
      );

      let btns = [edit, del];
      return h(
        "div",
        {
          class: ["blue", "f-cp"],
        },
        Array.from(new Set(btns)),
      );
    },
  },
]);

// 生命周期
onMounted(() => {
  initTable();
});
</script>

<style scoped lang="scss">
.input240 {
  width: 240px !important;
  margin-left: 10px !important;
}
</style>
