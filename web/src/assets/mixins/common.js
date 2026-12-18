import { ref, onMounted } from "vue";
import { getSelectMap, getTreeByTopSort } from "@/apis/common";
import merge from "lodash/merge";
import Apis from "apis";

const { getSelectLists } = Apis;

export default function useCommon(initialParams = {}) {
  const commonParams = ref(initialParams.commonParams || {});
  const commonParamsList = ref(initialParams.commonParamsList || []);
  const commonTreeList = ref(initialParams.commonTreeList || []);

  // 获取公共参数
  const getKidsCommon = async () => {
    const arr = commonParamsList.value || [];

    if (!arr.length) {
      return;
    }

    try {
      await Promise.all(
        arr.map(async (i) => {
          const res = await getSelectLists({ topSorts: i });
          commonParams.value = merge({}, commonParams.value, res || {});
        }),
      );
    } catch (err) {
      console.error(err);
    }
  };

  // 获取级联同步公共参数
  const getTreeCommon = async () => {
    const arr = commonTreeList.value || [];
    if (!arr.length) {
      return;
    }

    await Promise.all(
      arr.map(async (item) => {
        const { cacheName, topSort, selectKey } = item;
        try {
          const res = await getTreeByTopSort({ cacheName, topSort });
          commonParams.value = merge({}, commonParams.value, {
            [selectKey]: res || [],
          });
        } catch (err) {
          console.error(err);
        }
      }),
    );
  };

  onMounted(() => {
    getKidsCommon();
    getTreeCommon();
  });

  return {
    commonParams,
    commonParamsList,
    commonTreeList,
    getKidsCommon,
    getTreeCommon,
  };
}
