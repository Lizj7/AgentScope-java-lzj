import Cookies from "js-cookie";

export const TOKEN_KEY = "token";

export const setToken = (token) => {
  Cookies.set(TOKEN_KEY, token);
  localStorage.setItem(TOKEN_KEY, token);
};

export const getToken = () => {
  const token = Cookies.get(TOKEN_KEY) || localStorage.getItem(TOKEN_KEY);
  if (token) {
    return token;
  }
  return false;
};

export const removeToken = () => {
  Cookies.remove(TOKEN_KEY);
  localStorage.removeItem(TOKEN_KEY);
};

export const setSessionId = (sessionid) => {
  Cookies.set("JSESSIONID", sessionid);
  localStorage.setItem("JSESSIONID", sessionid);
};

export const hasPermission = (role, route) => {
  const meta = route.meta;
  if (meta && meta.roles) {
    return meta.roles.includes(role);
  }
  return true;
};

export const setMenuRouterId = (id) => {
  Cookies.set('id', id, 1)
}

export const getMenuRouterId = () => {
  const id = Cookies.get('id')
  if (id) {
    return id
  }
  return false
}