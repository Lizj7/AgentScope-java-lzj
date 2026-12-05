<template>
  <div class="Wrap">
    <div class="editRoleBox">
      <div class="allRoleBox">
        <div class="allRoleTitle">所有菜单</div>
        <div class="transferSearchInput">
          <HzInput
            v-model="transferOperIds"
            suffix-icon="hzicon-search"
            placeholder="请输入操作员号或操作员姓名"
          />
        </div>
        <div class="allRoleContent">
          <div class="allRoleList">
            <HzTree
              ref="ruleTree"
              :data="menuData"
              :props="defaultMenuProps"
              node-key="id"
              show-checkbox
              :checked-keys="treeSelecteds"
              :filter-node-method="filterNode"
              @check-change="handleMenuCheckChange"
            />
          </div>
        </div>
        <div class="footerBtn">
          <HzButton type="primary" @click="handleAddSelect">
            添加选中
          </HzButton>
        </div>
      </div>

      <div class="midIcon" @click="handleAddSelect">
        <i class="hzicon-arrow-right" />
      </div>

      <div class="checkedRoleBox">
        <div class="checkedRoleTitle">已选用菜单</div>
        <div class="transferSearchInput">
          <HzInput
            v-model="selectTransferOperIds"
            suffix-icon="hzicon-search"
            placeholder="请输入操作员号或操作员姓名"
          />
        </div>
        <div class="allRoleContent">
          <div class="allRoleList">
            <HzTree
              ref="ruleTree2"
              :data="selectMenuData"
              :props="defaultMenuProps"
              default-expand-all
              node-key="id"
              show-checkbox
              @check-change="handleMenuSelectedCheckChange"
            />
          </div>
        </div>
        <div class="footerBtn">
          <HzButton type="default" @click="handleSelectCancel">
            移除选中
          </HzButton>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, nextTick, onMounted } from "vue";
defineOptions({
  name: "HzTransferTree",
});
const props = defineProps({
  treeData: {
    type: Array,
    required: true,
  },
  visible: {
    type: Boolean,
    required: true,
  },
});
const menuData = ref(props.treeData);
const defaultMenuProps = {
  children: "children",
  label: "name",
  isLeaf(data) {
    return !data.children;
  },
};
const selectTransferOperIds = ref("");
const transferOperIds = ref("");
const originSelectMenuList = ref(props.treeData);
const selectMenuData = ref([]);
const treeSelecteds = ref([]);
const ids = ref([]);
const selectCheckedIds = ref([]);
const resultSelectMenusIds = ref([]);
const ruleTree = ref(null);
const ruleTree2 = ref(null);

const emit = defineEmits(["CheckedIds"]);

const handleFormulateData = (arr) => {
  //格式化数据
  return arr.map((item) => {
    item.key = item.id;
    item.label = item.name;
    if (item.children && item.children.length > 0) {
      handleFormulateData(item.children);
    }
    return item;
  });
};

const familyTree = (arr1, id) => {
  //根据id找到所有的父
  let temp = [];
  const forFn = function (arr, id1) {
    for (let i = 0; i < arr.length; i++) {
      let item = arr[i];
      if (item.id === id1) {
        temp.push(item);
        forFn(arr1, item.parentMenuId);
        break;
      } else if (item.id !== id1 && item.children && item.children.length > 0) {
        forFn(item.children, id1);
      }
    }
  };
  forFn(arr1, id);
  return temp;
};

const handleGetAllTreeIds = (data, resultIds) => {
  //data 为treedata，resultIds为结果数组
  data.forEach((item) => {
    resultIds.push(item.id);
    if (item.children && item.children.length > 0) {
      handleGetAllTreeIds(item.children, resultIds);
    }
  });
  return resultIds;
};

const handleFilterTree = (data, ids, res) => {
  //data:tree数据, ids：选中的id集合,res:根据选中的id集合返回相对于的树型结构数据
  if (!data.length) {
    return [];
  }
  for (let item of data) {
    if (!ids.includes(item.id)) {
      continue;
    }
    let node = { ...item, children: [] };
    res.push(node);
    if (item.children && item.children.length > 0) {
      handleFilterTree(item.children, ids, node.children);
    }
  }
  return res;
};

const handleMenuSelectedCheckChange = (data, checked) => {
  selectCheckedIds.value = [];
  let checkedNodes = ruleTree2.value.getCheckedNodes(true);
  let checkedIds = checkedNodes.map((item) => item.id);
  selectCheckedIds.value = checkedIds;
  if (checked === true) {
    treeSelecteds.value.push(data.id);
  } else {
    treeSelecteds.value = treeSelecteds.value.filter((x) => x !== data.id);
  }
};

const handleSelectCancel = () => {
  treeSelecteds.value.forEach((item) => {
    ruleTree2.value.remove(item);
    ruleTree2.value.setCheckedKeys([]);
    treeSelecteds.value = treeSelecteds.value.filter((x) => x !== item);
  });
  selectCheckedIds.value.forEach((item) => {
    ruleTree.value.setChecked(item, false);
  });
  resultSelectMenusIds.value = [];
  handleGetAllTreeIds(selectMenuData.value, resultSelectMenusIds.value);
  emit("CheckedIds", resultSelectMenusIds.value);
};

