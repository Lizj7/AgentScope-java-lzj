<template>
  <div class="app-container menu">
    <!--工具栏-->
    <div class="flex">
      <div class="menu-list">
        <div style="margin: 10px">
          <div class="flex">
            <HzSelect
              v-model.trim="appName"
              placeholder="请输入服务名称"
              remote
              filterable
              clearable
              :remote-method="getRemote"
              @change="changeAppName"
            >
              <HzOption
                v-for="v in searchOptionList"
                :key="v.roleNo"
                :label="v.appCName + '+' + v.appName"
                :value="v.appName"
              />
            </HzSelect>
            <HzButton
              style="margin-left: 10px"
              type="primary"
              @click="getAppListFun"
            >
              搜索
            </HzButton>
          </div>
          <div>
            <HzTree
              class="f-mt10 pb10 custom-tree"
              :data="options"
              :expand-on-click-node="false"
              node-key="id"
              :highlight-current="true"
              :height="700"
              @node-click="handleNodeClick"
            />
          </div>
        </div>
      </div>
      <div class="hz-list-content">
        <div class="f-btn-group">
          <hwz-button
            icon="Plus"
            value="新增"
            type="primary"
            msg="新增"
            icon-class="el-icon-info"
            :disabled="!appNo"
            @click="addFun"
          ></hwz-button>
          <hwz-table-page
            ref="hzTable"
            :columns="columns"
            :data="tableData"
            :load="getMenus"
            :total="0"
            :loading="loading"
            :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
            row-key="menuId"
            :expand-row-keys="expandRows"
            :default-expand-all="false"
          ></hwz-table-page>
        </div>
      </div>
    </div>
  </div>

  <!--新增或者修改-->
  <HzDialog
    v-model="showVisible"
    append-to-body
    :close-on-click-modal="false"
    :before-close="cancel"
    :title="title"
    width="630px"
    top="10px"
  >
    <HzForm
      ref="formValidate"
      :inline="true"
      :model="form"
      :rules="rules"
      label-width="80px"
      style="margin-top: 10px"
      label-position="left"
    >
      <HzFormItem label="菜单类型" prop="menuType">
        <el-radio-group v-model="form.menuType" @change="watchMenuType">
          <el-radio value="1" :disabled="title == '编辑菜单'">
            主菜单
          </el-radio>
          <el-radio value="2" :disabled="title == '编辑菜单'">
            子菜单
          </el-radio>
          <el-radio value="3" :disabled="title == '编辑菜单'">
            按钮/权限
          </el-radio>
        </el-radio-group>
      </HzFormItem>
      <HzFormItem label="菜单名称" prop="name">
        <HzInput
          v-model.trim="form.name"
          maxlength="30"
          style="width: 450px"
          placeholder="菜单标题"
          @blur="excuteCheck(formSearch.appNo, form.name, 2)"
        />
      </HzFormItem>
      <HzFormItem v-if="!(form.menuType == 1)" label="上级菜单" prop="parentId">
        <HzPopover placement="bottom-start" width="490" trigger="click">
          <HzTree
            ref="treeRef"
            :data="treeData"
            :props="props"
            node-key="id"
            @node-click="handleCheckChange"
          />
          <template #reference>
            <HzInput
              v-model="parentName"
              style="width: 450px"
              readonly
              placeholder="上级菜单"
            />
          </template>
        </HzPopover>
      </HzFormItem>
      <HzFormItem label="菜单路径" prop="path">
        <HzInput
          v-model.trim="form.path"
          maxlength="1000"
          placeholder="菜单路径"
          style="width: 450px"
          @blur="excuteCheck(formSearch.appNo, form.path, 1)"
        />
      </HzFormItem>
      <HzFormItem label="前端组件" prop="component">
        <HzInput
          v-model.trim="form.component"
          maxlength="1000"
          style="width: 450px"
          placeholder="前端组件"
        />
      </HzFormItem>
      <HzFormItem label="路由名" prop="routerName">
        <HzInput
          v-model.trim="form.routerName"
          maxlength="1000"
          style="width: 450px"
          placeholder="路由名"
        />
      </HzFormItem>
      <HzFormItem label="菜单图标" prop="icons">
        <HzPopover placement="bottom-start" width="490" trigger="click">
          <IconSelect ref="iconSelect" @selected="selected" />
          <template #reference>
            <HzInput
              v-model="form.icon"
              :suffix-icon="form.icon ? getNewIconName(form.icon) : ''"
              style="width: 450px"
              readonly
            >
              <hz-icon>
                <component :is="getNewIconName(form.icon)" />
              </hz-icon>
            </HzInput>
          </template>
        </HzPopover>
      </HzFormItem>
      <HzFormItem label="菜单排序" prop="menuSort">
        <HzInputNumber
          v-model.number="form.menuSort"
          placeholder="菜单排序，1为最高"
          :min="1"
          :controls="false"
          :precision="0"
          :step="1"
          style="width: 450px"
        />
      </HzFormItem>
      <HzFormItem
        v-if="form.menuType != 3"
        label="叶子节点"
        prop="isLeaf"
        label-width="120px"
      >
        <el-radio v-model="form.isLeaf" value="1">是</el-radio>
        <el-radio v-model="form.isLeaf" value="0">否</el-radio>
