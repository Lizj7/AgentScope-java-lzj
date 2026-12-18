export default
  `data() {
      return {
          // 完整匹配路径的保存变量
          fullPath: '',
          formValidateObj: {},
          id: ''
      };
  },
  methods:{
      async toQuery(to) {
          // 获取路由信息，路由的完整路径及传参数据
          let {
              fullPath,
              query: { projId, type }
          } = to;
          // 判断新路由信息和保存的路由信息是否相同
          // 相同则不刷新页面，不同则根据新传参重新刷新页面
          if (this.fullPath !== fullPath) {
              this.fullPath = fullPath;
              // 后续的处理逻辑
              this.id = id || '';
              this.formValidateObj = {
                  'type': type || ''
              };
              this.handleSubmit();
          }
      }
  },
  // 路由进入前的声明周期，在此钩子中对路由传参进行获取及处理
  beforeRouteEnter(to, from, next) {
      next(vm => {
          vm.toQuery(to);
      });
  }`
