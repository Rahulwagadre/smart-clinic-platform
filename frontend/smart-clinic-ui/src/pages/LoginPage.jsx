import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { readError } from "../api/apiClient";
import { login } from "../api/authApi";
import { getUser, saveSession } from "../auth/session";
import TextField from "../components/TextField";

function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: location.state?.email ?? "", password: "" });
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (getUser()) {
    return <Navigate to="/dashboard" replace />;
  }

  const handleChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      const response = await login(form);
      saveSession(response.data);
      navigate("/dashboard", { replace: true });
    } catch (err) {
      setError(readError(err));
      setSubmitting(false);
    }
  };

  return (
    <main className="card">
      <h1>Log in</h1>
      {location.state?.email && !error && <p className="success" role="status">Your clinic is ready. Please log in.</p>}
      {error && <p className="error" role="alert">{error.message}</p>}
      <form onSubmit={handleSubmit}>
        <TextField label="Email" name="email" type="email" autoComplete="email" required
          value={form.email} onChange={handleChange} error={error?.fieldErrors.email} />
        <TextField label="Password" name="password" type="password" autoComplete="current-password" required
          value={form.password} onChange={handleChange} error={error?.fieldErrors.password} />
        <button type="submit" disabled={submitting}>{submitting ? "Logging in…" : "Log in"}</button>
      </form>
      <p>New clinic? <Link to="/signup">Register it here</Link></p>
    </main>
  );
}

export default LoginPage;
