# ECOM — Full-Stack E-Commerce Application

A full-stack e-commerce web application built with **Spring Boot** (Java 21, Spring Security 7 OAuth2 Resource Server, Spring Data JPA, Flyway, MySQL 8), **Keycloak** (OIDC Identity Provider with Authorization Code + PKCE), and **React** (Vite, React Router v6, `keycloak-js`, Axios, Bootstrap 5).

---

## Architecture Overview

1. **React Frontend (`Ecom-Frontend`, port `5173`):**
   - Handles public catalog browsing, search, and shopping cart state (`localStorage` for `cart` and `theme` only).
   - Uses `keycloak-js` (`onLoad: "check-sso"`, PKCE `S256`, `silent-check-sso.html` with fallback) to authenticate users on Keycloak's hosted login/registration UI.
   - Keeps access and refresh tokens **strictly in memory** (never in `localStorage` or `sessionStorage`), silently refreshes access tokens before API calls, and attaches `Authorization: Bearer <token>` via a shared Axios client (`src/axios.jsx`).
2. **Keycloak Identity Provider (`ecom-keycloak`, port `8081`):**
   - Owns all user accounts, passwords, registration, brute-force protection, and RS256 token issuance for realm **`ecom`** (roles: `USER`, `ADMIN`).
   - Persists its data in a dedicated **`keycloak`** database inside the MySQL container using its own restricted `keycloak` database user.
3. **Spring Boot Backend (`Ecom-Backend`, port `8080`):**
   - Pure stateless **OAuth2 Resource Server**: validates incoming RS256 JWT signatures, expiry, and exact issuer against Keycloak's OIDC `issuer-uri` (`/.well-known/openid-configuration`), and maps exact `realm_access.roles` (`ADMIN`, `USER`) to Spring `ROLE_*` authorities.
   - Syncs minimal local user profile rows (`id`, `keycloak_id`, `email`, `display_name`) on `GET /api/me` without storing passwords or roles.
4. **MySQL 8 Database (`springboot-mysql`, host port `3307` -> container `3306`):**
   - Hosts two separate databases on the persistent `mysql_data` volume:
     - **`Ecom`**: application schema managed by Flyway (`V1`–`V5`) and validated by Hibernate (`ddl-auto=validate`).
     - **`keycloak`**: identity provider schema managed exclusively by Keycloak.

---

## Tech Stack

### Backend (`Ecom-Backend`)
- **Java 21** & **Spring Boot 4.2.0**
- **Spring Security 7** & **OAuth2 Resource Server** (RS256 JWT validation via `issuer-uri`)
- **Spring WebMVC** & **Bean Validation** (`jakarta.validation`)
- **Spring Data JPA / Hibernate** (`ddl-auto=validate`)
- **MySQL 8.0** (`mysql-connector-j`) & **Flyway** (`V1`–`V5`)
- **Keycloak 26.8.4** (`quay.io/keycloak/keycloak:26.8.4`) via Docker Compose
- **JUnit 5**, **MockMvc**, **Testcontainers** (`mysql:8.0`), & **`testcontainers-keycloak`** (`4.4.1`)

### Frontend (`Ecom-Frontend`)
- **React 18** & **Vite 5**
- **`keycloak-js`** (`26.2.5`, Authorization Code + PKCE `S256`)
- **React Router DOM v6** & **Axios** (`src/axios.jsx`)
- **Bootstrap 5**, **React-Bootstrap**, & **Bootstrap Icons**
- **Vitest** & **React Testing Library**

---

## Project Structure

