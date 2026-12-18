import { defineStore, storeToRefs } from "pinia";
import Apis from "apis";

const { addUser } = Apis;

/**
 * 以下是定义一个名为demo的状态机示例
 * pinia下store分为state、getters、actions三要素
 */
const useDemoStore = defineStore("demo", {
  /**
   * 内部状态定义
   */
  state: () => ({
    name: "紫陌",
    age: 18,
  }),
  /**
   * 计算属性定义
   */
  getters: {
    greeting(state) {
      const { name, age } = state;
      return `您好！${name},您今年${age}岁。`;
    },
  },
  /**
   * 方法定义
   */
  actions: {
    async addUserInfo(payload) {
      // 改变状态直接给属性赋值即可
      this.name = "张三";
      this.age = 21;
      /**
       * 建议将调用接口动作放在store进行
       * vue文件负责页面渲染即可
       */
      // 暂无实际接口或mock数据  先行注释
      await addUser(payload);
    },
  },
});

/**
 * 进一步封装并导出
 * 调用处直接使用即可
 * 页面使用actions导出DemoStore即可
 */
export const DemoStore = useDemoStore();

/**
 * 进一步封装并导出
 * 调用处直接使用即可
 * 页面使用state、getters导入DemoStoreState即可
 */
export const DemoStoreState = storeToRefs(DemoStore);

export default useDemoStore;
