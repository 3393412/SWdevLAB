import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../api/axios";
import GoogleLoginButton from "../components/GoogleLoginButton";

export default function Login() {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const navigate = useNavigate();

  async function handleLogin(e) {
    e.preventDefault();
    setError("");
    try {
      // The JWT comes back in an HttpOnly cookie, not in res.data
      const res = await api.post("/api/auth/login", { username, password });
      console.log("Login OK", res.data);
      navigate("/restaurant"); // redirect after login
    } catch (err) {
      console.error("Login error:", err);
      setError("Invalid username or password");
    }
  }

  return (
    <div style={{ padding: "2rem", maxWidth: 400, margin: "0 auto" }}>
      <h2>Login</h2>
      <form
        onSubmit={handleLogin}
        style={{ display: "flex", flexDirection: "column", gap: "0.75rem" }}
      >
        <input
          type="text"
          placeholder="username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
          required
        />
        <input
          type="password"
          placeholder="password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <button type="submit">Login</button>
        {error && <div style={{ color: "red" }}>{error}</div>}
      </form>

      <h2>Google Login</h2>
      <GoogleLoginButton />

      <p style={{ marginTop: "1.5rem" }}>
        No account yet? <Link to="/register">Register here</Link>
      </p>
    </div>
  );
}
