import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { readError } from "../api/apiClient";
import { signup } from "../api/authApi";
import TextField from "../components/TextField";

function SignupPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ clinicName: "", email: "", password: "", phone: "" });
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await signup(form);
      navigate("/", { state: { email: form.email } });
    } catch (err) {
      setError(readError(err));
      setSubmitting(false);
    }
  };

  return (
    <main className="card">
      <h1>Register your clinic</h1>
      {error && <p className="error" role="alert">{error.message}</p>}
      <form onSubmit={handleSubmit}>
        <TextField label="Clinic name" name="clinicName" autoComplete="organization" required maxLength={255}
          value={form.clinicName} onChange={handleChange} error={error?.fieldErrors.clinicName} />
        <TextField label="Admin email" name="email" type="email" autoComplete="email" required
          value={form.email} onChange={handleChange} error={error?.fieldErrors.email} />
        <TextField label="Password (at least 8 characters)" name="password" type="password" autoComplete="new-password"
          required minLength={8} maxLength={72}
          value={form.password} onChange={handleChange} error={error?.fieldErrors.password} />
        <TextField label="Phone" name="phone" type="tel" autoComplete="tel" required maxLength={20}
          value={form.phone} onChange={handleChange} error={error?.fieldErrors.phone} />
        <button type="submit" disabled={submitting}>{submitting ? "Registering…" : "Register clinic"}</button>
      </form>
      <p>Already registered? <Link to="/">Log in</Link></p>
    </main>
  );
}

export default SignupPage;
