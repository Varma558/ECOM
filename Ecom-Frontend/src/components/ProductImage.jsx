import { useContext, useEffect, useState } from "react";
import AppContext from "../Context/Context";
import { buildProductImageUrl } from "../axios";

const ProductImage = ({ productId, alt, className = "" }) => {
  const ctx = useContext(AppContext);
  const src =
    typeof ctx?.getProductImageUrl === "function"
      ? ctx.getProductImageUrl(productId)
      : buildProductImageUrl(productId);
  const [hasError, setHasError] = useState(false);

  useEffect(() => {
    setHasError(false);
  }, [src]);

  if (!productId || hasError) {
    return (
      <div
        role="img"
        aria-label={alt || "Product image unavailable"}
        data-testid={`product-image-fallback-${productId ?? "missing"}`}
        className={`${className} product-image-fallback`.trim()}
      >
        <svg
          viewBox="0 0 24 24"
          width="28"
          height="28"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.6"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <rect x="3" y="3" width="18" height="18" rx="2" ry="2" />
          <circle cx="8.5" cy="8.5" r="1.5" />
          <polyline points="21 15 16 10 5 21" />
        </svg>
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      loading="lazy"
      className={className}
      onError={() => setHasError(true)}
    />
  );
};

export default ProductImage;
