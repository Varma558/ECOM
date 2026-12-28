ALTER TABLE users
    ADD COLUMN keycloak_id VARCHAR(255) NULL,
    ADD COLUMN display_name VARCHAR(255) NULL,
    MODIFY COLUMN email VARCHAR(255) NULL,
    DROP COLUMN password_hash,
    DROP COLUMN role,
    ADD CONSTRAINT uk_users_keycloak_id UNIQUE (keycloak_id);