</HzFormItem
      ><br />
      <HzFormItem label="设置权限" prop="control" label-width="120px">
        <el-radio v-model="form.control" value="1">是</el-radio>
        <el-radio v-model="form.control" value="0">否</el-radio>
</HzFormItem
      ><br />
      <HzFormItem label="缓存组件" prop="notCache" label-width="120px">
        <el-radio v-model="form.notCache" value="1">是</el-radio>
        <el-radio v-model="form.notCache" value="0">否</el-radio>
</HzFormItem
      ><br />
      <HzFormItem label="隐藏标签栏" prop="hideInTagNav" label-width="120px">
        <el-radio v-model="form.hideInTagNav" value="1">是</el-radio>
        <el-radio v-model="form.hideInTagNav" value="0">否</el-radio>
      </HzFormItem>

      <HzFormItem label="菜单说明" prop="detailDesc">
        <HzInput
          v-model="form.detailDesc"
          type="textarea"
          maxlength="1000"
          show-word-limit
          placeholder="菜单说明"
          style="width: 450px"
        />
      </HzFormItem>
      <HzFormItem
        v-if="title == '编辑菜单' && roleList.length"
        label="绑定角色"
        prop="permission2"
      >
        <p
          style="width: 450px; color: #2a7aff; tranform: translate(10px, 10px)"
        >
          <span v-for="(v, index) in roleList" :key="index">{{
            v.roleName + " "
          }}</span>
        </p>
      </HzFormItem>
    </HzForm>
    <template #footer>
      <el-button
        type="primary"
        :disabled="isLoading"
        @click="submitForm('form')"
      >
        确认
      </el-button>
      <el-button type="default" @click="cancel">取消</el-button>
    </template>
  </HzDialog>

  <addRole
    v-if="addRoleVisible"
    :add-role-visible="addRoleVisible"
    :app-name="addRoleAppName"
    :add-role-app-name-menu-no="addRoleAppNameMenuNo"
    :add-menu-name="addMenuName"
    @input="closeRoleVisible"
  ></addRole>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRoute } from "vue-router";
import Cookies from "js-cookie";
import {
  checkPathIsDup,
  findNameIsDup,
  cryptogetMenuAllTree,
  getMenuAllTree,
  checkCancelMenu,
  confirmCancelMenu,
  delMenuRoleByMenuId,
  addMenu,
  updateMenu,
  getMenuList,
  findChildrenById,
  getBindMenuRoles,
  findAllMenu,
} from "@/apis/system/menu";
import { getAppList } from "@/apis/system/user";
import { buryPoint } from "@/apis/system/app";
import { setMenuId } from "@/mixins/common.js";
import { getMenuRouterId } from "@/utils/auth";
import useUserStore from "@/stores/base/user";
import { storeToRefs } from "pinia";
import { getNewIconName } from "@/utils/iconNameMap";
import * as ElementPlusIconsVue from "@element-plus/icons-vue";
import IconSelect from "@/components/IconSelect/index.vue";
import { ElMessage, ElMessageBox } from "element-plus";
import addRole from "../component/addRole.vue";

const route = useRoute();

const userStore = useUserStore();
const { userInfo } = storeToRefs(userStore);

