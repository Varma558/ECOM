# ECOM — Full-Stack E-Commerce Application

A full-stack e-commerce web application built with **Spring Boot** (Java 21, Spring Security 7 JWT Resource Server, Spring Data JPA, Flyway, MySQL 8) and **React** (Vite, React Router v6, Axios, Bootstrap 5). It supports public product browsing, category filtering, search, JWT authentication and role-based authorization (`USER` / `ADMIN`), image validation, and transactional server-side checkout.

---

## Tech Stack

### Backend (`Ecom-Backend`)
- **Java 21** & **Spring Boot 4.2.0**
- **Spring Security 7** & **OAuth2 Resource Server** (stateless HS256 JWT via `JwtEncoder` / `JwtDecoder`, BCrypt passwords)
- **Spring WebMVC** & **Bean Validation** (`jakarta.validation`)
- **Spring Data JPA / Hibernate** (`ddl-auto=validate`)
- **MySQL 8.0** (`mysql-connector-j`) & **Flyway** (`V1`–`V4`)
- **Docker Compose** (MySQL container setup)
- **JUnit 5**, **MockMvc**, & **Testcontainers** (`mysql:8.0`)

### Frontend (`Ecom-Frontend`)
- **React 18** & **Vite 5**
- **React Router DOM v6**
- **Axios** (centralized `API` instance in `src/axios.jsx` with Bearer token and 401/403 interceptors)
- **Bootstrap 5**, **React-Bootstrap**, **Bootstrap Icons**, **React Icons**, & **Sass**
- **Vitest** & **React Testing Library**

---

## Project Structure

```text
ECOM/
├── .gitignore
├── README.md
├── Ecom-Backend/
│   ├── .env.example
│   ├── docker-compose.yml
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       ├── main/
│       │   ├── java/com/example/Ecom_Backend/
│       │   │   ├── EcomBackendApplication.java
│       │   │   ├── config/
│       │   │   │   ├── AdminSeeder.java
│       │   │   │   └── SecurityConfig.java
│       │   │   ├── controller/
│       │   │   │   ├── AuthController.java
│       │   │   │   ├── CheckoutController.java
│       │   │   │   └── ProductController.java
│       │   │   ├── dto/
│       │   │   ├── exception/
│       │   │   ├── model/
│       │   │   │   ├── Product.java
│       │   │   │   ├── Role.java
│       │   │   │   └── User.java
│       │   │   ├── repo/
│       │   │   │   ├── ProductRepo.java
│       │   │   │   └── UserRepo.java
│       │   │   └── service/
│       │   │       ├── AuthService.java
│       │   │       ├── CheckoutService.java
│       │   │       └── ProductService.java
│       │   └── resources/
│       │       ├── application.properties
│       │       └── db/migration/
│       │           ├── V1__create_product_table.sql
│       │           ├── V2__insert_sample_products.sql
│       │           ├── V3__update_categories_and_images.sql
│       │           └── V4__create_users_table.sql
│       └── test/java/com/example/Ecom_Backend/
└── Ecom-Frontend/
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── App.jsx
        ├── axios.jsx
        ├── main.jsx
        ├── Context/
        │   ├── AuthContext.jsx
        │   └── Context.jsx
        ├── components/
        │   ├── AddProduct.jsx
        │   ├── Cart.jsx
        │   ├── CheckoutPopup.jsx
        │   ├── Home.jsx
        │   ├── Login.jsx
        │   ├── Navbar.jsx
        │   ├── Product.jsx
        │   ├── ProtectedRoute.jsx
        │   ├── Register.jsx
        │   └── UpdateProduct.jsx
        └── test/
            ├── baseline.test.jsx
            ├── authAndCart.test.jsx
            └── setup.js
```

---

## Features

- **Public Catalog & Search (`/`, `/product/:id`)**: Browse products, filter by category, view details and images, and search by keyword without signing in.
- **Authentication (`/login`, `/register`)**: Register (`USER` role only), log in with BCrypt-verified credentials, restore session from `localStorage` with expiry validation on load, and redirect back to the original page after login.
- **Role-Based Admin Management (`/add_product`, `/product/update/:id`)**: Admin-only product creation, updates (using path `id`), and deletion with JPEG/PNG/WebP magic-byte verification and a 5 MB upload limit.
- **Shopping Cart & Server-Side Checkout (`/cart`)**:
  - Cart persisted in `localStorage`, capped at available `stockQuantity`, and preserved on logout.
  - Guests must sign in before checking out.
  - Checkout sends `[{ productId, quantity }]` to `POST /api/checkout`; the server aggregates duplicate product IDs, computes prices from the database, and updates stock atomically in a single transaction (returning `409 Conflict` naming the item if stock is insufficient or unavailable, keeping the cart intact).
