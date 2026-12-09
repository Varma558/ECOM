# ECOM — Full-Stack E-Commerce Application

A full-stack e-commerce web application built with **Spring Boot** (Java 21, Spring Data JPA, MySQL) and **React** (Vite, React Router, Bootstrap, Axios). It supports product catalog browsing, category filtering, image uploads stored in MySQL, full CRUD product management, light/dark themes, and a persistent shopping cart with stock-aware checkout.

---

## Tech Stack

### Backend (`Ecom-Backend`)
- **Java 21** & **Spring Boot 4.2.0**
- **Spring WebMVC** (REST API)
- **Spring Data JPA / Hibernate** (`ddl-auto=validate`)
- **MySQL 8.0** (`mysql-connector-j`)
- **Flyway** (`spring-boot-starter-flyway`, `flyway-mysql`) for versioned database migrations
- **Lombok** & **Spring Boot DevTools**
- **Docker Compose** (for containerized MySQL setup)

### Frontend (`Ecom-Frontend`)
- **React 18** & **Vite 5**
- **React Router DOM v6**
- **Axios** (HTTP client configured for `http://localhost:8080/api`)
- **Bootstrap 5**, **React-Bootstrap**, **Bootstrap Icons**, **React Icons**, & **Sass**

---

## Project Structure

```text
ECOM/
├── Ecom-Backend/
│   ├── docker-compose.yml
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd
│   └── src/
│       └── main/
│           ├── java/com/example/Ecom_Backend/
│           │   ├── EcomBackendApplication.java
│           │   ├── controller/ProductController.java
│           │   ├── model/Product.java
│           │   ├── repo/ProductRepo.java
│           │   └── service/ProductService.java
│           └── resources/
│               ├── application.properties
│               └── db/migration/
│                   ├── V1__create_product_table.sql
│                   ├── V2__insert_sample_products.sql
│                   └── V3__update_categories_and_images.sql
└── Ecom-Frontend/
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── src/
        ├── App.jsx
        ├── axios.jsx
        ├── main.jsx
        ├── Context/Context.jsx
        └── components/
            ├── Navbar.jsx
            ├── Home.jsx
            ├── Product.jsx
            ├── AddProduct.jsx
            ├── UpdateProduct.jsx
            ├── Cart.jsx
            └── CheckoutPopup.jsx
```

---

## Features

- **Product Catalog (`/`)**: Displays all products in a responsive grid with product images fetched from the backend, pricing, brand, and availability badges (`Add to Cart` / `Out of Stock`).
- **Live Product Search**: Search products by keyword (matching name, description, brand, or category) directly from the navbar search bar.
- **Category Filtering**: Filter products from the navbar dropdown (`Laptop`, `Headphone`, `Mobile`, `Electronics`, `Toys`, `Fashion`).
- **Product Details (`/product/:id`)**: View full product details including description, brand, category, release date, price, and available stock, with actions to add to cart, update, or delete.
- **Add Product (`/add_product`)**: Create new products with metadata and image upload via `multipart/form-data`.
- **Update & Delete Product (`/product/update/:id`)**: Edit existing product information, replace product images, or delete products from the catalog.
- **Shopping Cart & Checkout (`/cart`)**:
  - Cart state persisted in `localStorage`.
  - Increment/decrement item quantities (enforcing available `stockQuantity`) or remove items.
  - Checkout confirmation modal (`CheckoutPopup`) that updates remaining stock quantities on the backend and clears the cart.
- **Light / Dark Theme Toggle**: Switch between light and dark themes from the navbar (persisted in `localStorage`).

---

## Getting Started

### Prerequisites
- **Java 21** (JDK 21)
- **Docker & Docker Compose** (or a local MySQL 8.0 instance)
- **Node.js** (v18+ recommended) and **npm**

### 1. Start the MySQL Database

From the `Ecom-Backend` directory, start the MySQL 8.0 container using Docker Compose:

```bash
cd Ecom-Backend
docker compose up -d
```

This starts a MySQL 8.0 container (`springboot-mysql`) with:
- **Host Port:** `3307` (mapped to container port `3306`)
- **Database:** `Ecom`
- **Username:** `root`
- **Password:** `Ecom`