// 响应式数据
const addRoleVisible = ref(false);
const addRoleAppNameMenuNo = ref("");
const addMenuName = ref("");
const table = ref(null);
const formValidate = ref(null);
const search = ref("");
const expandRow = ref([]);
const expandRows = ref([]);
const roleList = ref([]);
const loading = ref(false);
const isLoading = ref(false);
const showVisible = ref(false);
const title = ref("新增菜单");
const appName = ref("");
const appNo = ref("");
const appNoCrypto = ref(null);
const getNotQianAppNoCrypto = ref(null);
const searchOptionList = ref([]);
const options = ref([]);
const tableData = ref([]);
const disableIsLeaf = ref(false);
const excuteNumber = ref(1);
const message = ref("");
const cacheMenu = ref([]);
const addRoleAppName = ref("");
const menus = ref([
  { id: "0", label: "请选择菜单", menuNo: "0", children: null },
]);
const treeData = ref([]);
const props = ref({
  label: "name", // 节点显示的名称字段
  children: "children", // 子节点字段
});
const menuNode = ref({});
const checkWrong = ref(false);
const checkRight = ref(false);
const nameWrong = ref(false);
const nameRight = ref(false);
const selectedId = ref("");

const form = ref({
  menuType: "1",
  menuSort: 1,
  name: "",
  path: "",
  icon: "",
  hideInTagNav: "0",
  isLeaf: "1",
  notCache: "0",
  detailDesc: "",
  parentId: "0",
  component: "",
  routerName: "",
  control: "1",
});

const parentName = ref("");

const formSearch = ref({
  appNo: "",
});

const formSearch2 = ref({
  appNo: 1111111,
});

const rules = {
  name: [{ required: true, message: "请输入标题", trigger: "blur" }],
  path: [{ required: true, message: "请输入菜单路径", trigger: "blur" }],
  component: [{ required: true, message: "请输入前端组件", trigger: "blur" }],
  routerName: [{ required: true, message: "请输入路由名称", trigger: "blur" }],
  icon: [{ required: true, message: "图标不能为空", trigger: "blur" }],
};

const isRiskWarn = computed(() => {
  return route.query.app === "warn-third";
});

const closeRoleVisible = () => {
  addRoleVisible.value = false;
};

const findNodeByParentId = (data, parentId) => {
  for (let i = 0; i < data.length; i++) {
    const node = data[i];
    if (node.menuId === parentId) {
      return node;
    }
    if (
      node.children &&
      Array.isArray(node.children) &&
      node.children.length > 0
    ) {
      const found = findNodeByParentId(node.children, parentId);
      if (found) {
        return found;
      }
    }
  }
};

//获取二级三级菜单
const loadNode = async () => {
  const data = {
    appNoCrypto: getNotQianAppNoCrypto.value,
    roleNoCrypto: "",
  };

  const res = await findAllMenu(data);
  if (res.success) {
    const children = res.result.children || [];
    treeData.value = children;
    if (title.value == "编辑菜单" && form.value.parentMenuId) {
      parentName.value = findNodeByParentId(
        treeData.value,
        form.value.parentMenuId,
      ).name;
    }
  }
};

//新增菜单
const addFun = () => {
  menus.value = [{ id: "0", label: "请选择菜单", menuNo: "0", children: null }];
  excuteNumber.value = 1;
  showVisible.value = true;
  title.value = "新增菜单";
  form.value.icon = "";
  form.value.path = "";
  form.value.name = "";
  form.value.menuType = "1";
  form.value.menuSort = 1;
  form.value.component = "";
  form.value.routerName = "";
  form.value.parentId = "0";
  form.value.notCache = "0";
  form.value.isLeaf = "0";
  form.value.detailDesc = "";
  form.value.hideInTagNav = "0";
  parentName.value = "";
  disableIsLeaf.value = false;
  if (isRiskWarn.value) {
    form.value.control = "1";
  } else {
    form.value.control = "";
  }
  loadNode();
};

//获取绑定角色
const getBindMenuRolesFun = async (id) => {
  try {
    const res = await getBindMenuRoles({ id });
    if (res.success) {
      roleList.value = res.result || [];
    } else {
      roleList.value = [];
      ElMessage.error(res.message || "获取绑定角色失败");
    }
  } catch (error) {
    roleList.value = [];
    console.error("获取绑定角色失败:", error);
    ElMessage.error("获取绑定角色失败");
  }
};