```text
ECOM/
├── .gitignore
├── PRODUCT.md
├── DESIGN.md
├── README.md
├── Ecom-Backend/
│   ├── .env.example
│   ├── docker-compose.yml
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   ├── keycloak/
│   │   ├── ecom-realm.json
│   │   └── init-keycloak-db.sql
│   └── src/
│       ├── main/
│       │   ├── java/com/example/Ecom_Backend/
│       │   │   ├── EcomBackendApplication.java
│       │   │   ├── config/SecurityConfig.java
│       │   │   ├── controller/
│       │   │   │   ├── CheckoutController.java
│       │   │   │   ├── ProductController.java
│       │   │   │   └── UserController.java
│       │   │   ├── dto/
│       │   │   ├── exception/
│       │   │   ├── model/
│       │   │   │   ├── Product.java
│       │   │   │   └── User.java
│       │   │   ├── repo/
│       │   │   │   ├── ProductRepo.java
│       │   │   │   └── UserRepo.java
│       │   │   └── service/
│       │   │       ├── CheckoutService.java
│       │   │       ├── ProductService.java
│       │   │       └── UserSyncService.java
│       │   └── resources/
│       │       ├── application.properties
│       │       └── db/migration/
│       │           ├── V1__create_product_table.sql
│       │           ├── V2__insert_sample_products.sql
│       │           ├── V3__update_categories_and_images.sql
│       │           ├── V4__create_users_table.sql
│       │           └── V5__migrate_users_for_keycloak.sql
│       └── test/java/com/example/Ecom_Backend/
└── Ecom-Frontend/
    ├── .env.example
    ├── index.html
    ├── package.json
    ├── vite.config.js
    ├── public/silent-check-sso.html
    └── src/
        ├── App.jsx
        ├── axios.jsx
        ├── keycloak.js
        ├── main.jsx
        ├── Context/
        │   ├── AuthContext.jsx
        │   └── Context.jsx
        ├── components/
        │   ├── AddProduct.jsx
        │   ├── Cart.jsx
        │   ├── CheckoutPopup.jsx
        │   ├── Home.jsx
        │   ├── Navbar.jsx
        │   ├── Product.jsx
        │   ├── ProtectedRoute.jsx
        │   └── UpdateProduct.jsx
        └── test/
            ├── baseline.test.jsx
            ├── authAndCart.test.jsx
            └── setup.js
```

---

## Features

- **Public Catalog & Search (`/`, `/product/:id`)**: Browse products, filter by category, view details and images, and search by keyword without signing in.
- **Keycloak Authentication (PKCE `S256`)**: Hosted login, self-registration (`USER` default role), email-as-username, brute-force protection, silent session check (`silent-check-sso.html` with fallback), and `GET /api/me` profile sync on sign-in.
- **Role-Based Admin Management (`/add_product`, `/product/update/:id`)**: Admin-only product creation, updates (path `id` authoritative), and deletion with JPEG/PNG/WebP content verification and a 5 MB upload limit.
- **Shopping Cart & Server-Side Checkout (`/cart`)**:
  - Cart persisted in `localStorage`, capped at available `stockQuantity`, and preserved across login/logout.
  - Guests must sign in via Keycloak before checking out (returning to `/cart`).
  - Checkout sends `[{ productId, quantity }]` to `POST /api/checkout`; duplicate product IDs are aggregated, prices are computed server-side, and stock updates run atomically in one transaction (`409 Conflict` names the short item and keeps the cart intact).
- **Light / Dark Editorial Theme Toggle**: Persisted in `localStorage`.

---

## Environment Variables

> **Important:** **Spring Boot does not read `.env` files automatically.** Docker Compose reads `Ecom-Backend/.env` automatically when invoked from `Ecom-Backend/`, whereas for Spring Boot you must load those variables into your shell (or IDE Run Configuration) first. Vite reads `Ecom-Frontend/.env` automatically if present (or falls back to the public local dev defaults). Never commit `.env` files to Git (ignored by [`.gitignore`](.gitignore)).

### Backend (`Ecom-Backend/.env` from [`Ecom-Backend/.env.example`](Ecom-Backend/.env.example))

| Variable | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `DB_URL` | Yes | — | JDBC URL, e.g. `jdbc:mysql://localhost:3307/Ecom` |
| `DB_USERNAME` | Yes | — | MySQL username, e.g. `root` |
| `DB_PASSWORD` | Yes | — | MySQL password (also used by `docker-compose.yml`) |
| `DB_NAME` | No | `Ecom` | Application database name in `docker-compose.yml` |
| `DB_PORT` | No | `3307` | Host port mapped to MySQL port `3306` |
| `KEYCLOAK_ISSUER_URI` | Yes | — | Keycloak realm issuer URI, e.g. `http://localhost:8081/realms/ecom` |
| `FRONTEND_ORIGIN` | No | `http://localhost:5173` | Single origin allowed by backend CORS |
| `KEYCLOAK_DB_URL` | Yes | — | JDBC URL for Keycloak inside Docker (`jdbc:mysql://mysql-db:3306/keycloak?allowPublicKeyRetrieval=true&useSSL=false`) |
| `KEYCLOAK_DB_USERNAME` | Yes | — | Dedicated MySQL username for Keycloak (`keycloak`) |
| `KEYCLOAK_DB_PASSWORD` | Yes | — | Password for the `keycloak` MySQL user |
| `KEYCLOAK_ADMIN` | Yes | — | Initial Keycloak Admin Console bootstrap username |
| `KEYCLOAK_ADMIN_PASSWORD` | Yes | — | Initial Keycloak Admin Console bootstrap password |

