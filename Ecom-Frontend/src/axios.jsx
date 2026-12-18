import axios from "axios";

const API = axios.create({
  baseURL: "http://localhost:8080/api",
});

let authHandlers = {
  onUnauthorized: null,
  onForbidden: null,
};

export function registerAuthHandlers(handlers) {
  authHandlers = handlers;
  return () => {
    authHandlers = { onUnauthorized: null, onForbidden: null };
  };
}

API.interceptors.request.use((config) => {
  const token = localStorage.getItem("token");
  if (token) {
    config.headers = config.headers || {};
    if (typeof config.headers.set === "function") {
      config.headers.set("Authorization", `Bearer ${token}`);
    } else {
      config.headers.Authorization = `Bearer ${token}`;
    }
  }
  return config;
});

API.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status;
    const url = error?.config?.url || "";
    const isAuthAttempt =
      url.endsWith("/auth/login") || url.endsWith("/auth/register");

    if (status === 401 && !isAuthAttempt) {
      localStorage.removeItem("token");
      localStorage.removeItem("user");
      if (typeof authHandlers.onUnauthorized === "function") {
        authHandlers.onUnauthorized();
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