//编辑框
const handleEdit = (row) => {
  disableIsLeaf.value = false;
  form.value = JSON.parse(JSON.stringify(row));
  selectedId.value = JSON.parse(JSON.stringify(row)).parentMenuId;
  menus.value = [{ id: "0", label: "请选择菜单", children: null }];
  showVisible.value = true;
  title.value = "编辑菜单";
  parentName.value = "";
  getBindMenuRolesFun(form.value.id);
  loadNode();
};

const watchMenuType = (value) => {
  if (value == 3) {
    form.value.isLeaf = "1";
  } else {
    form.value.isLeaf = "0";
  }
};

const selected = (name) => {
  form.value.icon = name;
};

const handleCheckChange = (node) => {
  menuNode.value = node;
  form.value.parentId = node.menuId;
  parentName.value = node.name;
  document.body.click();
};

//取消
const cancel = () => {
  showVisible.value = false;
  isLoading.value = false;
};

//获取getAppNo
const getAppNoByAppName = (arr, appName) => {
  for (let i = 0, len = arr.length; i < len; i++) {
    if (arr[i].appName == appName) {
      return arr[i].appNo;
    }
  }
};

//获取appNoCrypto
const getappNoCrypto = (arr, appName) => {
  for (let i = 0, len = arr.length; i < len; i++) {
    if (arr[i].appName == appName) {
      return arr[i].appNoCrypto;
    }
  }
};

//获取二级三级菜单
const getMenus = async (tree, treeNode, resolve) => {
  console.log("Loading child menus for:", tree);

  const data = {
    appNoCrypto: getNotQianAppNoCrypto.value,
    parentMenuId: tree.menuId,
    type: route.query.app ? 1 : -1,
  };

  if (route.query.app) {
    addRoleAppName.value = route.query.app;
    data.appNoCrypto = appNoCrypto.value;
  }

  try {
    const res = await cryptogetMenuAllTree(data);
    if (res.success) {
      const children = res.result.children || [];
      children.forEach((item) => {
        item.hasChildren = Boolean(item.subCount);
        item.children = [];
      });
      resolve(children);
    } else {
      message.value = res.message;
      resolve([]);
    }
  } catch (error) {
    console.error("Failed to load menu:", error);
    resolve([]);
  }
};

const buryPointFun = () => {
  setTimeout(() => {
    buryPoint({
      menuId: getMenuRouterId(),
      menuName: "菜单管理",
      operNo: userInfo.value.operNo,
      path: route.path,
    }).then((res) => {});
  }, 1500);
};

const handleNodeClick = async (node) => {
  tableData.value = [];
  loading.value = true;
  addRoleAppName.value = node.appName;
  search.value = "";
  expandRows.value = [];
  expandRow.value = [];
  appNo.value = node.appNo;
  formSearch.value.appNo = node.appNo;
  getNotQianAppNoCrypto.value = node.appNoCrypto;

  let data = {
    appNoCrypto: node.appNoCrypto,
    parentMenuId: 0,
    type: -1,
  };

  if (route.query.app) {
    data.type = 1;
    addRoleAppName.value = route.query.app;
    data.appNoCrypto = appNoCrypto.value;
  }

  if (route.query.app) {
    Cookies.set("app", route.query.app, { expires: 1 });
  } else {
    Cookies.remove("app");
  }

  try {
    const res = await cryptogetMenuAllTree(data);
    if (res.success) {
      if (res.result.children) {
        res.result.children.forEach((item) => {
          item.hasChildren = true;
          item.children = [];
        });
        tableData.value = res.result.children;
        cacheMenu.value = res.result.children;
      } else {
        res.result.children = [];
        tableData.value = res.result.children;
        cacheMenu.value = res.result.children;
      }
    } else {
      message.value = res.message;
    }
  } catch (err) {
    console.error(err);
  } finally {
    loading.value = false;
  }
};

const getAppListFun = async () => {
  tableData.value = [];
  appNo.value = "";
  let data = {
    appName: appName.value,
    appCName: "",
  };

  try {
    const res = await getAppList(data);
    if (res.success) {
      res.result.forEach((item) => {
        item.id = item.appNo;
        item.label = `${item.appName}(${item.appCName})`;
        item.children = item.children || null;
        item.hasChildren = item.children === null;
      });

      options.value = res.result;
      if (route.query.app) {
        appNo.value = getAppNoByAppName(res.result, route.query.app);
        appNoCrypto.value = getappNoCrypto(res.result, route.query.app);
        formSearch.value.appNo = appNo.value;
        formSearch2.value.appNo = appNo.value;
        handleNodeClick(formSearch2.value);
      }
    } else {
      // 需要确认消息提示方式，可以用 ElMessage 或根据项目规范处理
      message.value = res.message;
      options.value = [];
    }
  } catch (error) {
    console.error("获取应用列表失败:", error);
    options.value = [];
    message.value = "获取应用列表失败";
  }
};

