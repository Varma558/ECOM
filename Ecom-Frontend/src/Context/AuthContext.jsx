import { createContext, useCallback, useContext, useEffect, useState } from "react";
import API, { registerAuthHandlers } from "../axios";
import {
  getKeycloak,
  hasSyncedToken,
  initKeycloakOnce,
  markTokenSynced,
} from "../keycloak";

const AuthContext = createContext({
  user: null,
  roles: [],
  isAuthenticated: false,
  isAdmin: false,
  authLoading: false,
  forbiddenMessage: "",
  sessionProblemMessage: "",
  clearForbiddenMessage: () => {},
  login: () => {},
  logout: () => {},
});

function buildUserFromState(keycloak, profile) {
  const parsed = keycloak?.tokenParsed || {};
  const displayName =
    profile?.displayName ||
    parsed.name ||
    parsed.preferred_username ||
    parsed.email ||
    "Account";
  const email = profile?.email || parsed.email || "";
  return {
    id: profile?.id ?? null,
    sub: profile?.sub || parsed.sub || "",
    email,
    displayName,
  };
}

export const AuthProvider = ({ children }) => {
  const [authLoading, setAuthLoading] = useState(true);
  const [authenticated, setAuthenticated] = useState(false);
  const [profile, setProfile] = useState(null);
  const [forbiddenMessage, setForbiddenMessage] = useState("");
  const [sessionProblemMessage, setSessionProblemMessage] = useState("");

  useEffect(() => {
    return registerAuthHandlers({
      onForbidden: (msg) => {
        setForbiddenMessage(msg || "Not allowed");
      },
      onSessionProblem: (msg) => {
        setSessionProblemMessage(msg || "Session problem, please log in again");
      },
    });
  }, []);

  useEffect(() => {
    let active = true;

    initKeycloakOnce()
      .then((initAuth) => {
        if (!active) return;
        const keycloak = getKeycloak();
        const isAuthed = Boolean(keycloak.authenticated || initAuth);
        setAuthenticated(isAuthed);
        setAuthLoading(false);

        if (isAuthed && keycloak.token && !hasSyncedToken(keycloak.token)) {
          markTokenSynced(keycloak.token);
          API.get("/me")
            .then((response) => {
              if (active) {
                setProfile(response.data);
              }
            })
            .catch(() => {
              // Keep browsing cleanly with token claims if /api/me fails
            });
        }
      })
      .catch(() => {
        if (active) {
          setAuthenticated(false);
          setAuthLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  const login = useCallback((redirectPath) => {
    const keycloak = getKeycloak();
    setSessionProblemMessage("");
    const redirectUri = redirectPath
      ? redirectPath.startsWith("http")
        ? redirectPath
        : `${window.location.origin}${redirectPath}`
      : `${window.location.origin}${window.location.pathname}${window.location.search}`;
    return keycloak.login({ redirectUri });
  }, []);

  const logout = useCallback(() => {
    const keycloak = getKeycloak();
    setForbiddenMessage("");
    setSessionProblemMessage("");
    return keycloak.logout({
      redirectUri: `${window.location.origin}/`,
    });
  }, []);

  const clearForbiddenMessage = useCallback(() => {
    setForbiddenMessage("");
  }, []);

  const keycloak = getKeycloak();
  const rawRoles = keycloak?.tokenParsed?.realm_access?.roles;
  const roles = authenticated && Array.isArray(rawRoles) ? rawRoles : [];
  const isAdmin = roles.includes("ADMIN");
  const user = authenticated ? buildUserFromState(keycloak, profile) : null;

  return (
    <AuthContext.Provider
      value={{
        user,
        roles,
        isAuthenticated: authenticated,
        isAdmin,
        authLoading,
        forbiddenMessage,
        sessionProblemMessage,
        clearForbiddenMessage,
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => useContext(AuthContext);
