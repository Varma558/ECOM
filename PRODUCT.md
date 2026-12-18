<!-- impeccable:product-schema 1 -->
# ECOM

## Platform
- Web application built with React 18, Vite 5, React Router v6, Axios, and Bootstrap 5 (`Ecom-Frontend`).
- Backed by a Spring Boot 4 / Spring Security 7 / MySQL 8 REST API (`Ecom-Backend`) with JWT authentication and transactional server-side checkout.
- Desktop-first responsive layout supporting viewports from mobile (375px) to wide desktop (1440px) in both light and dark themes.

## Users
- **Guests (Unauthenticated Shoppers):** Browse the catalog, filter by category, search products by keyword, inspect product detail pages, and build a local shopping cart (`localStorage`) before being prompted to sign in at checkout.
- **Signed-In Customers (`USER`):** All guest capabilities plus account sign-in/registration, authenticated session management, and transactional purchase checkout (`POST /api/checkout`) with real-time stock enforcement.
- **Store Administrators (`ADMIN`):** All customer capabilities plus inventory management—creating products with image uploads (`/add_product`), updating existing products (`/product/update/:id`), and deleting products.

## Product Purpose
ECOM is a full-stack e-commerce storefront and inventory management console. It provides a clean, fast shopping journey from product discovery through authenticated checkout, paired with role-protected administrative tools for managing product records and stock availability.

## Key Tasks & Flows
1. **Catalog Discovery:** Browse product cards on `/`, filter by category from the navigation bar, and search products live via `/api/products/search?keyword=...`.
2. **Product Inspection:** View full product details on `/product/:id`, including product photography, brand, description, release metadata, live stock count, and cart addition.
3. **Cart & Server-Side Checkout:** Review items, adjust quantities within available stock limits, remove items, and confirm purchase on `/cart`. Unauthenticated shoppers are routed to `/login` and returned to `/cart` after signing in. Conflicts (409 insufficient stock) keep the cart intact and surface the exact item message.
4. **Authentication & Role Protection:** Sign in on `/login` or register a `USER` account on `/register`. Route guards and navigation controls surface admin actions (`Add Product`, `Update`, `Delete`) exclusively for `ADMIN` accounts while the backend enforces every permission.
5. **Inventory Administration:** Create (`POST /api/product`) and edit (`PUT /api/product/:id`) product metadata, pricing, stock, availability, and image uploads (JPEG, PNG, WebP up to 5 MB).

## Architecture & Constraints
- Shared Axios client (`src/axios.jsx`) attaches `Authorization: Bearer <token>`, dispatches logout + redirect on `401` (except `/auth/login`), and propagates `403` permission errors cleanly.
- Client state lives in `AuthContext` (JWT parsing, expiry check on load, user session) and `AppContext` (catalog fetch, image fetching, persistent `localStorage` cart capped by `stockQuantity`).
- All public routes and interactive test contracts (`Add to Cart`, `Out of Stock`, `Search`, `Update`, `Delete`, `Checkout`, `Confirm Purchase`, `Sign in to Checkout`, form labels/placeholders) must remain accessible and intact across UI updates.