// 方法实现保持不变
const changeAppName = (value) => {
  if (!value) {
    searchOptionList.value = [];
    appName.value = "";
    getAppListFun();
  }
};

// 其他方法...
const getAppQuery = async (keyword) => {
  let reg = /[\u4e00-\u9fa5]/;
  let data = {
    current: 1,
    size: 1000,
    appCName: reg.test(keyword) ? keyword : "",
    appName: reg.test(keyword) ? "" : keyword,
  };
  const res = await getAppList(data);
  if (res.success) {
    searchOptionList.value = res.result;
  } else {
    searchOptionList.value = [];
  }
};

const getRemote = (query) => {
  if (query !== "") {
    getAppQuery(query);
  } else {
    searchOptionList.value = [];
  }
};

const excuteCheck = (appNo, path, type) => {
  setTimeout(() => {
    let data = {};
    data.appNo = appNo;
    if (!path) {
      return;
    }
    if (type == 1) {
      data.path = path;
    } else if (type == 2) {
      data.name = path;
      if (form.value.menuType == 3) {
        return;
      }
    }
    if (title.value == "编辑菜单") {
      data.menuId = form.value.menuId;
    }
    if (type == 1) {
      checkPathIsDup(data).then((res) => {
        if (res.success) {
          checkRight.value = true;
          checkWrong.value = false;
          ElMessage.success("路径验证通过");
        } else {
          checkWrong.value = true;
          checkRight.value = false;
          form.value.path = "";
          ElMessage.error("路径重复");
        }
      });
    } else if (type == 2) {
      findNameIsDup(data).then((res) => {
        if (res.success) {
          nameRight.value = true;
          nameWrong.value = false;
          ElMessage.success("标题验证通过");
        } else {
          nameWrong.value = true;
          nameRight.value = false;
          form.value.name = "";
          ElMessage.error("标题重复");
        }
      });
    }
  }, 200);
};

// 根据appNo获取appName
const getAppName = (appNo) => {
  // 在options数组中查找对应的appName
  for (let i = 0; i < options.value.length; i++) {
    if (options.value[i].appNo == appNo) {
      return options.value[i].appName;
    }
  }
  return "";
};

// 获取菜单列表
const getMenuListFun = async () => {
  if (!appNo.value) {
    return;
  }

  const data = {
    appNoCrypto: getNotQianAppNoCrypto.value,
    parentMenuId: 0,
    type: route.query.app ? 1 : -1,
  };

  if (route.query.app) {
    data.type = 1;
    data.appNoCrypto = appNoCrypto.value;
  }

  try {
    tableData.value = [];
    const res = await cryptogetMenuAllTree(data);
    if (res.success) {
      if (res.result.children) {
        res.result.children.forEach((item) => {
          item.hasChildren = true;
          item.children = [];
        });
        tableData.value = res.result.children;
        cacheMenu.value = res.result.children;
      } else {
        res.result.children = [];
        tableData.value = res.result.children;
        cacheMenu.value = res.result.children;
      }
    } else {
      message.value = res.message;
    }
  } catch (err) {
    console.error(err);
  }
};

