import Keycloak from "keycloak-js";

let keycloakInstance = null;
let initPromise = null;

export function getKeycloak() {
  if (!keycloakInstance) {
    keycloakInstance = new Keycloak({
      url: import.meta.env.VITE_KEYCLOAK_URL || "http://localhost:8081",
      realm: import.meta.env.VITE_KEYCLOAK_REALM || "ecom",
      clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID || "ecom-frontend",
    });
  }
  return keycloakInstance;
}

export function initKeycloakOnce() {
  if (!initPromise) {
    const keycloak = getKeycloak();
    initPromise = keycloak.init({
      onLoad: "check-sso",
      pkceMethod: "S256",
      checkLoginIframe: false,
      silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
      silentCheckSsoFallback: true,
    });
  }
  return initPromise;
}

const syncedTokens = new Set();

export function hasSyncedToken(token) {
  return Boolean(token && syncedTokens.has(token));
}

export function markTokenSynced(token) {
  if (token) {
    syncedTokens.add(token);
  }
}

export function __resetKeycloakForTests() {
  keycloakInstance = null;
  initPromise = null;
  syncedTokens.clear();
}
