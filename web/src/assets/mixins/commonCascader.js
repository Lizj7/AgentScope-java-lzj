import { getActivePinia } from "pinia";
import {
  getSingleCascadeSelect,
  getMultipleCascadeSelect,
} from "@/apis/common";

export function useCommonCascader() {
  // 延后初始化store以支持在组件外使用
  const getUserStore = () => {
    try {
      const pinia = getActivePinia();
      if (!pinia) {
        throw new Error("Pinia未初始化");
      }
      return pinia._s.get("user");
    } catch (error) {
      console.error("获取userStore失败:", error);
      throw error;
    }
  };

  const getCascaderCommon = async (
    node,
    resolve,
    commonList = [],
    el,
    isSingleType,
    baseURL,
    disabledFun,
  ) => {
    if (!commonList.length) {
      return;
    }

    if (node.data?.childrenExist === false) {
      el?.computePresentContent();
      resolve([]);
      return;
    }

    const userStore = getUserStore();
    const appName = userStore?.appName || "";

    const list = isSingleType
      ? {
          topSort: commonList[0],
          fatherSort: node.data?.sortNo || "",
          appName,
        }
      : {
          topSort: commonList[node.level] || "",
          fatherSort: node.data?.sortNo || "",
          topDesc: commonList[node.level + 1] || "",
          appName,
        };

    const searchFunction = isSingleType
      ? getSingleCascadeSelect
      : getMultipleCascadeSelect;

    try {
      const res = await searchFunction(list, baseURL);
      resolve(
        (res || []).map((item) => ({
          leaf: !item.childrenExist,
          ...(disabledFun?.(item) ?? item),
        })),
      );
      el?.computePresentContent();
    } catch (err) {
      console.error("获取级联数据失败:", err);
      resolve([]);
    }
  };

  return { getCascaderCommon };
}

// 兼容旧的mixin导出方式
const mixin = {
  methods: {
    getCascaderCommon(...args) {
      const { getCascaderCommon } = useCommonCascader();
      return getCascaderCommon(...args);
    },
  },
};

export default mixin;