> **Note:** If you prefer using a local MySQL installation instead of Docker, update `spring.datasource.url`, `spring.datasource.username`, and `spring.datasource.password` in `Ecom-Backend/src/main/resources/application.properties`.

### 2. Run the Backend

From the `Ecom-Backend` directory:

**Windows (PowerShell / CMD):**
```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**
```bash
./mvnw spring-boot:run
```

The backend API will start on `http://localhost:8080`. On startup, **Flyway** automatically runs the SQL migrations in `Ecom-Backend/src/main/resources/db/migration/` to create the `product` table and seed sample products, while Hibernate validates the schema (`spring.jpa.hibernate.ddl-auto=validate`).

### 3. Run the Frontend

Open a new terminal, navigate to `Ecom-Frontend`, install dependencies, and start the Vite development server:

```bash
cd Ecom-Frontend
npm install
npm run dev
```

The frontend will be available at the local URL printed by Vite (by default `http://localhost:5173`).

---

## Database Migrations (Flyway)

Schema creation and seed data are managed by Flyway (`spring-boot-starter-flyway` + `flyway-mysql`) with Hibernate set to `spring.jpa.hibernate.ddl-auto=validate`. Migrations in `Ecom-Backend/src/main/resources/db/migration/` run automatically in order on startup:

| Version | Script | Description |
| :--- | :--- | :--- |
| `V1` | `V1__create_product_table.sql` | Creates the `product` table (`InnoDB`) matching the JPA `Product` entity |
| `V2` | `V2__insert_sample_products.sql` | Seeds 8 initial sample products |
| `V3` | `V3__update_categories_and_images.sql` | Aligns product categories (`Mobile`, `Headphone`, `Laptop`, `Fashion`, `Electronics`, `Toys`) with the frontend and populates placeholder PNG image data |

> **Note:** If your `Ecom` database already has a `product` table created by Hibernate before Flyway was added, either recreate the Docker volume (`docker compose down -v`, then `docker compose up -d`) or enable Flyway baselining (`spring.flyway.baseline-on-migrate=true`).

---

## API Reference

Base URL: `http://localhost:8080/api` (CORS enabled via `@CrossOrigin`)

| Method | Endpoint | Description | Request Body |
| :--- | :--- | :--- | :--- |
| `GET` | `/api` | Health / greeting check | — |
| `GET` | `/api/products` | Fetch all products | — |
| `GET` | `/api/products/search?keyword={keyword}` | Search products by name, description, brand, or category | — |
| `GET` | `/api/product/{id}` | Fetch a single product by ID | — |
| `GET` | `/api/product/{productId}/image` | Fetch a product's image binary | — |
| `POST` | `/api/product` | Create a new product with image | `multipart/form-data` (`product` JSON + `imageFile`) |
| `PUT` | `/api/product/{id}` | Update an existing product | `multipart/form-data` (`product` JSON + `imageFile`) |
| `DELETE` | `/api/product/{id}` | Delete a product by ID | — |

### Product Entity Schema

| Field | Type | Description |
| :--- | :--- | :--- |
| `id` | `Integer` | Auto-generated primary key |
| `name` | `String` | Product name |
| `description` | `String` | Product description |
| `brand` | `String` | Product brand |
| `price` | `BigDecimal` | Product price |
| `category` | `String` | Product category |
| `releaseDate` | `Date` | Release date |
| `productAvailable` | `Boolean` | Availability flag |
| `stockQuantity` | `Integer` | Units in stock |
| `imageName` | `String` | Original uploaded filename |
| `imageType` | `String` | Image MIME type |
| `imageData` | `byte[]` (`LONGBLOB`) | Binary image stored in MySQL |

---

## Frontend Routes

| Path | Component | Description |
| :--- | :--- | :--- |
| `/` | `Home` | Product grid and category filtering |
| `/add_product` | `AddProduct` | Form to add a new product |
| `/product/:id` | `Product` | Product detail view with Edit/Delete/Add to Cart |
| `/product/update/:id` | `UpdateProduct` | Form to update product details and image |
| `/cart` | `Cart` | Shopping cart and checkout confirmation modal |

---

## Notes Before Pushing to GitHub

- `Ecom-Backend/src/main/resources/application.properties` and `Ecom-Backend/docker-compose.yml` contain default local development credentials (`root` / `Ecom`). Replace or externalize them with environment variables before deploying to production.
