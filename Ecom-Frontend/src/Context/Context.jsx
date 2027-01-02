import API, { buildProductImageUrl } from "../axios";
import { useState, useEffect, useCallback, createContext } from "react";

function sanitizeCartItem(rawItem, overrideQuantity) {
  if (!rawItem || typeof rawItem !== "object" || Array.isArray(rawItem)) {
    return null;
  }

  const id = Number(rawItem.id);
  if (!Number.isInteger(id) || id <= 0) {
    return null;
  }

  const price = Number(rawItem.price);
  if (!Number.isFinite(price) || price < 0) {
    return null;
  }

  const hasStock =
    rawItem.stockQuantity !== undefined &&
    rawItem.stockQuantity !== null &&
    rawItem.stockQuantity !== "";
  const parsedStock = hasStock ? Number(rawItem.stockQuantity) : NaN;
  const stockQuantity =
    Number.isFinite(parsedStock) && parsedStock >= 0
      ? Math.floor(parsedStock)
      : undefined;

  const rawQuantity =
    overrideQuantity !== undefined ? overrideQuantity : rawItem.quantity;
  const parsedQty = Number(rawQuantity);
  let quantity = Number.isFinite(parsedQty) ? Math.floor(parsedQty) : 1;
  if (quantity < 1) {
    quantity = 1;
  }
  if (typeof stockQuantity === "number" && stockQuantity >= 1 && quantity > stockQuantity) {
    quantity = stockQuantity;
  }

  return {
    id,
    name: typeof rawItem.name === "string" ? rawItem.name : String(rawItem.name ?? ""),
    price,
    stockQuantity,
    quantity,
    brand: typeof rawItem.brand === "string" ? rawItem.brand : String(rawItem.brand ?? ""),
  };
}

function loadInitialCart() {
  try {
    const raw = localStorage.getItem("cart");
    if (!raw) {
      return [];
    }
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) {
      return [];
    }
    return parsed.map((item) => sanitizeCartItem(item)).filter(Boolean);
  } catch {
    return [];
  }
}

const AppContext = createContext({
  data: [],
  isError: "",
  cart: [],
  imageVersions: {},
  addToCart: (product) => {},
  removeFromCart: (productId) => {},
  refreshData: () => {},
  clearCart: () => {},
  bumpImageVersion: (productId) => {},
  getProductImageUrl: (productId) => buildProductImageUrl(productId),
});

export const AppProvider = ({ children }) => {
  const [data, setData] = useState([]);
  const [isError, setIsError] = useState("");
  const [cart, setCart] = useState(() => loadInitialCart());
  const [imageVersions, setImageVersions] = useState({});

  const addToCart = (product) => {
    const cleanCandidate = sanitizeCartItem(product, 1);
    if (!cleanCandidate) {
      return;
    }

    const existingProductIndex = cart.findIndex((item) => item.id === cleanCandidate.id);
    if (existingProductIndex !== -1) {
      const existingItem = cart[existingProductIndex];
      if (
        typeof cleanCandidate.stockQuantity === "number" &&
        existingItem.quantity >= cleanCandidate.stockQuantity
      ) {
        return;
      }
      const updatedCart = cart.map((item, index) =>
        index === existingProductIndex
          ? sanitizeCartItem({ ...item, stockQuantity: cleanCandidate.stockQuantity }, item.quantity + 1)
          : item
      );
      setCart(updatedCart);
      localStorage.setItem("cart", JSON.stringify(updatedCart));
    } else {
      if (typeof cleanCandidate.stockQuantity === "number" && cleanCandidate.stockQuantity < 1) {
        return;
      }
      const updatedCart = [...cart, cleanCandidate];
      setCart(updatedCart);
      localStorage.setItem("cart", JSON.stringify(updatedCart));
    }
  };

  const removeFromCart = (productId) => {
    const updatedCart = cart.filter((item) => item.id !== productId);
    setCart(updatedCart);
    localStorage.setItem("cart", JSON.stringify(updatedCart));
  };

  const refreshData = useCallback(async () => {
    try {
      const response = await API.get("/products");
      setData(response.data);
      setIsError("");
    } catch (error) {
      setIsError(error.message);
    }
  }, []);

  const clearCart = () => {
    setCart([]);
  };

  const bumpImageVersion = useCallback((productId) => {
    const numericId = Number(productId);
    if (!Number.isInteger(numericId) || numericId <= 0) {
      return;
    }
    setImageVersions((prev) => {
      const now = Date.now();
      const next =
        typeof prev[numericId] === "number" && now <= prev[numericId]
          ? prev[numericId] + 1
          : now;
      return { ...prev, [numericId]: next };
    });
  }, []);

  const getProductImageUrl = useCallback(
    (productId) => buildProductImageUrl(productId, imageVersions[Number(productId)]),
    [imageVersions]
  );

  useEffect(() => {
    refreshData();
  }, [refreshData]);

  useEffect(() => {
    localStorage.setItem("cart", JSON.stringify(cart));
  }, [cart]);

  return (
    <AppContext.Provider
      value={{
        data,
        isError,
        cart,
        imageVersions,
        addToCart,
        removeFromCart,
        refreshData,
        clearCart,
        bumpImageVersion,
        getProductImageUrl,
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export default AppContext;