const handleAddMenu = async () => {
  isLoading.value = true;
  const {
    name,
    menuType,
    parentId,
    menuSort,
    component,
    path,
    icon,
    isLeaf,
    notCache,
    hideInTagNav,
    routerName,
    detailDesc,
    control,
    menuId,
  } = form.value;

  let data = {};
  data.roles = null;
  data.label = name;
  data.name = name;
  data.parentMenuId = parentId == "0" ? appNo.value : parentId;
  data.path = path;
  data.icon = icon;
  data.menuType = Number(menuType);
  data.appNo = Number(appNo.value);
  data.appName = getAppName(appNo.value);
  data.menuSort = menuSort;
  data.isLeaf = isLeaf;
  data.notCache = notCache;
  data.component = component;
  data.routerName = routerName;
  data.hideInTagNav = hideInTagNav;
  data.detailDesc = detailDesc;
  data.control = control;

  if (checkWrong.value) {
    isLoading.value = false;
    return ElMessage.error("菜单路径重复");
  }

  if (menuType == 2 && parentId == 0) {
    isLoading.value = false;
    return ElMessage.error("菜单类型是子菜单时，请选择上级菜单");
  }

  if (!data.parentMenuId) {
    if (menuType == 1) {
      data.parentMenuId = appNo.value;
    } else {
      isLoading.value = false;
      return ElMessage.error("菜单类型是子菜单时或者按钮/权限，请选择上级菜单");
    }
  }

  try {
    const res = await addMenu(data);
    if (res.success) {
      isLoading.value = false;
      await getMenuListFun();
      cancel();
    } else {
      isLoading.value = false;
      if (res.message == "4000001") {
        ElMessage.error("添加主菜单，子菜单时候,上级菜单是叶子节点");
      } else if (res.message == "4000000") {
        ElMessage.error("添加按钮时候,上级菜单不是叶子节点");
      } else {
        ElMessage.error(res.message);
      }
    }
  } catch (error) {
    isLoading.value = false;
    console.error("添加菜单失败:", error);
  }
};

const handleUpdateMenu = async () => {
  isLoading.value = true;
  const {
    name,
    menuType,
    id,
    parentId,
    icon,
    menuId,
    menuSort,
    component,
    path,
    isLeaf,
    notCache,
    hideInTagNav,
    routerName,
    detailDesc,
  } = form.value;
  if (parentId) {
    selectedId.value = parentId; //parentId为真是编辑子菜单时 且选择了其他菜单时
  }
  if (form.value.menuType == 1) {
    // 编辑主菜单时 parentMenuId就等于自身的id
    selectedId.value = "";
  }

  let data = {};
  data.roles = null;
  data.label = name;
  data.name = name;
  data.icon = icon;
  data.parentMenuId = selectedId.value;
  data.path = path;
  data.menuType = Number(menuType);
  data.appNo = Number(appNo.value);
  data.appName = getAppName(appNo.value);
  data.menuSort = menuSort;
  data.menuId = menuId;
  data.isLeaf = isLeaf;
  data.id = id;
  data.notCache = notCache;
  data.routerName = routerName;
  data.component = component;
  data.hideInTagNav = hideInTagNav;
  data.detailDesc = detailDesc;
  data.control = form.value.control;

  if (data.parentMenuId == data.menuId) {
    isLoading.value = false;
    return ElMessage.error("上级菜单不能与填写菜单相同");
  }

  try {
    const res = await updateMenu(data);
    if (res.success) {
      isLoading.value = false;
      await getMenuListFun();
      cancel();
    } else {
      isLoading.value = false;
      ElMessage.error(res.message);
    }
  } catch (error) {
    isLoading.value = false;
    console.error("更新菜单失败:", error);
  }
};

const submitForm = async () => {
  await formValidate.value.validate();
  if (title.value === "新增菜单") {
    await handleAddMenu();
  } else {
    await handleUpdateMenu();
  }
};

const onDelete = (row) => {
  ElMessageBox.confirm("此操作将删除该数据, 是否继续?", {
    type: "warning",
  }).then(() => {
    let data = {};
    data.id = row.id;
    data.type = 2;
    confirmCancelMenu(data).then((res) => {
      if (res.success) {
        ElMessage.success("删除成功");
        getMenuListFun();
      } else if (res.errorCode == 3111072) {
        ElMessage.error("请先删除服务子节点");
      } else if (res.errorCode == 3111060) {
        ElMessage.error("请先删除服务下对应的角色和菜单");
      } else {
        ElMessage.error(res.message);
      }
    });
  });
};

const onAddRoleEvent = (row) => {
  const { id, name } = row;
  addRoleVisible.value = true;
  addRoleAppNameMenuNo.value = id;
  addMenuName.value = name;
};