### Frontend (`Ecom-Frontend/.env` from [`Ecom-Frontend/.env.example`](Ecom-Frontend/.env.example))

Public OIDC settings only (never put secrets in `VITE_*` variables):

| Variable | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `VITE_KEYCLOAK_URL` | No | `http://localhost:8081` | Base URL of the Keycloak server |
| `VITE_KEYCLOAK_REALM` | No | `ecom` | Keycloak realm name |
| `VITE_KEYCLOAK_CLIENT_ID` | No | `ecom-frontend` | Public OIDC PKCE client ID |

---

## Startup Order (Required)

Because the Spring Boot backend validates OIDC metadata from `KEYCLOAK_ISSUER_URI` on startup, **start MySQL and Keycloak before starting the backend**.

### Prerequisites
- **Java 21** (JDK 21)
- **Docker & Docker Compose** (MySQL, Keycloak, and backend Testcontainers suites)
- **Node.js** (v18+ recommended) and **npm**

### Step 1: Configure `.env` files
```powershell
cd Ecom-Backend
Copy-Item .env.example .env
```
Edit `Ecom-Backend\.env` with your own `DB_PASSWORD`, `KEYCLOAK_DB_PASSWORD`, `KEYCLOAK_ADMIN`, and `KEYCLOAK_ADMIN_PASSWORD` (keep `KEYCLOAK_DB_URL` pointing to `mysql-db:3306` for container-to-container traffic).

Optionally copy `Ecom-Frontend\.env.example` to `Ecom-Frontend\.env` if customizing Keycloak URL/realm/client.

### Step 2: Start MySQL and initialize the `keycloak` schema (one-time)
Because existing `mysql_data` volumes skip `/docker-entrypoint-initdb.d`, start `mysql-db` first and run [init-keycloak-db.sql](Ecom-Backend/keycloak/init-keycloak-db.sql) against the running container:

```powershell
cd Ecom-Backend
docker compose up -d --wait mysql-db
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
    }
}
(Get-Content keycloak/init-keycloak-db.sql -Raw).Replace('REPLACE_WITH_KEYCLOAK_DB_PASSWORD', $env:KEYCLOAK_DB_PASSWORD) | docker exec -i springboot-mysql mysql -u root "-p$env:DB_PASSWORD"
```

*(macOS / Linux bash:)*
```bash
cd Ecom-Backend
docker compose up -d --wait mysql-db
set -a && source .env && set +a
sed "s/REPLACE_WITH_KEYCLOAK_DB_PASSWORD/${KEYCLOAK_DB_PASSWORD}/g" keycloak/init-keycloak-db.sql | docker exec -i springboot-mysql mysql -u root -p"$DB_PASSWORD"
```

### Step 3: Start Keycloak (`ecom-keycloak`)
```powershell
docker compose up -d
```
Wait ~20–30 seconds on first startup, then verify the `ecom` realm OIDC discovery endpoint responds:
```powershell
Invoke-RestMethod http://localhost:8081/realms/ecom/.well-known/openid-configuration
```

### Step 4: Create the First Admin User in Keycloak
Self-registration only grants the default `USER` role. Create your first `ADMIN` manually in Keycloak:
1. Open `http://localhost:8081` and sign in with `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`.
2. Select realm **`ecom`** in the top-left realm dropdown.
3. Open **Users -> Add user**, enter the email (`Email verified` enabled), and click **Create**.
4. Open the **Credentials** tab -> **Set password** (turn **Temporary** off) and save.
5. Open the **Role mapping** tab -> **Assign role** -> filter by **Realm roles**, select **`ADMIN`**, and click **Assign**.

### Step 5: Start the Spring Boot Backend
In `Ecom-Backend/` with `.env` loaded into the shell:

**Windows (PowerShell):**
```powershell
.\mvnw.cmd spring-boot:run
```
**macOS / Linux (bash/zsh):**
```bash
set -a && source .env && set +a
./mvnw spring-boot:run
```
The API listens on `http://localhost:8080`, applies Flyway migrations `V1`–`V5`, validates the schema, and fetches JWKS from Keycloak.

### Step 6: Start the React Frontend
In a second terminal:
```bash
cd Ecom-Frontend
npm install
npm run dev
```
Open `http://localhost:5173`.

---

## Running All Tests & Production Build

