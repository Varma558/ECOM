import { useState, useEffect, useContext } from "react";
import { useParams } from "react-router-dom";
import API from "../axios";
import AppContext from "../Context/Context";

const UpdateProduct = () => {
  const { id } = useParams();
  const { bumpImageVersion, refreshData } = useContext(AppContext);
  const [product, setProduct] = useState({});
  const [image, setImage] = useState();
  const [updateProduct, setUpdateProduct] = useState({
    id: null,
    name: "",
    description: "",
    brand: "",
    price: "",
    category: "",
    releaseDate: "",
    productAvailable: false,
    stockQuantity: "",
  });

  useEffect(() => {
    const fetchProduct = async () => {
      try {
        const response = await API.get(`/product/${id}`);

        setProduct(response.data);

        const responseImage = await API.get(`/product/${id}/image`, {
          responseType: "blob",
        });
       const imageFile = await converUrlToFile(responseImage.data,response.data.imageName)
        setImage(imageFile);     
        setUpdateProduct(response.data);
      } catch (error) {
        console.error("Error fetching product:", error);
      }
    };

    fetchProduct();
  }, [id]);

  const converUrlToFile = async(blobData, fileName) => {
    const file = new File([blobData], fileName, { type: blobData.type });
    return file;
  }
 
  const handleSubmit = async(e) => {
    e.preventDefault();
    const updatedProduct = new FormData();
    updatedProduct.append("imageFile", image);
    updatedProduct.append(
      "product",
      new Blob([JSON.stringify(updateProduct)], { type: "application/json" })
    );

    API
      .put(`/product/${id}`, updatedProduct, {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      })
      .then(() => {
        bumpImageVersion(id);
        refreshData();
        alert("Product updated successfully!");
      })
      .catch((error) => {
        const msg =
          error?.response?.data?.message ||
          "Failed to update product. Please try again.";
        alert(msg);
      });
  };
 

  const handleChange = (e) => {
    const { name, value } = e.target;
    setUpdateProduct({
      ...updateProduct,
      [name]: value,
    });
  };
  
  const handleImageChange = (e) => {
    setImage(e.target.files[0]);
  };
  

  return (
    <div className="editorial-container form-page-wrap">
      <div className="form-card form-card-wide">
        <h1 className="form-card-title">Update Product</h1>
        <p className="form-card-subtitle">
          Adjust catalog details, inventory count, or replace the product photo.
        </p>

        <form className="row g-3" onSubmit={handleSubmit}>
          <div className="col-md-6">
            <label htmlFor="update-name" className="ecom-label">
              Name
            </label>
            <input
              id="update-name"
              type="text"
              className="ecom-input"
              placeholder={product.name}
              value={updateProduct.name}
              onChange={handleChange}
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
              placeholder={product.brand}
              value={updateProduct.brand}
              onChange={handleChange}
              id="brand"
            />
          </div>
          <div className="col-12">
            <label htmlFor="description" className="ecom-label">
              Description
            </label>
            <textarea
              className="ecom-textarea"
              placeholder={product.description}
              name="description"
              onChange={handleChange}
              value={updateProduct.description}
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
              onChange={handleChange}
              value={updateProduct.price}
              placeholder={product.price}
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
              value={updateProduct.category}
              onChange={handleChange}
              name="category"
              id="category"
            >
              <option value="">Select category</option>
              <option value="laptop">Laptop</option>
              <option value="headphone">Headphone</option>
              <option value="mobile">Mobile</option>
              <option value="electronics">Electronics</option>
              <option value="toys">Toys</option>
              <option value="fashion">Fashion</option>
            </select>
          </div>

          <div className="col-md-4">
            <label htmlFor="stockQuantity" className="ecom-label">
              Stock Quantity
            </label>
            <input
              type="number"
              className="ecom-input"
              onChange={handleChange}
              placeholder={product.stockQuantity}
              value={updateProduct.stockQuantity}
              name="stockQuantity"
              id="stockQuantity"
            />
          </div>
          <div className="col-md-8">
            <label htmlFor="imageUrl" className="ecom-label">
              Image
            </label>
            {image && (
              <img
                src={URL.createObjectURL(image)}
                alt={product.imageName}
                className="ecom-upload-preview"
              />
            )}
            <input
              className="ecom-input"
              type="file"
              onChange={handleImageChange}
              placeholder="Upload image"
              name="imageUrl"
              id="imageUrl"
            />
          </div>
          <div className="col-12">
            <label className="ecom-check" htmlFor="gridCheck">
              <input
                type="checkbox"
                name="productAvailable"
                id="gridCheck"
                checked={updateProduct.productAvailable}
                onChange={(e) =>
                  setUpdateProduct({ ...updateProduct, productAvailable: e.target.checked })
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

export default UpdateProduct;