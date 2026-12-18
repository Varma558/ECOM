import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../Context/AuthContext";

const ProtectedRoute = ({ children, requireAdmin = false }) => {
  const { isAuthenticated, isAdmin } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (requireAdmin && !isAdmin) {
    return (
      <div className="container" style={{ marginTop: "6rem" }}>
        <div className="alert alert-danger" role="alert">
          Not allowed
        </div>
      </div>
    );
  }

  return children;
};

export default ProtectedRoute;