### Backend Tests (Testcontainers MySQL + Keycloak + MockMvc)
Requires **Docker Desktop** running (no local `.env` or manually started containers required):
```powershell
cd Ecom-Backend
.\mvnw.cmd test
```
This runs unit/integration specs against ephemeral `mysql:8.0` and `quay.io/keycloak/keycloak:26.8.4` Testcontainers (`CheckoutIntegrationTest`, `ErrorHandlingIntegrationTest`, `KeycloakRealIntegrationTest`, `MigrationV5IntegrationTest`, `MultipartLimitIntegrationTest`, `ProductControllerIntegrationTest`, `ResourceServerJwtIntegrationTest`, `SecurityHardeningIntegrationTest`, `UnexpectedErrorIntegrationTest`, `UserProfileSyncIntegrationTest`, and `EcomBackendApplicationTests`).

### Frontend Tests & Build (Vitest + Vite)
```bash
cd Ecom-Frontend
npm test
npm run build
```

---

## Database Migrations (Flyway)

| Version | Script | Description |
| :--- | :--- | :--- |
| `V1` | `V1__create_product_table.sql` | Creates the `product` table (`InnoDB`) |
| `V2` | `V2__insert_sample_products.sql` | Seeds 8 sample products |
| `V3` | `V3__update_categories_and_images.sql` | Aligns product categories with the frontend and populates PNG placeholder bytes |
| `V4` | `V4__create_users_table.sql` | Creates the `users` table (`id`, unique `email`, `password_hash`, `role`) |
| `V5` | `V5__migrate_users_for_keycloak.sql` | Adds unique nullable `keycloak_id` and `display_name`, makes `email` nullable, drops `password_hash` and `role` |

---

## API Endpoints & Access Rules

Base URL: `http://localhost:8080/api` (CORS restricted to `FRONTEND_ORIGIN`)

| Method | Endpoint | Access | Notes |
| :--- | :--- | :--- | :--- |
| `GET` | `/api` | Public | Greeting / health check |
| `GET` | `/api/products` | Public | List all products |
| `GET` | `/api/products/search?keyword={keyword}` | Public | Case-insensitive keyword search |
| `GET` | `/api/product/{id}` | Public | Fetch product by ID |
| `GET` | `/api/product/{productId}/image` | Public | Fetch product image bytes |
| `GET` | `/api/me` | Signed-in (`USER` / `ADMIN`) | Syncs and returns local user profile (`id`, `sub`, `email`, `displayName`) |
| `POST` | `/api/checkout` | Signed-in (`USER` / `ADMIN`) | Accepts `[{ productId, quantity }]` (1–50 lines); transactional stock decrement (`409` on insufficient/unavailable stock) |
| `POST` | `/api/product` | `ADMIN` only | Multipart (`product` JSON + `imageFile`; JPEG/PNG/WebP `<= 5 MB`) |
| `PUT` | `/api/product/{id}` | `ADMIN` only | Multipart update; path `id` overrides body `id` (`404` if missing) |
| `DELETE` | `/api/product/{id}` | `ADMIN` only | Delete product by ID |
| `*` | Any other endpoint | Signed-in by default | Missing routes return JSON `404`; wrong HTTP methods return JSON `405` |

---

## Security Notes

- **Tokens kept in memory only:** Access and refresh tokens stay inside `keycloak-js` memory and are never written to `localStorage` or `sessionStorage` (`localStorage` is used only for `cart`, `theme`, and transient PKCE handshake state cleaned up during redirect handling).
- **5-minute access tokens & silent refresh:** Keycloak issues access tokens with a 5-minute lifespan (`accessTokenLifespan: 300` seconds). Axios refreshes tokens silently via `keycloak.updateToken(30)` before authenticated requests, and displays a manual `"Session problem, please log in again"` banner instead of auto-redirecting if a freshly refreshed token still returns `401`.
- **Realm JSON imported once:** [`ecom-realm.json`](Ecom-Backend/keycloak/ecom-realm.json) is imported only when the `ecom` realm does not yet exist in MySQL (`--import-realm` skips existing realms). Later realm or client updates must be applied in the Keycloak Admin Console (or by recreating the `ecom` realm / database).
- **No SMTP configured locally:** Because no mail server is wired into the realm, "forgot password" and email-verification emails cannot be delivered in local development.
- **Dev mode only (`start-dev` / HTTP / `localhost`):** Running Keycloak with `start-dev`, plain HTTP, and `localhost` URLs is strictly for local development. Any production deployment requires HTTPS/TLS, Keycloak production startup (`start`), strict hostnames, and externalized secrets.
- **Frontend role checks are UX convenience only:** Hiding admin links/buttons and guarding routes in React only shapes navigation; Spring Security enforces all permissions server-side on every request.
