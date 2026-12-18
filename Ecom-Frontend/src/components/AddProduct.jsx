import React, { useState } from "react";
import API from "../axios";

const AddProduct = () => {
  const [product, setProduct] = useState({
    name: "",
    brand: "",
    description: "",
    price: "",
    category: "",
    stockQuantity: "",
    releaseDate: "",
    productAvailable: false,
  });
  const [image, setImage] = useState(null);

  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setProduct({ ...product, [name]: value });
  };

  const handleImageChange = (e) => {
    setImage(e.target.files[0]);
    // setProduct({...product, image: e.target.files[0]})
  };

  const submitHandler = (event) => {
    event.preventDefault();
    const formData = new FormData();
    formData.append("imageFile", image);
    formData.append(
      "product",
      new Blob([JSON.stringify(product)], { type: "application/json" })
    );

    API
      .post("/product", formData, {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      })
      .then(() => {
        alert("Product added successfully");
      })
      .catch((error) => {
        const msg = error?.response?.data?.message || "Error adding product";
        alert(msg);
      });
  };

  return (
    <div className="editorial-container form-page-wrap">
      <div className="form-card form-card-wide">
        <h1 className="form-card-title">Add Product</h1>
        <p className="form-card-subtitle">
          Publish a new item to the catalog with pricing, stock count, and imagery.
        </p>

        <form className="row g-3" onSubmit={submitHandler}>
          <div className="col-md-6">
            <label htmlFor="add-name" className="ecom-label">
              Name
            </label>
            <input
              id="add-name"
              type="text"
              className="ecom-input"
              placeholder="Product Name"
              onChange={handleInputChange}
              value={product.name}
              name="name"
            />
          </div>
          <div className="col-md-6">
            <label htmlFor="brand" className="ecom-label">
              Brand
            </label>
            <input
              type="text"
              name="brand"
              className="ecom-input"
              placeholder="Enter your Brand"
              value={product.brand}
              onChange={handleInputChange}
              id="brand"
            />
          </div>
          <div className="col-12">
            <label htmlFor="description" className="ecom-label">
              Description
            </label>
            <textarea
              className="ecom-textarea"
              placeholder="Add product description"
              value={product.description}
              name="description"
              onChange={handleInputChange}
              id="description"
            />
          </div>
          <div className="col-md-6">
            <label htmlFor="price" className="ecom-label">
              Price
            </label>
            <input
              type="number"
              className="ecom-input"
              placeholder="Eg: $1000"
              onChange={handleInputChange}
              value={product.price}
              name="price"
              id="price"
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="category" className="ecom-label">
              Category
            </label>
            <select
              className="ecom-select"
              value={product.category}
              onChange={handleInputChange}
              name="category"
              id="category"
            >
              <option value="">Select category</option>
              <option value="Laptop">Laptop</option>
              <option value="Headphone">Headphone</option>
              <option value="Mobile">Mobile</option>
              <option value="Electronics">Electronics</option>
              <option value="Toys">Toys</option>
              <option value="Fashion">Fashion</option>
            </select>
          </div>

          <div className="col-md-4">
            <label htmlFor="stockQuantity" className="ecom-label">
              Stock Quantity
            </label>
            <input
              type="number"
              className="ecom-input"
              placeholder="Stock Remaining"
              onChange={handleInputChange}
              value={product.stockQuantity}
              name="stockQuantity"
              id="stockQuantity"
            />
          </div>
          <div className="col-md-4">
            <label htmlFor="releaseDate" className="ecom-label">
              Release Date
            </label>
            <input
              type="date"
              className="ecom-input"
              value={product.releaseDate}
              name="releaseDate"
              onChange={handleInputChange}
              id="releaseDate"
            />
          </div>
          <div className="col-md-4">
            <label htmlFor="add-image" className="ecom-label">
              Image
            </label>
            <input
              id="add-image"
              className="ecom-input"
              type="file"
              onChange={handleImageChange}
            />
          </div>
          <div className="col-12">
            <label className="ecom-check" htmlFor="gridCheck">
              <input
                type="checkbox"
                name="productAvailable"
                id="gridCheck"
                checked={product.productAvailable}
                onChange={(e) =>
                  setProduct({ ...product, productAvailable: e.target.checked })
                }
              />
              <span>Product Available</span>
            </label>
          </div>
          <div className="col-12 pt-2">
            <button type="submit" className="ecom-btn ecom-btn-primary">
              Submit
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default AddProduct;
