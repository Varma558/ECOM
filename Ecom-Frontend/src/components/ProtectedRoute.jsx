import { useEffect } from "react";
import { Link, useLocation } from "react-router-dom";
import { useAuth } from "../Context/AuthContext";

const ProtectedRoute = ({ children, requireAdmin = false }) => {
  const { isAuthenticated, isAdmin, authLoading, login } = useAuth();
  const location = useLocation();

  useEffect(() => {
    if (!authLoading && !isAuthenticated) {
      login(`${location.pathname}${location.search}`);
    }
  }, [authLoading, isAuthenticated, login, location.pathname, location.search]);

  if (authLoading || !isAuthenticated) {
    return (
      <div className="editorial-container form-page-wrap">
        <div className="form-card form-card-auth text-center" role="status">
          <p className="mb-0">Redirecting to sign in...</p>
        </div>
      </div>
    );
  }

  if (requireAdmin && !isAdmin) {
    return (
      <div className="editorial-container form-page-wrap">
        <div className="form-card form-card-auth text-center" role="alert">
          <h2 className="form-card-title">Not allowed</h2>
          <p className="form-card-subtitle">
            Administrator access is required to view this page.
          </p>
          <Link to="/" className="ecom-btn ecom-btn-secondary">
            Back to catalog
          </Link>
        </div>
      </div>
    );
  }

  return children;
};

export default ProtectedRoute;
