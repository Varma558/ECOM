import React from 'react';
import { Modal } from 'react-bootstrap';
import ProductImage from './ProductImage';

const CheckoutPopup = ({ show, handleClose, cartItems, totalPrice, handleCheckout, error }) => {
  return (
    <div className="checkoutPopup">
      <Modal show={show} onHide={handleClose} centered className="ecom-modal">
        <Modal.Header closeButton>
          <Modal.Title className="fw-bold">Order summary</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {error && (
            <div className="ecom-banner ecom-banner-danger" role="alert">
              {error}
            </div>
          )}
          <div className="checkout-items">
            {cartItems.map((item) => (
              <div key={item.id} className="checkout-item-row">
                <ProductImage
                  productId={item.id}
                  alt={item.name}
                  className="checkout-item-thumb"
                />
                <div className="flex-grow-1">
                  <div className="fw-semibold">{item.name}</div>
                  <div className="small" style={{ color: "var(--text-secondary)" }}>
                    Qty {item.quantity}
                  </div>
                </div>
                <div className="fw-semibold tabular-nums">
                  ${item.price * item.quantity}
                </div>
              </div>
            ))}
            <div className="cart-summary-row cart-summary-total">
              <span>Total</span>
              <span className="tabular-nums">${totalPrice}</span>
            </div>
          </div>
        </Modal.Body>
        <Modal.Footer>
          <button
            type="button"
            className="ecom-btn ecom-btn-secondary"
            onClick={handleClose}
          >
            Close
          </button>
          <button
            type="button"
            className="ecom-btn ecom-btn-primary"
            onClick={handleCheckout}
          >
            Confirm Purchase
          </button>
        </Modal.Footer>
      </Modal>
    </div>
  );
};

export default CheckoutPopup;
