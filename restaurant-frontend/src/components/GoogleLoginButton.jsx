import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios";

// Lab 9: the client id comes from .env (VITE_GOOGLE_CLIENT_ID), not from the source code
const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID;
const CLIENT_ID_MISSING = !GOOGLE_CLIENT_ID || GOOGLE_CLIENT_ID.startsWith("YOUR_");

export default function GoogleLoginButton() {
  const buttonRef = useRef(null);
  const navigate = useNavigate();
  const [error, setError] = useState("");

  useEffect(() => {
    if (CLIENT_ID_MISSING) return;

    const handleCredentialResponse = async (response) => {
      try {
        // response.credential is a JWT (Google ID token).
        // The backend verifies it and sets our own HttpOnly cookie.
        await api.post("/api/auth/google", { credential: response.credential });
        console.log("Logged in via Google");
        navigate("/restaurant"); // redirect after login
      } catch (err) {
        console.error("Google login failed", err);
        setError(
          typeof err.response?.data === "string"
            ? err.response.data
            : "Google login failed"
        );
      }
    };

    // The GSI script is loaded async in index.html, so wait until it is ready
    let cancelled = false;
    function render() {
      if (cancelled) return;
      if (!window.google?.accounts?.id || !buttonRef.current) {
        setTimeout(render, 100);
        return;
      }
      window.google.accounts.id.initialize({
        client_id: GOOGLE_CLIENT_ID,
        callback: handleCredentialResponse,
      });
      window.google.accounts.id.renderButton(buttonRef.current, {
        theme: "outline",
        size: "large",
        text: "continue_with",
        shape: "rectangular",
        width: 240,
      });
    }
    render();
    return () => {
      cancelled = true;
    };
  }, [navigate]);

  if (CLIENT_ID_MISSING) {
    return (
      <div style={{ color: "red" }}>
        Set VITE_GOOGLE_CLIENT_ID in .env to enable Google login
      </div>
    );
  }

  return (
    <div>
      <div ref={buttonRef}></div>
      {error && <div style={{ color: "red", marginTop: "0.5rem" }}>{error}</div>}
    </div>
  );
}
