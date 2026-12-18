import { Link, useNavigate, useParams } from "react-router-dom";
import { useContext, useEffect } from "react";
import { useState } from "react";
import AppContext from "../Context/Context";
import API from "../axios";
import { useAuth } from "../Context/AuthContext";
const Product = () => {
  const { id } = useParams();
  const { data, addToCart, removeFromCart, cart, refreshData } =
    useContext(AppContext);
  const { isAdmin } = useAuth();
  const [product, setProduct] = useState(null);
  const [imageUrl, setImageUrl] = useState("");
  const navigate = useNavigate();

  useEffect(() => {
    const fetchProduct = async () => {
      try {
        const response = await API.get(`/product/${id}`);
        setProduct(response.data);
        if (response.data.imageName) {
          fetchImage();
        }
      } catch (error) {
        console.error("Error fetching product:", error);
      }
    };

    const fetchImage = async () => {
      const response = await API.get(`/product/${id}/image`, {
        responseType: "blob",
      });
      setImageUrl(URL.createObjectURL(response.data));
    };

    fetchProduct();
  }, [id]);

  const deleteProduct = async () => {
    try {
      await API.delete(`/product/${id}`);
      removeFromCart(Number(id));
      alert("Product deleted successfully");
      refreshData();
      navigate("/");
    } catch (error) {
      console.error("Error deleting product:", error);
    }
  };

  const handleEditClick = () => {
    navigate(`/product/update/${id}`);
  };

  const handlAddToCart = () => {
    addToCart(product);
    alert("Product added to cart");
  };
  if (!product) {
    return (
      <div className="editorial-container">
        <div className="product-detail-card" aria-busy="true">
          <div className="skeleton-box skeleton-media"></div>
          <div className="product-detail-info">
            <div className="skeleton-box" style={{ width: "35%", height: "20px" }}></div>
            <div className="skeleton-box" style={{ width: "75%", height: "36px" }}></div>
            <div className="skeleton-box" style={{ width: "30%", height: "28px" }}></div>
            <div className="skeleton-box" style={{ width: "100%", height: "88px" }}></div>
          </div>
        </div>
      </div>
    );
  }
  return (
    <div className="editorial-container">
      <Link to="/" className="product-breadcrumb">
        <i className="bi bi-arrow-left" aria-hidden="true"></i>
        <span>Back to catalog</span>
      </Link>

      <div className="product-detail-card">
        <div className="product-gallery-frame">
          <img
            className="product-gallery-img"
            src={imageUrl}
            alt={product.imageName}
          />
        </div>

        <div className="product-detail-info">
          <div className="product-detail-header">
            <div className="product-detail-meta-row">
              <span className="ecom-pill ecom-pill-neutral">
                {product.category}
              </span>
              <span
                className={`ecom-pill ${
                  product.productAvailable
                    ? "ecom-pill-success"
                    : "ecom-pill-danger"
                }`}
              >
                {product.productAvailable ? "Available" : "Out of Stock"}
              </span>
            </div>

            <span className="product-detail-brand">{product.brand}</span>
            <h1 className="product-detail-title">{product.name}</h1>
            <div className="product-detail-price">{"$" + product.price}</div>
          </div>

          <div>
            <div className="product-detail-desc-label">Product description</div>
            <p className="product-detail-desc">{product.description}</p>
          </div>

          <div className="product-facts-grid">
            <div>
              <div className="product-fact-label">Stock Available</div>
              <div className="product-fact-value">{product.stockQuantity}</div>
            </div>
            <div>
              <div className="product-fact-label">Listed</div>
              <div className="product-fact-value">
                {new Date(product.releaseDate).toLocaleDateString()}
              </div>
            </div>
          </div>

          <div className="product-actions-row">
            <button
              type="button"
              className="ecom-btn ecom-btn-primary"
              onClick={handlAddToCart}
              disabled={!product.productAvailable}
            >
              <i className="bi bi-bag-plus" aria-hidden="true"></i>
              <span>
                {product.productAvailable ? "Add to cart" : "Out of Stock"}
              </span>
            </button>
          </div>

          {isAdmin && (
            <div className="product-admin-bar">
              <button
                className="ecom-btn ecom-btn-secondary ecom-btn-sm"
                type="button"
                onClick={handleEditClick}
              >
                <i className="bi bi-pencil" aria-hidden="true"></i>
                <span>Update</span>
              </button>
              <button
                className="ecom-btn ecom-btn-danger ecom-btn-sm"
                type="button"
                onClick={deleteProduct}
              >
                <i className="bi bi-trash3" aria-hidden="true"></i>
                <span>Delete</span>
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default Product;