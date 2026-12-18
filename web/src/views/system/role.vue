<template>
  <div class="hz-list">
    <hz-card shadow="never" class="my-hz-card">
      <template #header>
        <div class="clearfix">
          <span class="f-16 f-wb">
            <HzDocLink>角色管理</HzDocLink>
          </span>
        </div>
      </template>
      <HzSearchBar
        :multi="false"
        class="filter-box"
        @on-query="handleSubmit"
        @on-reset="reset"
      >
        <HzForm ref="formRef">
          <el-form-item
            v-if="!isRiskCheck && !route.query.app"
            label="服务名称 "
            class="mbt-2"
          >
            <!-- <HzInput v-model.trim="formSearch.appName" size="small" clearable placeholder="服务名称"  /> -->
            <HzSelect
              v-model.trim="formSearch.appName"
              placeholder="请输入服务名称"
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
          </el-form-item>
          <el-form-item
            v-if="!isRiskCheck && !route.query.app"
            label="服务中文名称 "
            class="mbt-2"
          >
            <HzInput
              v-model.trim="formSearch.appCName"
              size="small"
              clearable
              placeholder="服务中文名称"
            />
          </el-form-item>
          <el-form-item label="角色名称 " class="mbt-2">
            <HzInput
              v-model.trim="formSearch.roleName"
              size="small"
              clearable
              placeholder="输入角色名称"
            />
          </el-form-item>
          <el-form-item label="描述  " class="mbt-2">
            <HzInput
              v-model.trim="formSearch.remark"
              size="small"
              clearable
              placeholder="输入描述"
            />
          </el-form-item>
          <el-form-item label="操作员 " class="mbt-2">
            <HzSelect
              v-model="formSearch.operNo"
              style="width: 250px; margin-right: 10px; margin-top: 5px"
              placeholder="请输入操作员或编号"
              remote
              filterable
              clearable
              :remote-method="remoteMethod"
            >
              <HzOption
                v-for="v in searchOption"
                :key="v.operNo"
                :label="v.operName + '-' + v.operNo"
                :value="v.operNo"
              ></HzOption>
            </HzSelect>
            <!-- <el-select v-model="formSearch.operNo" size="small" filterable clearable placeholder="请选择或输入"  class="inputClass30p">
                                <el-option
                                v-for="item in restaurants"
                                :key="item.operNo"
                                :label="item.operName+'-('+item.operNo+')'"
                                :value="item.operNo">
                                </el-option>
                    </el-select> -->
          </el-form-item>
        </HzForm>
      </HzSearchBar>
    </hz-card>
    <!-- 表单渲染 -->
    <HzDialog
      v-model:visible="showVisible"
      :close-on-click-modal="false"
      :before-close="cancel"
      :title="title"
      width="650px"
      top="10px"
    >
      <el-form
        ref="formRef"
        :inline="true"
        :model="form"
        :rules="rules"
        size="small"
        label-width="90px"
        style="margin-top: 10px"
      >
        <HzFormItem label="角色名称">
          <HzInput
            v-model.trim="form.roleName"
            style="width: 350px"
            maxlength="20"
            show-word-limit
          />
          <i
            v-show="show.value && !isRiskCheck"
            class="el-icon-circle-plus-outline f20 pointer"
            @click="showEng"
          ></i>
        </HzFormItem>
        <span v-if="isRiskCheck">
          <HzFormItem label="角色英文名称">
            <HzInput
              v-model.trim="form.roleEname"
              style="width: 350px"
              maxlength="10"
              show-word-limit
              @blur="checkRoleDup(form.roleEname)"
            />
          </HzFormItem>
        </span>
        <span v-else>
          <HzFormItem v-show="!show.value" label="角色英文名称">
            <HzInput
              v-model.trim="form.roleEname"
              style="width: 350px"
              maxlength="10"
              show-word-limit
            />
            <i class="f20 el-icon-arrow-up pointer" @click="showEng"></i>
          </HzFormItem>
        </span>
        <HzFormItem
          v-if="!route.query.app"
          label="请选择服务"
          label-width="90px"
          prop="appid"
        >
          <HzSelect
            v-model="form.appNo"
            :disabled="title == '编辑角色'"
            style="width: 377px"
            placeholder="请选择"
            clearable
            @change="
              watchAppNoChange(
                form.appNo,
                form.roleNoCrypto ? form.roleNoCrypto : '',
              )
            "
          >
            <HzOption
              v-for="item in options"
              :key="item.name"
              :label="item.appName"
              :value="item.appNo"
            />
          </HzSelect>
        </HzFormItem>
        <HzFormItem v-if="form.appNo" label="菜单快捷操作">
          <el-checkbox-group
            v-model="checkedCities"
            @change="handleCheckedCitiesChange"
          >
            <!-- <el-checkbox v-for="item in choices" :label="item.value" :key="item.label">{{item.label}}</el-checkbox> -->
            <!-- <el-checkbox  label="3" key="3">{{isOpen?'展开':'收起'}}</el-checkbox> -->
            <el-checkbox key="3" label="3">{{ "展开/收起" }}</el-checkbox>
            <el-checkbox key="1" label="1">{{ "全选/全不选" }}</el-checkbox>
            <el-checkbox key="2" label="2">{{ "关联/不关联" }}</el-checkbox>
          </el-checkbox-group>
        </HzFormItem>
        <HzFormItem v-if="form.appNo" label="菜单选择" label-width="90px">
          <span>
            <HzTree
              v-if="!isOpen"
              ref="elTreeRef"
              class="role-list-tree"
              style="width: 377px"
              :props="defaultProps"
              :default-expand-all="false"
              :data="data"
              show-checkbox
              :expand-on-click-node="false"
              node-key="id"
              :highlight-current="true"
              :check-strictly="is_checked"
              :default-checked-keys="checkMenuNo"
              @check-change="checkChange"
            />
            <!-- <i v-if="!isOpen" class="el-icon-circle-plus-outline f20 pointer" @click="open"></i> -->
          </span>
          <span v-if="isOpen">
            <HzTree
              ref="elTreeRef"
              class="role-list-tree"
              style="width: 377px; max-height: 400px; overflow: auto"
              :props="defaultProps"
              :default-expand-all="true"
              :data="data"
              show-checkbox
              :expand-on-click-node="false"
              node-key="id"
              :highlight-current="true"
              :check-strictly="is_checked"
              :default-checked-keys="checkMenuNo"
              @check-change="checkChange"
            />
            <!-- <i class="el-icon-arrow-up f20 pointer" @click="open"></i> -->
          </span>
        </HzFormItem>
        <HzFormItem label="角色级别" prop="level" label-width="90px">
          <HzInput-number
            v-model.number="form.level"
            :min="1"
            placeholder="角色等级，1为最高"
            :controls="false"
            :precision="0"
            :step="1"
            style="width: 377px"
          />
          <!-- <span style="color:red;padding-left:10px">*</span> -->
        </HzFormItem>
        <!-- <HzFormItem label="数据权限" label-width="90px" prop="dataScope">
                <HzSelect v-model="form.dataScope" style="width: 377px" placeholder="请选择" clearable>
                    <HzOption label="全行" value="全行" />
                    <HzOption label="总行" value="总行" />
                    <HzOption label="分行" value="分行" />
                    <HzOption label="支行" value="支行" />
                    <HzOption label="团队" value="团队" />
                    <HzOption label="管户（主办）" value="管户（主办）" />
                </HzSelect>
            </HzFormItem> -->
        <HzFormItem label="描述信息">
          <HzInput
            v-model.trim="form.remark"
            style="width: 380px"
            maxlength="100"
            show-word-limit
            type="textarea"
          />
        </HzFormItem>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <HzButton
            type="primary"
            :disabled="isLoading"
            :loading="isLoading"
            @click="title == '新增角色' ? submit() : editSubmit()"
            >
