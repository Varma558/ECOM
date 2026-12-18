import "./App.css";
import { useState } from "react";
import Home from "./components/Home";
import Navbar from "./components/Navbar";
import Cart from "./components/Cart";
import AddProduct from "./components/AddProduct";
import Product from "./components/Product";
import Login from "./components/Login";
import Register from "./components/Register";
import ProtectedRoute from "./components/ProtectedRoute";
import { BrowserRouter, Routes, Route } from "react-router-dom";
import { AppProvider } from "./Context/Context";
import { AuthProvider } from "./Context/AuthContext";
import UpdateProduct from "./components/UpdateProduct";
import "bootstrap/dist/css/bootstrap.min.css";
import "bootstrap/dist/js/bootstrap.bundle.min.js";

function App() {
  const [selectedCategory, setSelectedCategory] = useState("");

  const handleCategorySelect = (category) => {
    setSelectedCategory(category);
  };

  return (
    <AppProvider>
      <BrowserRouter>
        <AuthProvider>
          <Navbar onSelectCategory={handleCategorySelect} />
          <main className="store-main">
            <Routes>
              <Route
                path="/"
                element={<Home selectedCategory={selectedCategory} />}
              />
              <Route path="/login" element={<Login />} />
              <Route path="/register" element={<Register />} />
              <Route
                path="/add_product"
                element={
                  <ProtectedRoute requireAdmin>
                    <AddProduct />
                  </ProtectedRoute>
                }
              />
              <Route path="/product" element={<Product />} />
              <Route path="product/:id" element={<Product />} />
              <Route path="/cart" element={<Cart />} />
              <Route
                path="/product/update/:id"
                element={
                  <ProtectedRoute requireAdmin>
                    <UpdateProduct />
                  </ProtectedRoute>
                }
              />
            </Routes>
          </main>
        </AuthProvider>
      </BrowserRouter>
    </AppProvider>
  );
}

export default App;