- **Light / Dark Theme Toggle**: Persisted in `localStorage`.

---

## Environment Variables

Template: [`Ecom-Backend/.env.example`](Ecom-Backend/.env.example).

> **Important:** **Spring Boot does not read `.env` files automatically.** Docker Compose reads `Ecom-Backend/.env` automatically when invoked from `Ecom-Backend/`, whereas for the Spring Boot process you must load those environment variables into your shell (or IDE Run Configuration) before starting the backend. Never commit `.env` to Git (it is ignored by [.gitignore](.gitignore)).

| Variable | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `DB_URL` | Yes | — | JDBC URL, e.g. `jdbc:mysql://localhost:3307/Ecom` |
| `DB_USERNAME` | Yes | — | MySQL username, e.g. `root` |
| `DB_PASSWORD` | Yes | — | MySQL password (also used by `docker-compose.yml`) |
| `DB_NAME` | No | `Ecom` | MySQL database name in `docker-compose.yml` |
| `DB_PORT` | No | `3307` | Host port mapped to MySQL port `3306` |
| `JWT_SECRET` | Yes | — | HS256 signing secret (**minimum 32 bytes / 32 ASCII characters**) |
| `JWT_EXPIRATION_SECONDS` | No | `3600` | JWT lifetime in seconds (`3600` = 1 hour) |
| `ADMIN_EMAIL` | No | `""` | Email for initial startup admin user |
| `ADMIN_PASSWORD` | No | `""` | Password for initial startup admin user |
| `FRONTEND_ORIGIN` | No | `http://localhost:5173` | Single origin allowed by backend CORS |
| `KEYCLOAK_DB_URL` | Yes | — | JDBC URL for Keycloak schema inside Docker (`jdbc:mysql://mysql-db:3306/keycloak?allowPublicKeyRetrieval=true&useSSL=false`) |
| `KEYCLOAK_DB_USERNAME` | Yes | — | Dedicated MySQL username for Keycloak (`keycloak`) |
| `KEYCLOAK_DB_PASSWORD` | Yes | — | Password for the `keycloak` MySQL user |
| `KEYCLOAK_ADMIN` | Yes | — | Initial Keycloak Admin Console bootstrap username |
| `KEYCLOAK_ADMIN_PASSWORD` | Yes | — | Initial Keycloak Admin Console bootstrap password |

### How the Admin Account Is Created
- Public registration (`POST /api/auth/register`) always creates a `USER` account and ignores any `role` field sent by the client.
- On application startup, `AdminSeeder` checks `ADMIN_EMAIL` and `ADMIN_PASSWORD`. If both are non-blank and **no `ADMIN` user exists yet** in the `users` table, it creates that single `ADMIN` account with a BCrypt-hashed password. Subsequent restarts do not create duplicate admins.

---

## Getting Started

### Prerequisites
- **Java 21** (JDK 21)
- **Docker & Docker Compose** (used for MySQL and backend Testcontainers tests)
- **Node.js** (v18+ recommended) and **npm**

### 1. Configure `.env`
```powershell
cd Ecom-Backend
Copy-Item .env.example .env
```
Edit `Ecom-Backend\.env` and set your own `DB_PASSWORD`, a `JWT_SECRET` of at least 32 characters, `ADMIN_EMAIL`, and `ADMIN_PASSWORD`.

### 2. Initialize the Keycloak Database (One-Time Setup) & Start MySQL + Keycloak
Because existing MySQL volumes skip `/docker-entrypoint-initdb.d`, run the one-time SQL script [init-keycloak-db.sql](Ecom-Backend/keycloak/init-keycloak-db.sql) against the running `springboot-mysql` container first (without removing the `mysql_data` volume).

From `Ecom-Backend/`:
```powershell
docker compose up -d mysql-db
```

Load `.env` and apply `keycloak/init-keycloak-db.sql` with your `KEYCLOAK_DB_PASSWORD`:
```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
    }
}
(Get-Content keycloak/init-keycloak-db.sql -Raw).Replace('REPLACE_WITH_KEYCLOAK_DB_PASSWORD', $env:KEYCLOAK_DB_PASSWORD) | docker exec -i springboot-mysql mysql -u root "-p$env:DB_PASSWORD"
```