确认
</HzButton
          >
          <HzButton type="default" @click="cancel">取消</HzButton>
          <HzButton
            v-show="title == '编辑角色'"
            type="primary"
            plain
            size="mini"
            @click="confirmAgain(delRoleByRolesNumber, form)"
            >
删除
</HzButton
          >
        </div>
      </template>
    </HzDialog>
    <!-- 数据列表 -->
    <el-card class="box-card" style="margin-top: 10px">
      <!-- <div slot="header" class="clearfix"> -->
      <HzButton
        class="filter-item"
        size="mini"
        type="primary"
        icon="el-icon-plus"
        @click="addRole"
        >
新增
</HzButton
      >
      <HzTable
        ref="tableRef"
        highlight-current-row
        style="width: 100%; margin-top: 10px"
        :data="tableData"
        max-height="500"
      >
        <HzTableColumn
          show-overflow-tooltip
          prop="serialNo"
          label="序号"
          align="center"
          width="50px"
        />
        <HzTableColumn
          v-if="!isRiskCheck && !route.query.app"
          show-overflow-tooltip
          prop="appName"
          label="服务英文名称"
          align="center"
          min-width="180px"
        />
        <HzTableColumn
          v-if="!isRiskCheck && !route.query.app"
          show-overflow-tooltip
          prop="appCName"
          align="center"
          min-width="120px"
          label="服务中文名称"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="roleName"
          label="角色名称"
          align="center"
          min-width="235px"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="roleEname"
          label="角色英文名称"
          align="center"
          min-width="135px"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="dataScope"
          label="角色类型"
          align="center"
          min-width="100px"
        >
          <template #default="scope">
            <!-- <span>{{scope.row.roleType==1?'人员':(scope.row.roleType==3?'人员+岗位':'人员')}}</span> -->
            <span v-if="scope.row.roleType == 1">人员</span>
            <span v-else-if="scope.row.roleType == 2">岗位</span>
            <span v-else-if="scope.row.roleType == 3">人员+岗位</span>
            <span v-else>无</span>
          </template>
        </HzTableColumn>
        <!-- <HzTableColumn show-overflow-tooltip prop="dataScope"  v-if="!isRiskCheck" label="数据权限" align="center" min-width="100px" /> -->
        <HzTableColumn
          show-overflow-tooltip
          prop="level"
          label="角色级别"
          align="center"
          min-width="100px"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="remark"
          align="center"
          min-width="135px"
          label="描述"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="createName"
          align="center"
          min-width="190px"
          label="创建人名称"
        >
          <template #default="scope">
            <span>
              {{
                scope.row.createName
                  ? scope.row.createName + "-" + scope.row.createOper
                  : scope.row.createOper
              }}
            </span>
          </template>
        </HzTableColumn>
        <HzTableColumn
          show-overflow-tooltip
          prop="createDate"
          align="center"
          min-width="220px"
          label="创建时间"
        />
        <HzTableColumn
          show-overflow-tooltip
          prop="modifyName"
          align="center"
          min-width="220px"
          label="修改人"
        >
          <template #default="scope">
            <span>
              {{
                scope.row.modifyName
                  ? scope.row.modifyName + "-" + scope.row.modifyOper
                  : scope.row.modifyOper
              }}
            </span>
          </template>
        </HzTableColumn>
        <HzTableColumn
          show-overflow-tooltip
          prop="modifyDate"
          align="center"
          min-width="220px"
          label="修改时间"
        />
        <HzTableColumn
          label="操作"
          width="250px"
          fixed="right"
          header-align="center"
          align="left"
        >
          <template #default="scope">
            <HzButton type="text" size="mini" @click="edit(scope.row)"
              >
