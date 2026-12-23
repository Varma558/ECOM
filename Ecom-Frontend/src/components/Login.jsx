import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../Context/AuthContext";

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const Login = () => {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const from = location.state?.from || "/";

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !EMAIL_REGEX.test(trimmedEmail)) {
      setError("Please enter a valid email address");
      return;
    }
    if (!password) {
      setError("Password is required");
      return;
    }

    setSubmitting(true);
    try {
      await login(trimmedEmail, password);
      navigate(from, { replace: true });
    } catch (err) {
      const serverMsg = err?.response?.data?.message;
      setError(serverMsg || "Invalid email or password");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="editorial-container form-page-wrap">
      <div className="form-card form-card-auth">
        <h2 className="form-card-title">Welcome back</h2>
        <p className="form-card-subtitle">
          Sign in to manage your bag and complete checkout.
        </p>
        {error && (
          <div className="ecom-banner ecom-banner-danger" role="alert">
            {error}
          </div>
        )}
        <form noValidate onSubmit={handleSubmit}>
          <div className="mb-3">
            <label htmlFor="login-email" className="ecom-label">
              Email
            </label>
            <input
              id="login-email"
              type="email"
              className="ecom-input"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              autoComplete="email"
            />
          </div>
          <div className="mb-4">
            <label htmlFor="login-password" className="ecom-label">
              Password
            </label>
            <input
              id="login-password"
              type="password"
              className="ecom-input"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter password"
              autoComplete="current-password"
            />
          </div>
          <button
            type="submit"
            className="ecom-btn ecom-btn-primary w-100"
            disabled={submitting}
          >
            {submitting ? "Signing in..." : "Login"}
          </button>
        </form>
        <p className="mt-4 mb-0 text-center small" style={{ color: "var(--text-secondary)" }}>
          Don&apos;t have an account?{" "}
          <Link to="/register" className="form-footer-link">
            Register
          </Link>
        </p>
      </div>
    </div>
  );
};

export default Login;
