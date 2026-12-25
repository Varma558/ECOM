import React, { useContext, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import API from "../axios";
import { useAuth } from "../Context/AuthContext";
import AppContext from "../Context/Context";

const Navbar = ({ onSelectCategory }) => {
  const {
    isAuthenticated,
    isAdmin,
    authLoading,
    user,
    login,
    logout,
    forbiddenMessage,
    sessionProblemMessage,
    clearForbiddenMessage,
  } = useAuth();
  const appCtx = useContext(AppContext);
  const cartCount = appCtx?.cart?.length || 0;

  const getInitialTheme = () => {
    const storedTheme = localStorage.getItem("theme");
    return storedTheme ? storedTheme : "light-theme";
  };
  const [selectedCategory, setSelectedCategory] = useState("");
  const [theme, setTheme] = useState(getInitialTheme());
  const [input, setInput] = useState("");
  const [searchResults, setSearchResults] = useState([]);
  const [noResults, setNoResults] = useState(false);
  const [searchFocused, setSearchFocused] = useState(false);
  const [showSearchResults, setShowSearchResults] = useState(false);

  useEffect(() => {
    fetchData();
  }, []);

  const fetchData = async () => {
    try {
      const response = await API.get("/products");
      setSearchResults(response.data);
    } catch (error) {
      console.error("Error fetching data:", error);
    }
  };

  const handleChange = async (value) => {
    setInput(value);
    if (value.length >= 1) {
      setShowSearchResults(true);
      try {
        const response = await API.get(`/products/search?keyword=${encodeURIComponent(value)}`);
        setSearchResults(response.data);
        setNoResults(response.data.length === 0);
      } catch (error) {
        console.error("Error searching:", error);
      }
    } else {
      setShowSearchResults(false);
      setSearchResults([]);
      setNoResults(false);
    }
  };

  const handleCategorySelect = (category) => {
    setSelectedCategory(category);
    onSelectCategory(category);
  };

  const toggleTheme = () => {
    const newTheme = theme === "dark-theme" ? "light-theme" : "dark-theme";
    setTheme(newTheme);
    localStorage.setItem("theme", newTheme);
  };

  const handleLogout = () => {
    logout();
  };

  useEffect(() => {
    document.body.className = theme;
  }, [theme]);

  const categories = [
    "Laptop",
    "Headphone",
    "Mobile",
    "Electronics",
    "Toys",
    "Fashion",
  ];

  return (
    <header className="ecom-header">
      <nav className="navbar navbar-expand-lg py-0">
        <div className="editorial-container ecom-navbar">
          <Link
            className="ecom-brand"
            to="/"
            onClick={() => handleCategorySelect("")}
          >
            <span className="ecom-brand-dot" aria-hidden="true"></span>
            <span>ECOM</span>
          </Link>

          <button
            className="navbar-toggler ecom-toggler"
            type="button"
            data-bs-toggle="collapse"
            data-bs-target="#navbarSupportedContent"
            aria-controls="navbarSupportedContent"
            aria-expanded="false"
            aria-label="Toggle navigation"
          >
            <i className="bi bi-list" aria-hidden="true"></i>
          </button>

          <div
            className="collapse navbar-collapse justify-content-between gap-3"
            id="navbarSupportedContent"
          >
            <ul className="ecom-nav-list">
              <li>
                <Link
                  className={`ecom-nav-link ${selectedCategory === "" ? "active" : ""}`}
                  aria-current="page"
                  to="/"
                  onClick={() => handleCategorySelect("")}
                >
                  Home
                </Link>
              </li>

              <li className="dropdown">
                <a
                  className="ecom-nav-link dropdown-toggle"
                  href="/"
                  role="button"
                  data-bs-toggle="dropdown"
                  aria-expanded="false"
                  onClick={(e) => e.preventDefault()}
                >
                  {selectedCategory || "Categories"}
                </a>

                <ul className="dropdown-menu ecom-nav-dropdown">
                  <li>
                    <button
                      type="button"
                      className={`dropdown-item ${selectedCategory === "" ? "is-selected" : ""}`}
                      onClick={() => handleCategorySelect("")}
                    >
                      All Categories
                    </button>
                  </li>
                  {categories.map((category) => (
                    <li key={category}>
                      <button
                        type="button"
                        className={`dropdown-item ${selectedCategory === category ? "is-selected" : ""}`}
                        onClick={() => handleCategorySelect(category)}
                      >
                        {category}
                      </button>
                    </li>
                  ))}
                </ul>
              </li>

              {isAdmin && (
                <li>
                  <Link className="ecom-nav-link" to="/add_product">
                    Add Product
                  </Link>
                </li>
              )}
            </ul>

            <div className="ecom-search-wrap">
              <i className="bi bi-search ecom-search-icon" aria-hidden="true"></i>
              <input
                className="ecom-search-input"
                type="search"
                placeholder="Search"
                aria-label="Search"
                value={input}
                onChange={(e) => handleChange(e.target.value)}
                onFocus={() => setSearchFocused(true)}
                onBlur={() => setTimeout(() => setSearchFocused(false), 150)}
              />
              {showSearchResults && (
                <ul className="ecom-search-results">
                  {searchResults.length > 0 ? (
                    searchResults.map((result) => (
                      <li key={result.id}>
                        <Link
                          to={`/product/${result.id}`}
                          className="ecom-search-item-link"
                          onClick={() => setShowSearchResults(false)}
                        >
                          <span>{result.name}</span>
                          <i className="bi bi-arrow-up-right small" aria-hidden="true"></i>
                        </Link>
                      </li>
                    ))
                  ) : (
                    noResults && (
                      <li className="ecom-search-empty">
                        No matching products found.
                      </li>
                    )
                  )}
                </ul>
              )}
            </div>

            <div className="ecom-nav-actions">
              {authLoading ? (
                <span className="ecom-pill ecom-pill-neutral" role="status">
                  Checking session...
                </span>
              ) : isAuthenticated ? (
                <>
                  <span className="ecom-user-pill" title={user?.email || user?.displayName}>
                    <span>{user?.displayName || user?.email}</span>
                    {isAdmin && <span className="ecom-role-tag">Admin</span>}
                  </span>
                  <button
                    type="button"
                    className="ecom-btn ecom-btn-secondary ecom-btn-sm"
                    onClick={handleLogout}
                  >
                    Logout
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  className="ecom-btn ecom-btn-primary ecom-btn-sm"
                  onClick={() => login()}
                >
                  Login
                </button>
              )}

              <button
                type="button"
                className="ecom-icon-btn"
                onClick={() => toggleTheme()}
                aria-label={
                  theme === "dark-theme"
                    ? "Switch to light theme"
                    : "Switch to dark theme"
                }
              >
                {theme === "dark-theme" ? (
                  <i className="bi bi-moon-fill" aria-hidden="true"></i>
                ) : (
                  <i className="bi bi-sun-fill" aria-hidden="true"></i>
                )}
              </button>

              <Link to="/cart" className="ecom-cart-link">
                <i className="bi bi-bag" aria-hidden="true"></i>
                <span>Cart</span>
                {cartCount > 0 && (
                  <span className="ecom-cart-count">{cartCount}</span>
                )}
              </Link>
            </div>
          </div>
        </div>
      </nav>
      {sessionProblemMessage && (
        <div className="ecom-alert-bar" role="alert">
          <span>{sessionProblemMessage}</span>
          <button
            type="button"
            className="ecom-btn ecom-btn-secondary ecom-btn-sm"
            onClick={() => login()}
          >
            Log in again
          </button>
        </div>
      )}
      {forbiddenMessage && (
        <div className="ecom-alert-bar" role="alert">
          <span>{forbiddenMessage}</span>
          <button
            type="button"
            className="btn-close"
            aria-label="Close"
            onClick={clearForbiddenMessage}
          ></button>
        </div>
      )}
    </header>
  );
};

export default Navbar;