编辑
</HzButton
            >
            <!-- <span v-if="!isRiskCheck">
                             <HzButton  type="text" size="mini" @click="riskCheckOper(scope.row)">操作员</HzButton>
                        </span> -->
            <span>
              <HzButton
                :disabled="![0, 3].includes(scope.row.channel)"
                type="text"
                size="mini"
                @click="getMemberByRole(scope.row)"
                >绑定操作员</HzButton
              >
            </span>
            <HzButton
              v-show="scope.row.channel == 3 || scope.row.channel == 1"
              type="text"
              size="mini"
              @click="jobManage(scope.row)"
              >
绑定岗位
</HzButton
            >
            <!-- <HzButton v-if="scope.row.channel==1||scope.row.channel==3" type="default" size="mini" @click="disMissRole(scope.row)">解除岗位</HzButton> -->
            <!-- <HzButton v-if="scope.row.channel==0||scope.row.channel==3" type="danger" size="mini" plain @click="confirmAgain(dismissRoleAndPerson,scope.row,1)">解除角色-用户关系</HzButton> -->
          </template>
        </HzTableColumn>
      </HzTable>
      <hzPagination :page-obj="pageObj" @changePage="reviceEvent"></hzPagination>
    </el-card>
  </div>
</template>

<script setup>
import {
  dismissRole,
  delRoleByRolesNumber,
  dismissRoleAndPerson,
  getRolesList,
  getSaveRole,
  addRole,
  getRoleDetail,
} from "@/apis/system/role";
import {
  getAppList,
  getUsersList,
  roleFindRoleEnames,
  getOperByQuery,
} from "@/apis/system/user";
import { getMenuList, getMenuCryptoListByRoles } from "@/apis/system/menu";
import { buryPoint } from "@/apis/system/app";
import { getMenuRouterId } from "@/utils/auth";
import Cookies from "js-cookie";
import { setMenuId } from "@/mixins/common.js";
import { ref, reactive, computed, onMounted, nextTick } from "vue";
import { useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";

// 路由
const route = useRoute();

// refs
const formRef = ref(null);
const elTreeRef = ref(null);
const tableRef = ref(null);

// 响应式数据
const show = ref(true);
const searchOption = ref([]);
const roleAddUserVisible = ref(false);
const roleAddUserData = ref({});
const formInline = ref({});
const rules = ref({
  roleName: [
    {
      required: true,
      message: "请输入名称",
      trigger: "blur",
    },
  ],
});
const buildRoleList = ref([]);
const choices = ref([
  { label: "展开/收起", value: "3" },
  { label: "全选/全不选", value: "1" },
  { label: "父子关联/不关联", value: "2" },
]);
const checkedCities = ref([]);
const restaurants = ref([]);
const defaultProps = ref({
  children: "children",
  label: "label",
});
const query = ref({
  createTime: [],
});
const menus = ref([
  {
    id: "0",
    label: "顶级菜单",
    menuNo: "0",
    children: null,
  },
]);
const checkMenuNo = ref([]); //选中要提交的数组
const selectedKeys = ref([]);
const showVisible = ref(false);
const options = ref([]);
const title = ref("新增角色");
const current = ref(1);
const pageSize = ref(10);
const total = ref(0);
const tableData = ref([]);
const data = ref([]);
const formSearch = ref({
  roleName: "",
  appName: "",
  appCName: "",
  remark: "",
  operNo: null,
});
const searchOptionList = ref([]);
const form = ref({
  roleName: "",
  operNo: "",
  appNo: "",
  dataScope: "",
  roleEname: "",
  appName: "",
  remark: "",
  level: 1,
  parentNo: null,
});
const appNo = ref("");
const menuNo = ref(""); //需要提交的参数
const allMenuId = ref([]);
const isLoading = ref(false);
// 全局操作员编号
const globleOperNo = ref("");
// 分页对象
const pageObj = ref({
  current: 1,
  pageSize: 10,
  total: 0,
});


// 计算属性
const isRiskCheck = computed(() => {
  if (route.query.app && route.query.app == "risk-check") {
    return true;
  }
  return false;
});

const isOpen = computed(() => {
  if (checkedCities.value.includes("3")) {
    return true;
  }
  return false;
});

const allChecked = computed(() => {
  if (checkedCities.value.includes("1")) {
    return true;
  } 
    return false;
  
});

const is_checked = computed(() => {
  if (checkedCities.value.includes("2")) {
    return false;
  }
  return true;
});

// 监听器
const watchAllChecked = () => {
  nextTick(() => {
    if (allChecked.value) {
      if (elTreeRef.value) {
        elTreeRef.value.setCheckedKeys(allMenuId.value);
      }
    } else if (elTreeRef.value) {
        elTreeRef.value.setCheckedKeys([]);
      }
  });
};

const watchIsOpen = () => {
  nextTick(() => {
    if (allChecked.value) {
      if (elTreeRef.value) {
        elTreeRef.value.setCheckedKeys(allMenuId.value);
      }
    }
  });
};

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

// 方法
const getRemote = (query) => {
  if (query !== "") {
    getAppQuery(query);
  } else {
    searchOptionList.value = [];
  }
};

const remoteMethod = (query) => {
  if (query !== "") {
    getOperByQuery(query);
  } else {
    searchOption.value = [];
  }
};

const getOperByQueryMethod = (keyword) => {
  getOperByQuery({ keyword }).then((res) => {
    if (res.success) {
      searchOption.value = res.result;
    } else {
      searchOption.value = [];
    }
  });
};

const roleFindRoleEnamesMethod = () => {
  buildRoleList.value = [];
  if (isRiskCheck.value) {
    roleFindRoleEnames({ appName: "risk-check" }).then((res) => {
      if (res.result && res.result.length) {
        for (let i = 0, len = res.result.length; i < len; i++) {
          buildRoleList.value.push(res.result[i].roleEname);
        }
      }
    });
  }
};

const checkRoleDup = (params) => {
  if (!params) {
return;
}
  if (params) {
    if (buildRoleList.value.includes(params)) {
      form.value.roleEname = "";
      ElMessage.error("英文角色名称重复,请重新填写");
    }
  }
};

const cancelRoleAddUserData = () => {
  roleAddUserData.value = {};
};

const closeRoleAdd = () => {
  roleAddUserVisible.value = false;
};

const riskCheckOper = (row) => {
  roleAddUserVisible.value = true;
  roleAddUserData.value = row;
};

const getRefresh = () => {
  getRolesListMethod();
};

const handleCheckedCitiesChange = (value) => {
  //   if(isOpen.value){
  //       if(checkedCities.value.includes('1')){
  //          for(let i=0,len=checkedCities.value.length;i<len;i++){
  //              if(checkedCities.value[i]=='1'){
  //                 checkedCities.value.splice(i,1)
  //              }
  //          }
  //       }
  //   }
};

const loadAll = () => {
  if (route.query.app) {
    let data = {};
    data.current = 1;
    data.size = 10000;
    getUsersList(data).then((res) => {
      if (res.success) {
        if (res.result) {
          restaurants.value = res.result.list;
        } else {
          restaurants.value = [];
        }
      } else {
        restaurants.value = [];
      }
    });
  }
};

const open = () => {
  isOpen.value = !isOpen.value;
};

//分页组件监听
const reviceEvent = (res) => {
  pageObj.value.current = res.current;
  pageObj.value.pageSize = res.pageSize;
  getRolesListMethod();
};

const showEng = () => {
  if (show.value) {
    show.value = false;
  } else {
    show.value = true;
  }
};

//解除绑定
const disMissRole = (row) => {
  let data = {};
  data.roleNo = row.roleNo;
  data.type = 1;
  dismissRole(data).then((res) => {
    if (res.success) {
      ElMessage.success("解除成功");
      getRolesListMethod();
    } else {
      ElMessage.error(res.message);
    }
  });
};

//删除
const delRoleByRolesNumberMethod = (form) => {
  let data = {};
  data.roleNo = form.roleNo;
  data.type = 2;
  delRoleByRolesNumber(data).then((res) => {
    if (res.success) {
      ElMessage.success("删除成功");
      getRolesListMethod();
      showVisible.value = false;
    } else {
      ElMessage.error(res.message);
    }
  });
};

//解除角色-人关系
const dismissRoleAndPersonMethod = (row) => {
  let data = {};
  data.roleNo = row.roleNo;
  dismissRoleAndPerson(data).then((res) => {
    if (res.success) {
      ElMessage.success("解除成功");
      getRolesListMethod();
    } else if (res.errorCode == 3111068) {
        ElMessage.error("无可解除用户");
      } else {
        ElMessage.error(res.message);
      }
  });
};

// 获取新的菜单节点
const loadNode = (node, resolve) => {
  if (!node.data.appNo) {
return;
}
  setTimeout(() => {
    getMenuList({
      appNo: node.data.appNo,
      id: node.data.id,
      name: "",
    }).then((res) => {
      node.data.children = res.result.map(function (obj) {
        // obj.id=obj.menuNo
        if (!obj.leaf) {
          obj.children = null;
        }
        return obj;
      });
      if (title.value == "新增角色") {
        checkMenuNo.value = [];
      } else {
        is_checked.value = true;
        nextTick(() => {
          checkMenuNo.value = selectedKeys.value;
          if (elTreeRef.value) {
            elTreeRef.value.setCheckedKeys(checkMenuNo.value);
          }
          is_checked.value = false;
        });
      }
      resolve(res.result);
    });
  }, 500);
};

//监听app的切换
const watchAppNoChange = (appNo, roleNo) => {
  // checkedCities.value=[]
  if (appNo) {
    appNo.value = appNo;
  }
  checkMenuNo.value = [];
  if (!getappNoCrypto(appNo.value)) {
return;
}
  getMenuCryptoListByRoles({
    appNoCrypto: getappNoCrypto(appNo.value),
    roleNoCrypto: roleNo ? roleNo : "",
  }).then((res) => {
    if (res.success) {
      data.value = res.result.children;
      allMenuId.value = [];
      getAllMenuId(res.result.children);
    } else {
      ElMessage.error(res.message);
    }
  });
};

const getappNoCrypto = (appNo) => {
  for (let i = 0, len = options.value.length; i < len; i++) {
    if (options.value[i].appNo == appNo) {
      return options.value[i].appNoCrypto;
    }
  }
};

//递归获取整个Menuid
const getAllMenuId = (array) => {
  if (Array.isArray(array)) {
    array.map((item) => {
      allMenuId.value.push(item.id);
      if (item.children && item.children.length > 0) {
        getAllMenuId(item.children);
      }
    });
  }
};

//微服务列表
const getAppListMethod = () => {
  let data = {};
  data.appName = route.query.app ? route.query.app : "";
  data.appCName = "";
  getAppList(data).then((res) => {
    if (res.success) {
      for (let i = 0, len = res.result.length; i < len; i++) {
        res.result[i].id = res.result[i].appNo;
        res.result[i].label = res.result[i].appName;
        if (!res.result[i].children) {
          res.result[i].children = [];
        }
      }

      options.value = res.result;
      if (route.query.app) {
        res.result.map((item) => {
          if (route.query.app == item.appName) {
            form.value.appNo = item.appNo;
            watchAppNoChange(item.appNo, "");
          }
        });
        // form.value.appNo=res.result[0].appNo
        // watchAppNoChange(res.result[0].appNo,'')
      }
    } else {
      ElMessage.error(res.message);
      options.value = [];
    }
  });
};

const handleSubmit = () => {
  pageObj.value.current = 1;
  pageObj.value.pageSize = 10;
  getRolesListMethod();
};

//获取角色列表
const getRolesListMethod = () => {
  if (route.query.app) {
    Cookies.set("app", route.query.app, 1);
  } else {
    Cookies.remove("app");
  }
  const { roleName, appName, appCName, remark, operNo } = formSearch.value;
  let data = {};
  data.operInfoDto = {};
  data.roleName = roleName;
  data.appName = appName;
  data.appCName = appCName;
  data.remark = remark;
  data.current = pageObj.value.current;
  data.size = pageObj.value.pageSize;
  data.roleName ? "" : delete data.roleName;
  data.appName ? "" : delete data.appName;
  data.appCName ? "" : delete data.appCName;
  data.remark ? "" : delete data.remark;
  if (operNo) {
    data.operInfoDto.operNo = operNo;
  }
  operNo ? "" : delete data.operInfoDto;
  getRolesList(data).then((res) => {
    if (res.success) {
      if (res.result) {
        if (Array.isArray(res.result.list)) {
          res.result.list.map((item, index) => {
            item.serialNo = (data.current - 1) * data.size + index + 1;
          });
        }
        tableData.value = res.result.list;
        pageObj.value.total = res.result.total;
      } else {
        ElMessage.error("暂无数据");
      }
    } else {
      ElMessage.error(res.message);
    }
  });
};

//新增角色
const addRoleMethod = () => {
  checkedCities.value = [];
  getAppListMethod();
  roleFindRoleEnamesMethod();
  show.value = true;
  showVisible.value = true;
  title.value = "新增角色";
  for (let i in form.value) {
    form.value[i] = "";
  }
  form.value.level = 1;
};

//取消
const cancel = () => {
  showVisible.value = false;
  is_checked.value = false;
  isLoading.value = false;
  // open.value=false
};

//获取微服务名称
const getAppname = (id) => {
  for (let i = 0, len = options.value.length; i < len; i++) {
    if (options.value[i].appNo == id) {
      return options.value[i].appName;
    }
  }
};

//编辑角色提交
const editSubmit = () => {
  isLoading.value = true;
  if (!form.value.appNo) {
    isLoading.value = false;
    return ElMessage.error("请选择服务");
  }
  if (!form.value.roleName) {
    isLoading.value = false;
    return ElMessage.error("角色不能为空");
  }
  if (isRiskCheck.value) {
    if (!form.value.roleEname) {
      isLoading.value = false;
      return ElMessage.error("角色英文名称不能为空");
    }
  }
  let data = {},
    arr = elTreeRef.value ? elTreeRef.value.getCheckedKeys() : [],
    half = elTreeRef.value ? elTreeRef.value.getHalfCheckedKeys() : [],
    subArr = [...arr, ...half],
    len = subArr.length;
  data.roleName = form.value.roleName;
  data.appName = getAppname(form.value.appNo);
  data.appNo = form.value.appNo;
  data.dataScope = form.value.dataScope;
  data.level = form.value.level;
  data.roleEname = form.value.roleEname;
  data.remark = form.value.remark;
  data.menuNos = len ? subArr : selectedKeys.value;
  // data.validFlag = form.value.validFlag
  data.current = current.value;
  data.size = pageSize.value;
  data.roleNo = form.value.roleNo;
  if (data.menuNos.length == 0) {
    isLoading.value = false;
    return ElMessage.error("请选择菜单");
  }
  getSaveRole(data).then((res) => {
    if (res.success) {
      isLoading.value = false;
      for (let i in form.value) {
        form.value[i] = "";
      }
      getRolesListMethod();
      is_checked.value = false;
      selectedKeys.value = [];
      showVisible.value = false;
      if (route.query.roleNo) {
        history.back();
      }
    } else {
      isLoading.value = false;
      if (res.errorCode == "1000007") {
        ElMessage.error("角色标题重复");
      } else {
        ElMessage.error(res.message);
      }
    }
  });
};

//新增角色提交
const submit = () => {
  isLoading.value = true;
  if (!form.value.appNo) {
    isLoading.value = false;
    return ElMessage.error("请选择服务");
  }
  if (isRiskCheck.value) {
    if (!form.value.roleEname) {
      isLoading.value = false;
      return ElMessage.error("角色英文名称不能为空");
    }
  }
  if (!form.value.roleName) {
    isLoading.value = false;
    return ElMessage.error("角色不能为空");
  }
  let arr = elTreeRef.value ? elTreeRef.value.getCheckedKeys() : [];
  let half = elTreeRef.value ? elTreeRef.value.getHalfCheckedKeys() : [];
  let data = {};
  data.roleName = form.value.roleName;
  data.roleEname = form.value.roleEname;
  data.appName = getAppname(form.value.appNo);
  data.appNo = form.value.appNo;
  data.dataScope = form.value.dataScope;
  data.level = form.value.level;
  data.remark = form.value.remark;
  data.menuNos = [...arr, ...half];
  // data.validFlag = form.value.validFlag
  data.roleNo = "";
  if (data.menuNos.length == 0) {
    isLoading.value = false;
    return ElMessage.error("请选择菜单");
  }
  addRole(data).then((res) => {
    if (res.success) {
      for (let i in form.value) {
        form.value[i] = "";
      }
      pageObj.value.current = 1;
      getRolesListMethod();
      showVisible.value = false;
      isLoading.value = false;
    } else {
      isLoading.value = false;
      if (res.errorCode == "1000007") {
        ElMessage.error("角色标题重复");
      } else {
        ElMessage.error(res.message);
      }
    }
  });
};

//编辑角色
const edit = (row) => {
  checkedCities.value = [];
  getAppListMethod();
  roleFindRoleEnamesMethod();
  row = JSON.stringify(row);
  form.value = JSON.parse(row);
  form.value.appNo = JSON.parse(row).appNo;
  showVisible.value = true;
  show.value = true;
  title.value = "编辑角色";
  setTimeout(() => {
    watchAppNoChange(form.value.appNo, form.value.roleNoCrypto);
  }, 500);
  setTimeout(() => {
    is_checked.value = true;
    getRoleDetail(form.value.roleNo).then((res) => {
      if (res.success) {
        //  checkMenuNo.value=res.result.menuNos
        nextTick(() => {
          checkMenuNo.value = res.result.menuNos;
          if (elTreeRef.value) {
            elTreeRef.value.setCheckedKeys(checkMenuNo.value);
          }
          is_checked.value = false;
        });
      } else {
        ElMessage.error(res.message);
      }
    });
  }, 600);
};

//重置
const reset = () => {
  for (let i in formSearch.value) {
    formSearch.value[i] = "";
  }
  pageObj.value.current = 1;
  pageObj.value.pageSize = 10;
  getRolesListMethod();
  searchOption.value = [];
};

//监控的代码
const jobManage = (obj) => {
  // 这些 refs 需要在模板中定义
  // if (jobRef.value) {
  //   jobRef.value.tableData = [];
  //   jobRef.value.initSelectData = [];
  //   jobRef.value.form = obj;
  //   jobRef.value.form.appPosCode = "";
  //   jobRef.value.showVisible = true;
  //   jobRef.value.getJobList();
  //   jobRef.value.getSelectedRolesList();
  //   if (jobRef.value.$refs["table"]) {
  //     jobRef.value.$refs["table"].scrollTop = 0;
  //     jobRef.value.selectAll();
  //   }
  // }
};

//根据角色获取人
const getMemberByRole = (obj) => {
  // if (roleRef.value) {
  //   roleRef.value.form = obj;
  //   roleRef.value.operName = "";
  //   roleRef.value.roleNo = obj.roleNo;
  //   roleRef.value.roleNoCrypto = obj.roleNoCrypto;
  //   roleRef.value.showVisible = true;
  //   roleRef.value.findOperByRoleNo();
  // }
};

const checkChange = () => {
  if (title.value == "编辑角色") {
    is_checked.value = true;
  } else {
    is_checked.value = false;
  }
};

//埋点统计
const buryPointMethod = () => {
  setTimeout(() => {
    buryPoint({
      menuId: getMenuRouterId(),
      menuName: "角色管理",
      operNo: globleOperNo.value,
      path: route.path,
    }).then((res) => {});
  }, 1500);
};


// 确认再次执行
const confirmAgain = (method, ...args) => {
  method(...args);
};

// 挂载时执行
onMounted(() => {
  //获取角色列表
  setMenuId();
  getRolesListMethod();
  //埋点统计
  buryPointMethod();
  loadAll();
});
</script>

<style>
.role-list-tree {
  /*height: 700px;  !* 固定高度 *!*/
  width: 100%;
  max-height: calc(70vh - 17rem);
  overflow-x: hidden;
  overflow-y: auto; /* 添加滚动条 */
}
.cssshift {
  transform: translateY(40px);
}
.mbt-2 {
  margin-bottom: 2px !important;
}
.inputClass30p {
  width: 250px !important;
  padding-top: 6px;
}
.head-container > span {
  font-size: 14px;
}
.f20 {
  font-size: 25px !important;
  color: #67c23a;
  float: right;
  margin-top: 3px;
  margin-left: 10px;
}
.is-leaf.el-tree-node__expand-icon {
  opacity: 0;
}
.pointer {
  cursor: pointer;
}
</style>
