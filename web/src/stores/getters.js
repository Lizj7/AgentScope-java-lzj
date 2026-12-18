const getters = {
    token: state => state.user.token,
    fullscreen: state => state.app.fullscreen,
    noshadow: state => state.app.noshadow,
    tagNavList: state => state.app.tagNavList,
    cacheList: state => state.app.cacheList,
    exclude: state => state.app.exclude,
    theme: state => state.app.theme,
    navMode: state => state.app.navMode,
    firstMenuId: state => state.app.firstMenuId,
    role: state => state.user.role,
    userInfo: state => state.user.userInfo,
    menus: state => state.app.menus,
    menuCollection: state => state.app.menuCollection,
    activeTag: state => state.app.activeTag
};
export default getters;
