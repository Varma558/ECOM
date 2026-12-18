import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import API, { registerAuthHandlers } from "../axios";

const AuthContext = createContext({
  token: null,
  user: null,
  isAuthenticated: false,
  isAdmin: false,
  forbiddenMessage: "",
  clearForbiddenMessage: () => {},
  login: async () => {},
  register: async () => {},
  logout: () => {},
});

function decodeJwtPayload(token) {
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    const base64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), "=");
    return JSON.parse(atob(padded));
  } catch {
    return null;
  }
}

function isTokenExpired(payload) {
  if (!payload || typeof payload.exp !== "number") {
    return true;
  }
  return payload.exp * 1000 <= Date.now();
}

function loadInitialAuthState() {
  const storedToken = localStorage.getItem("token");
  if (!storedToken) {
    localStorage.removeItem("user");
    return { token: null, user: null };
  }

  const payload = decodeJwtPayload(storedToken);
  if (isTokenExpired(payload)) {
    localStorage.removeItem("token");
    localStorage.removeItem("user");
    return { token: null, user: null };
  }

  let storedUser = null;
  try {
    const rawUser = localStorage.getItem("user");
    storedUser = rawUser ? JSON.parse(rawUser) : null;
  } catch {
    storedUser = null;
  }

  if (!storedUser && payload.sub) {
    storedUser = {
      email: payload.sub,
      role: payload.role || "USER",
    };
  }

  return { token: storedToken, user: storedUser };
}

export const AuthProvider = ({ children }) => {
  const initial = loadInitialAuthState();
  const [token, setToken] = useState(initial.token);
  const [user, setUser] = useState(initial.user);
  const [forbiddenMessage, setForbiddenMessage] = useState("");
  const navigate = useNavigate();

  const clearAuthStorage = useCallback(() => {
    localStorage.removeItem("token");
    localStorage.removeItem("user");
    setToken(null);
    setUser(null);
  }, []);

  const logout = useCallback(() => {
    clearAuthStorage();
    setForbiddenMessage("");
  }, [clearAuthStorage]);

  const clearForbiddenMessage = useCallback(() => {
    setForbiddenMessage("");
  }, []);

  useEffect(() => {
    return registerAuthHandlers({
      onUnauthorized: () => {
        clearAuthStorage();
        navigate("/login", { replace: true });
      },
      onForbidden: (msg) => {
        setForbiddenMessage(msg || "Not allowed");
      },
    });
  }, [clearAuthStorage, navigate]);

  const saveAuth = useCallback((authData) => {
    localStorage.setItem("token", authData.token);
    localStorage.setItem("user", JSON.stringify(authData.user));
    setToken(authData.token);
    setUser(authData.user);
    setForbiddenMessage("");
    return authData;
  }, []);

  const login = useCallback(
    async (email, password) => {
      const response = await API.post("/auth/login", { email, password });
      return saveAuth(response.data);
    },
    [saveAuth]
  );

  const register = useCallback(
    async (email, password) => {
      const response = await API.post("/auth/register", { email, password });
      return saveAuth(response.data);
    },
    [saveAuth]
  );

  const isAuthenticated = Boolean(token && user);
  const isAdmin = user?.role === "ADMIN";

  return (
    <AuthContext.Provider
      value={{
        token,
        user,
        isAuthenticated,
        isAdmin,
        forbiddenMessage,
        clearForbiddenMessage,
        login,
        register,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => useContext(AuthContext);

export default AuthContext;