*(macOS / Linux bash:)*
```bash
set -a && source .env && set +a
sed "s/REPLACE_WITH_KEYCLOAK_DB_PASSWORD/${KEYCLOAK_DB_PASSWORD}/g" keycloak/init-keycloak-db.sql | docker exec -i springboot-mysql mysql -u root -p"$DB_PASSWORD"
```

Now start Keycloak alongside MySQL (imports `ecom-realm.json` automatically on port `8081`):
```powershell
docker compose up -d
```

Verify that the `ecom` realm OIDC discovery document responds:
```powershell
Invoke-RestMethod http://localhost:8081/realms/ecom/.well-known/openid-configuration
```

### Creating the Application Admin User in Keycloak
1. Open the Keycloak Admin Console at `http://localhost:8081` and sign in with `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`.
2. Switch the top-left realm selector from `master` to **`ecom`**.
3. Go to **Users** -> **Add user**, enter the admin's email (`Email verified` enabled), and click **Create**.
4. Open the **Credentials** tab -> **Set password**, enter a password (uncheck **Temporary** if you do not want a reset prompt on first sign-in), and save.
5. Open the **Role mapping** tab -> **Assign role** -> filter by realm roles, select **`ADMIN`**, and click **Assign**.

### 3. Load `.env` and Run the Backend
**Windows (PowerShell):**
```powershell
cd Ecom-Backend
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
    }
}
.\mvnw.cmd spring-boot:run
```

**macOS / Linux (bash/zsh):**
```bash
cd Ecom-Backend
set -a && source .env && set +a
./mvnw spring-boot:run
```

The backend API starts at `http://localhost:8080`. Flyway automatically applies migrations `V1`–`V4`, Hibernate validates the schema (`spring.jpa.hibernate.ddl-auto=validate`), and `AdminSeeder` seeds the first admin if needed.

### 4. Run the Frontend
In a second terminal:
```bash
cd Ecom-Frontend
npm install
npm run dev
```
Open `http://localhost:5173`.

---

## Running Tests & Production Build

### Backend Tests (Testcontainers MySQL + MockMvc)
Requires **Docker Desktop** running. Tests spin up an isolated `mysql:8.0` container automatically via `@ServiceConnection` (no local `.env` or running MySQL container needed):

```powershell
cd Ecom-Backend
.\mvnw.cmd test
```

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
| `POST` | `/api/auth/register` | Public | Register a `USER` (`409` on duplicate email) |
| `POST` | `/api/auth/login` | Public | Authenticate and receive `{ token, user }` |
| `GET` | `/api/auth/me` | Signed-in (`USER` / `ADMIN`) | Current user profile (`id`, `email`, `role`) |
| `POST` | `/api/checkout` | Signed-in (`USER` / `ADMIN`) | Accepts `[{ productId, quantity }]` (1–50 lines); transactional conditional stock decrement (`409` on insufficient/unavailable stock) |
| `POST` | `/api/product` | `ADMIN` only | Multipart (`product` JSON + `imageFile`; JPEG/PNG/WebP `<= 5 MB`) |
| `PUT` | `/api/product/{id}` | `ADMIN` only | Multipart update; path `id` overrides body `id` (`404` if missing) |
| `DELETE` | `/api/product/{id}` | `ADMIN` only | Delete product by ID |
| `*` | Any other endpoint | Signed-in by default | Missing routes return JSON `404`; wrong HTTP methods return JSON `405` |

---

## Security Notes

- **JWT stored in `localStorage` (XSS trade-off):** The frontend stores the JWT in `localStorage` so it persists across page reloads and can be sent in the `Authorization: Bearer <token>` header without CSRF cookies. The trade-off is that any XSS vulnerability in the frontend could read `localStorage`; moving to an `HttpOnly`, `Secure`, `SameSite` cookie would mitigate script access at the cost of requiring CSRF protection.
- **1-hour token expiry with no refresh token:** Tokens expire after `JWT_EXPIRATION_SECONDS` (`3600` seconds by default). There is no refresh-token rotation endpoint—once a token expires (or a `401` is returned), the user is logged out and redirected to `/login`.
- **No login rate limiting yet:** `/api/auth/login` and `/api/auth/register` do not currently enforce IP/account rate limiting or brute-force lockouts.
- **Frontend role checks are UX convenience only:** Hiding admin links/buttons and guarding routes in React only improves navigation; all authorization is enforced server-side by Spring Security.
