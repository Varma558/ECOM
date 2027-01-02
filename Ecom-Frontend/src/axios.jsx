import axios from "axios";
import { getKeycloak } from "./keycloak";

const API = axios.create({
  baseURL: "http://localhost:8080/api",
});

export function buildProductImageUrl(productId, version) {
  const baseUrl = (API.defaults.baseURL || "").replace(/\/$/, "");
  const base = `${baseUrl}/product/${productId}/image`;
  return version ? `${base}?v=${version}` : base;
}

let authHandlers = {
  onForbidden: null,
  onSessionProblem: null,
};

export function registerAuthHandlers(handlers) {
  authHandlers = handlers;
  return () => {
    authHandlers = { onForbidden: null, onSessionProblem: null };
  };
}

API.interceptors.request.use(async (config) => {
  const keycloak = getKeycloak();
  if (!keycloak?.authenticated) {
    return config;
  }

  let refreshed = false;
  try {
    refreshed = Boolean(await keycloak.updateToken(30));
  } catch {
    const redirectUri = `${window.location.origin}${window.location.pathname}${window.location.search}`;
    keycloak.login({ redirectUri });
    return Promise.reject(new axios.Cancel("Session refresh failed"));
  }

  config._tokenJustRefreshed = refreshed;

  if (keycloak.token) {
    config.headers = config.headers || {};
    if (typeof config.headers.set === "function") {
      config.headers.set("Authorization", `Bearer ${keycloak.token}`);
    } else {
      config.headers.Authorization = `Bearer ${keycloak.token}`;
    }
  }
  return config;
});

API.interceptors.response.use(
  (response) => response,
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error);
    }

    const status = error?.response?.status;
    const keycloak = getKeycloak();

    if (status === 401) {
      if (error?.config?._tokenJustRefreshed) {
        if (typeof authHandlers.onSessionProblem === "function") {
          authHandlers.onSessionProblem(
            "Session problem, please log in again"
          );
        }
      } else if (keycloak) {
        const redirectUri = `${window.location.origin}${window.location.pathname}${window.location.search}`;
        keycloak.login({ redirectUri });
      }
    } else if (status === 403) {
      if (typeof authHandlers.onForbidden === "function") {
        authHandlers.onForbidden("Not allowed");
      }
    }

    return Promise.reject(error);
  }
);

export default API;
