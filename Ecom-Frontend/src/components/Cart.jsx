import React, { useContext, useState, useEffect } from "react";
import { Link, useNavigate } from "react-router-dom";
import AppContext from "../Context/Context";
import { useAuth } from "../Context/AuthContext";
import API from "../axios";
import CheckoutPopup from "./CheckoutPopup";

const Cart = () => {
  const { cart, removeFromCart, clearCart, refreshData } = useContext(AppContext);
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [cartItems, setCartItems] = useState([]);
  const [totalPrice, setTotalPrice] = useState(0);
  const [showModal, setShowModal] = useState(false);
  const [checkoutError, setCheckoutError] = useState("");

  useEffect(() => {
    const fetchImagesAndUpdateCart = async () => {
      try {
        const response = await API.get("/products");
        const productsById = new Map(response.data.map((p) => [p.id, p]));

        const updatedCartItems = cart
          .filter((item) => productsById.has(item.id))
          .map((item) => {
            const latest = productsById.get(item.id);
            return {
              ...latest,
              quantity: Math.min(item.quantity, latest.stockQuantity ?? item.quantity),
            };
          });

        const cartItemsWithImages = await Promise.all(
          updatedCartItems.map(async (item) => {
            try {
              const imgResp = await API.get(`/product/${item.id}/image`, {
                responseType: "blob",
              });
              const imageUrl = URL.createObjectURL(imgResp.data);
              return { ...item, imageUrl };
            } catch (error) {
              console.error("Error fetching image:", error);
              return { ...item, imageUrl: "placeholder-image-url" };
            }
          })
        );
        setCartItems(cartItemsWithImages);
      } catch (error) {
        console.error("Error fetching product data:", error);
      }
    };

    if (cart.length) {
      fetchImagesAndUpdateCart();
    } else {
      setCartItems([]);
    }
  }, [cart]);

  useEffect(() => {
    const total = cartItems.reduce(
      (acc, item) => acc + item.price * item.quantity,
      0
    );
    setTotalPrice(total);
  }, [cartItems]);

  const handleIncreaseQuantity = (itemId) => {
    const newCartItems = cartItems.map((item) => {
      if (item.id === itemId) {
        if (item.quantity < item.stockQuantity) {
          return { ...item, quantity: item.quantity + 1 };
        } else {
          alert("Cannot add more than available stock");
        }
      }
      return item;
    });
    setCartItems(newCartItems);
  };

  const handleDecreaseQuantity = (itemId) => {
    const newCartItems = cartItems.map((item) =>
      item.id === itemId
        ? { ...item, quantity: Math.max(item.quantity - 1, 1) }
        : item
    );
    setCartItems(newCartItems);
  };

  const handleRemoveFromCart = (itemId) => {
    removeFromCart(itemId);
    const newCartItems = cartItems.filter((item) => item.id !== itemId);
    setCartItems(newCartItems);
  };

  const handleCheckout = async () => {
    setCheckoutError("");
    const payload = cartItems.map((item) => ({
      productId: item.id,
      quantity: item.quantity,
    }));

    try {
      await API.post("/checkout", payload);
      clearCart();
      setCartItems([]);
      setShowModal(false);
      refreshData();
    } catch (error) {
      const msg =
        error?.response?.data?.message || "Checkout failed. Please try again.";
      setCheckoutError(msg);
    }
  };

  return (
    <div className="editorial-container">
      <section className="catalog-header">
        <div>
          <h1 className="catalog-title">Shopping Bag</h1>
          <p className="catalog-subtitle">
            Review item quantities before confirming your order.
          </p>
        </div>
        <div className="catalog-meta">
          <span className="ecom-pill ecom-pill-neutral tabular-nums">
            {cartItems.length} {cartItems.length === 1 ? "line" : "lines"}
          </span>
        </div>
      </section>

      {checkoutError && !showModal && (
        <div className="ecom-banner ecom-banner-danger" role="alert">
          {checkoutError}
        </div>
      )}

      {cartItems.length === 0 ? (
        <div className="ecom-empty-state">
          <div className="ecom-empty-icon">
            <i className="bi bi-bag" aria-hidden="true"></i>
          </div>
          <h2>Your cart is empty</h2>
          <p style={{ color: "var(--text-secondary)" }}>
            Explore the catalog to add products to your bag.
          </p>
          <Link to="/" className="ecom-btn ecom-btn-primary mt-2">
            Browse catalog
          </Link>
        </div>
      ) : (
        <div className="cart-layout">
          <div className="cart-panel">
            <div className="cart-panel-header">
              <span className="fw-semibold">Selected items</span>
              <span className="small tabular-nums" style={{ color: "var(--text-muted)" }}>
                Max stock verified at checkout
              </span>
            </div>
            <ul className="cart-list">
              {cartItems.map((item) => (
                <li key={item.id} className="cart-item-row">
                  <img
                    src={item.imageUrl}
                    alt={item.name}
                    className="cart-item-thumb"
                  />

                  <div>
                    <span className="cart-item-brand">{item.brand}</span>
                    <span className="cart-item-name">{item.name}</span>
                  </div>

                  <div className="cart-qty-control">
                    <button
                      className="cart-qty-btn"
                      type="button"
                      aria-label={`Decrease quantity for ${item.name}`}
                      onClick={() => handleDecreaseQuantity(item.id)}
                    >
                      <i className="bi bi-dash" aria-hidden="true"></i>
                    </button>
                    <span className="cart-qty-value">{item.quantity}</span>
                    <button
                      className="cart-qty-btn"
                      type="button"
                      aria-label={`Increase quantity for ${item.name}`}
                      onClick={() => handleIncreaseQuantity(item.id)}
                    >
                      <i className="bi bi-plus" aria-hidden="true"></i>
                    </button>
                  </div>

                  <div className="cart-item-price">
                    ${item.price * item.quantity}
                  </div>

                  <button
                    type="button"
                    className="ecom-btn ecom-btn-danger ecom-btn-sm"
                    aria-label={`Remove ${item.name}`}
                    onClick={() => handleRemoveFromCart(item.id)}
                  >
                    <i className="bi bi-trash3" aria-hidden="true"></i>
                  </button>
                </li>
              ))}
            </ul>
          </div>

          <aside className="cart-summary-card">
            <h2 className="h5 fw-bold mb-3">Order summary</h2>
            <div className="cart-summary-row">
              <span>Items</span>
              <span className="tabular-nums">{cartItems.length}</span>
            </div>
            <div className="cart-summary-row cart-summary-total">
              <span>Total</span>
              <span className="tabular-nums">${totalPrice}</span>
            </div>
            <div className="mt-4">
              {isAuthenticated ? (
                <button
                  type="button"
                  className="ecom-btn ecom-btn-primary w-100"
                  onClick={() => {
                    setCheckoutError("");
                    setShowModal(true);
                  }}
                >
                  Checkout
                </button>
              ) : (
                <button
                  type="button"
                  className="ecom-btn ecom-btn-primary w-100"
                  onClick={() =>
                    navigate("/login", { state: { from: "/cart" } })
                  }
                >
                  Sign in to Checkout
                </button>
              )}
            </div>
          </aside>
        </div>
      )}

      <CheckoutPopup
        show={showModal}
        handleClose={() => setShowModal(false)}
        cartItems={cartItems}
        totalPrice={totalPrice}
        handleCheckout={handleCheckout}
        error={checkoutError}
      />
    </div>
  );
};

export default Cart;
