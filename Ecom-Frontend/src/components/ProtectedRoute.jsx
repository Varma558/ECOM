import { Link, Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../Context/AuthContext";

const ProtectedRoute = ({ children, requireAdmin = false }) => {
  const { isAuthenticated, isAdmin } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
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
