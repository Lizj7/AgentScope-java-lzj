import { getMenuId } from '@/apis/system/menu'
import { setMenuRouterId } from '@/utils/auth'
import { useRoute } from "vue-router";


export const setMenuId = () => {
  const route = useRoute();
  const params = {}
  params.path = route.path
  params.appName = "micro-risk-auth"
  getMenuId(params).then(res => {
    if (res.success) {
      if (res.result) {
        localStorage.setItem('id', res.result.menuId)
        setMenuRouterId(res.result.menuId)
      }
    }
  })
};