import React, { useContext, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import API from "../axios";
import AppContext from "../Context/Context";
import unplugged from "../assets/unplugged.png"

const Home = ({ selectedCategory }) => {
  const { data, isError, addToCart, refreshData } = useContext(AppContext);
  const [products, setProducts] = useState([]);
  const [isDataFetched, setIsDataFetched] = useState(false);

  useEffect(() => {
    if (!isDataFetched) {
      refreshData();
      setIsDataFetched(true);
    }
  }, [refreshData, isDataFetched]);

  useEffect(() => {
    if (data && data.length > 0) {
      const fetchImagesAndUpdateProducts = async () => {
        const updatedProducts = await Promise.all(
          data.map(async (product) => {
            try {
              const response = await API.get(
                `/product/${product.id}/image`,
                { responseType: "blob" }
              );
              const imageUrl = URL.createObjectURL(response.data);
              return { ...product, imageUrl };
            } catch (error) {
              console.error(
                "Error fetching image for product ID:",
                product.id,
                error
              );
              return { ...product, imageUrl: "placeholder-image-url" };
            }
          })
        );
        setProducts(updatedProducts);
      };

      fetchImagesAndUpdateProducts();
    }
  }, [data]);

  const filteredProducts = selectedCategory
    ? products.filter((product) => product.category === selectedCategory)
    : products;

  if (isError) {
    return (
      <div className="editorial-container">
        <div className="ecom-empty-state">
          <div className="ecom-empty-icon">
            <img src={unplugged} alt="Error" style={{ width: "28px", height: "28px" }} />
          </div>
          <h2>Unable to load catalog</h2>
          <p style={{ color: "var(--text-secondary)" }}>
            Check your connection to the store server and try again.
          </p>
          <button
            type="button"
            className="ecom-btn ecom-btn-secondary mt-2"
            onClick={() => refreshData()}
          >
            Retry
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="editorial-container">
      <section className="catalog-header">
        <div>
          <h1 className="catalog-title">
            {selectedCategory ? selectedCategory : "Curated Catalog"}
          </h1>
          <p className="catalog-subtitle">
            Everyday hardware, audio, and lifestyle essentials with live stock
            verification.
          </p>
        </div>
        <div className="catalog-meta">
          <span className="ecom-pill ecom-pill-neutral tabular-nums">
            {filteredProducts.length}{" "}
            {filteredProducts.length === 1 ? "item" : "items"}
          </span>
        </div>
      </section>

      {filteredProducts.length === 0 ? (
        <div className="ecom-empty-state">
          <div className="ecom-empty-icon">
            <i className="bi bi-box-seam" aria-hidden="true"></i>
          </div>
          <h2>No Products Available</h2>
          <p className="mb-0" style={{ color: "var(--text-secondary)" }}>
            {selectedCategory
              ? `No products found in ${selectedCategory}.`
              : "The catalog is currently empty."}
          </p>
        </div>
      ) : (
        <div className="catalog-grid">
          {filteredProducts.map((product) => {
            const { id, brand, name, price, productAvailable, imageUrl } =
              product;
            return (
              <article
                className={`product-card ${!productAvailable ? "is-unavailable" : ""}`}
                key={id}
              >
                <Link to={`/product/${id}`} className="product-card-link">
                  <div className="product-card-media">
                    <img src={imageUrl} alt={name} className="product-card-img" />
                    <span
                      className={`ecom-pill product-card-badge ${
                        productAvailable ? "ecom-pill-success" : "ecom-pill-neutral"
                      }`}
                    >
                      {productAvailable ? "In stock" : "Sold out"}
                    </span>
                  </div>
                  <div className="product-card-body">
                    <span className="product-card-brand">{brand}</span>
                    <h2 className="product-card-title">{name.toUpperCase()}</h2>
                  </div>
                </Link>
                <div className="product-card-footer">
                  <span className="product-card-price">
                    <i className="bi bi-currency-rupee" aria-hidden="true"></i>
                    {price}
                  </span>
                  <button
                    type="button"
                    className={`ecom-btn ecom-btn-sm ${
                      productAvailable ? "ecom-btn-primary" : "ecom-btn-secondary"
                    }`}
                    onClick={() => addToCart(product)}
                    disabled={!productAvailable}
                  >
                    {productAvailable ? "Add to Cart" : "Out of Stock"}
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default Home;