const delMenuRole = (row) => {
  ElMessageBox.confirm("此操作将解除关系, 是否继续?", {
    type: "warning",
  }).then(() => {
    let data = {};
    data.id = row.id;
    data.type = 1;
    confirmCancelMenu(data).then((res) => {
      if (res.success) {
        delMenuRoleByMenuId(data).then((res) => {
          if (res.success) {
            ElMessage.success("解除成功");
          }
        });
      } else {
        ElMessageBox.confirm(res.message, "操作提示", {
          confirmButtonText: "确认",
          cancelButtonText: "取消",
          type: "warning",
        }).then(() => {
          delMenuRoleByMenuId(data).then((res) => {
            if (res.success) {
              ElMessage.success("解除成功");
            } else {
              ElMessage.error(res.message);
            }
          });
        });
      }
    });
  });
};

const columns = computed(() => [
  {
    title: "菜单名称",
    key: "name",
    minWidth: 180,
  },
  {
    title: "菜单类型",
    key: "menuType",
    minWidth: 80,
    render: (h, params) => {
      return h(
        "span",
        {},
        params.row.menuType == 1
          ? "主菜单"
          : params.row.menuType == 2
            ? "子菜单"
            : "按钮",
      );
    },
  },
  {
    title: "菜单路径",
    key: "path",
    minWidth: 120,
  },
  {
    title: "前端组件",
    key: "component",
    minWidth: 120,
  },
  {
    title: "路由名称",
    key: "routerName",
    minWidth: 120,
  },
  {
    title: "图标",
    key: "icon",
    minWidth: 120,
    render: (h, params) => {
      const IconComponent =
        ElementPlusIconsVue[getNewIconName(params.row.icon)];
      return params.row.icon
        ? h(IconComponent, { width: "1em", height: "1em" })
        : "";
    },
  },
  {
    title: "菜单排序",
    key: "menuSort",
  },
  {
    title: "设置权限",
    key: "control",
    minWidth: 80,
    render: (h, params) => {
      let control = h("span", { style: "color: #5ecdb5" }, "是");
      let control1 = h("span", { style: "color: #ff6868" }, "否");
      return params.row.control == "1" ? control : control1;
    },
  },
  {
    title: "叶子节点",
    key: "cache",
    minWidth: 80,
    render: (h, params) => {
      let isLeaf = h("span", { style: "color: #5ecdb5" }, "是");
      let isLeaf1 = h("span", { style: "color: #ff6868" }, "否");
      return params.row.isLeaf == "1" ? isLeaf : isLeaf1;
    },
  },
  {
    title: "缓存",
    key: "notCache",
    minWidth: 60,
    render: (h, params) => {
      return h("span", {}, params.row.notCache == 1 ? "是" : "否");
    },
  },
  {
    title: "隐藏标签栏",
    key: "hidden",
    minWidth: 95,
    render: (h, params) => {
      return h("span", {}, params.row.hideInTagNav == 0 ? "否" : "是");
    },
  },
  {
    title: "菜单说明",
    key: "detailDesc",
    minWidth: 120,
  },
  {
    title: "创建人",
    key: "createOper",
    minWidth: 90,
  },
  {
    title: "创建时间",
    key: "createDate",
    minWidth: 250,
  },
  {
    title: "修改人",
    key: "modifyOper",
    minWidth: 90,
  },
  {
    title: "修改时间",
    key: "modifyDate",
    minWidth: 250,
  },
  {
    title: "操作",
    align: "center",
    minWidth: 320,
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

      let addRoleEvent = h(
        "span",
        {
          class: ["f-mr16"],
          onClick: () => {
            onAddRoleEvent(params.row);
          },
        },
        "绑定角色",
      );

      let delRoleEvent = h(
        "span",
        {
          class: ["f-mr16", "red"],
          onClick: () => {
            delMenuRole(params.row);
          },
        },
        "解除角色",
      );

      let btns = [edit, del, addRoleEvent, delRoleEvent];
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

onMounted(() => {
  setMenuId();
  buryPointFun();
  getAppListFun();
});
</script>

<style lang="scss" scoped>
/* 样式保持不变 */
::v-deep .el-input-number .el-input__inner {
  text-align: left;
}
.app-container {
  height: 98%;
}
.menu-list {
  min-width: 222px;
  max-width: 222px;
  min-height: 800px;
  background-color: var(--hz-list-content-bg-color);
  border-radius: 8px;
  box-shadow: var(--hz-list-content-box-shadow);
  margin-right: 10px;
}
.custom-tree {
  width: 100%;
  height: calc(100vh - 17rem);
  overflow-x: auto;
  overflow-y: auto;
}
.hz-list-content {
  margin-top: 0;
  width: calc(100% - 232px);
}
</style>