const handleMenuCheckChange = () => {
  let checkedNodes = ruleTree.value.getCheckedNodes(true);
  let checkedIds = checkedNodes.map((item) => item.id);
  let ss = [];
  checkedIds.forEach((item) => {
    //根据选中的id 查找id的所有上级
    familyTree(originSelectMenuList.value, item).forEach((list) => {
      ss.push(list.id);
    });
  });
  let newSs = new Set(ss); //去掉重复的父级id
  ids.value = Array.from(newSs);
};

const filterNode = (value, data) => {
  if (!value) {
    return true;
  }
  return data.label.indexOf(value) !== -1 || data.id.indexOf(value) !== -1;
};

onMounted(() => {
  if (props.treeData.length !== 0) {
    handleFormulateData(menuData.value);
    handleFormulateData(originSelectMenuList.value);
  }
});
</script>

<style scoped lang="scss">
.Wrap {
  .editRoleBox {
    display: flex;
    height: 500px;
    //justify-content:center;
    .allRoleBox {
      width: 300px;
      border: 1px solid #ccc;
      border-radius: 3px;
      height: 100%;
      position: relative;
      z-index: 99;

      .footerBtn {
        background: #fff;
        text-align: center;
        line-height: 44px;
        width: 300px;
        height: 44px;
        border-top: 1px solid #ccc;
        position: absolute;
        left: 0;
        bottom: 0;
        z-index: 100;
      }
      .allRoleTitle {
        background: #ffffff;
        border-bottom: 1px solid #ccc;
        padding: 9px 26px;
        font-size: 14px;
        color: #000000;
        line-height: 22px;
      }
      .allRoleContent {
        height: calc(100% - 95px);
        .allRoleSearchBar {
          height: 32px;
          border-bottom: 1px solid #ccc;
          display: flex;
          justify-content: space-between;
          align-items: center;
          input {
            height: 100%;
            border: none;
            outline: none;
            text-indent: 26px;
          }
          i {
            width: 16px;
            height: 16px;
            font-size: 16px;
            margin-right: 26px;
          }
        }
        .allRoleList {
          height: calc(100% - 32px);
          overflow: auto;
        }
      }
    }
    .midIcon {
      width: 20px;
      line-height: 500px;
      text-align: center;
      height: 500px;
      cursor: pointer;
      vertical-align: middle;
      margin: 0 10px;
      .hzicon-arrow-right::before {
        font-size: 18px;
      }
    }
    .checkedRoleBox {
      width: 300px;
      border-radius: 3px;
      border: 1px solid #ccc;
      height: 100%;
      position: relative;
      .footerBtn {
        text-align: center;
        line-height: 44px;
        width: 300px;
        height: 44px;
        border-top: 1px solid #ccc;
        position: absolute;
        left: 0;
        bottom: 0;
      }
      .checkedRoleTitle {
        background: #ffffff;
        border-bottom: 1px solid #ccc;
        padding: 9px 26px;
        font-size: 14px;
        color: #000000;
        line-height: 22px;
      }
      .allRoleContent {
        height: calc(100% - 95px);
        .allRoleSearchBar {
          height: 32px;
          border-bottom: 1px solid #ccc;
          display: flex;
          justify-content: space-between;
          align-items: center;
          input {
            height: 100%;
            border: none;
            outline: none;
            text-indent: 26px;
          }
          i {
            width: 16px;
            height: 16px;
            font-size: 16px;
            margin-right: 26px;
          }
        }
        .allRoleList {
          height: calc(100% - 32px);
          overflow: auto;
        }
      }
      .checkedRoleContent {
        height: calc(100% - 91px);
        padding: 9px 24px 0;
        box-sizing: border-box;
        overflow: auto;
        .checkedItem {
          width: 100%;
          height: 40px;
          background: rgba(0, 0, 0, 0.04);
          display: flex;
          justify-content: space-between;
          align-items: center;
          padding: 0 14px 0 38px;
          box-sizing: border-box;
          margin-bottom: 8px;
          > i {
            cursor: pointer;
          }
        }
      }
    }
  }
}
.transferSearchInput {
  padding: 5px;
}

.el-tree {
  .el-tree-node__expand-icon.expanded {
    &:before {
      content: "\e6d8";
      color: #1f2b44;
      transform: scale(0.83);
    }
  }
  .el-tree-node__content .el-tree-node__expand-icon.expanded {
    transform: rotate(0deg);
    &:before {
      content: "\e6d8";
      color: #1f2b44;
      transform: scale(0.83);
    }
  }
  .el-icon-caret-right {
    margin: -1.8px 4px 0 4px;
    border: 1px solid #ddddef;
    width: 16px;
    height: 16px;
    box-sizing: border-box;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border-radius: 50%;
    &:before {
      content: "\e6d9";
      color: #1f2b44;
      transform: scale(0.83);
    }
  }
  .el-tree-node__expand-icon.is-leaf {
    font-size: 0;
    border: none;
    width: 0;
    height: 0;
  }
}
</style>
