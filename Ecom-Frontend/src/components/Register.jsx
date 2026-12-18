import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../Context/AuthContext";

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const Register = () => {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !EMAIL_REGEX.test(trimmedEmail)) {
      setError("Please enter a valid email address");
      return;
    }
    if (!password || password.length < 6) {
      setError("Password must be at least 6 characters");
      return;
    }

    setSubmitting(true);
    try {
      await register(trimmedEmail, password);
      navigate("/", { replace: true });
    } catch (err) {
      const serverMsg = err?.response?.data?.message;
      setError(serverMsg || "Registration failed");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="editorial-container form-page-wrap">
      <div className="form-card form-card-auth">
        <h2 className="form-card-title">Create account</h2>
        <p className="form-card-subtitle">
          Join ECOM for fast, stock-verified checkout.
        </p>
        {error && (
          <div className="ecom-banner ecom-banner-danger" role="alert">
            {error}
          </div>
        )}
        <form noValidate onSubmit={handleSubmit}>
          <div className="mb-3">
            <label htmlFor="register-email" className="ecom-label">
              Email
            </label>
            <input
              id="register-email"
              type="email"
              className="ecom-input"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              autoComplete="email"
            />
          </div>
          <div className="mb-4">
            <label htmlFor="register-password" className="ecom-label">
              Password
            </label>
            <input
              id="register-password"
              type="password"
              className="ecom-input"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="At least 6 characters"
              autoComplete="new-password"
            />
          </div>
          <button
            type="submit"
            className="ecom-btn ecom-btn-primary w-100"
            disabled={submitting}
          >
            {submitting ? "Creating account..." : "Register"}
          </button>
        </form>
        <p className="mt-4 mb-0 text-center small" style={{ color: "var(--text-secondary)" }}>
          Already have an account?{" "}
          <Link to="/login" className="form-footer-link">
            Login
          </Link>
        </p>
      </div>
    </div>
  );
};

export default Register;
