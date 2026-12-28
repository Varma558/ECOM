-- One-time setup for the dedicated Keycloak database on the existing MySQL server.
-- Replace REPLACE_WITH_KEYCLOAK_DB_PASSWORD at runtime before executing (never commit real passwords).

CREATE DATABASE IF NOT EXISTS keycloak
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'keycloak'@'%'
  IDENTIFIED BY 'REPLACE_WITH_KEYCLOAK_DB_PASSWORD';

GRANT ALL PRIVILEGES ON keycloak.* TO 'keycloak'@'%';
FLUSH PRIVILEGES;
