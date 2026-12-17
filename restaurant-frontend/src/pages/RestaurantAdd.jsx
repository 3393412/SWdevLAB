import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../api/axios";

function errorText(err, fallback) {
  const data = err.response?.data;
  if (err.response?.status === 403) return "Only admins can add restaurants.";
  if (data && typeof data === "object") return Object.values(data).join(" · ");
  if (typeof data === "string" && data) return data;
  return fallback;
}

export default function RestaurantAdd() {
  const [name, setName] = useState("");
  const [rating, setRating] = useState("");
  const [location, setLocation] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  // Only admins see this page. The API enforces it too (403) — this is just UX.
  useEffect(() => {
    api
      .get("/api/auth/me")
      .then((me) => {
        if (me.data.role !== "ROLE_ADMIN") navigate("/restaurant");
      })
      .catch(() => navigate("/login"));
  }, [navigate]);

  async function handleRestaurantAdd(e) {
    e.preventDefault();
    setError("");
    setLoading(true);
    try {
      await api.post("/api/restaurants", {
        name,
        rating: Number(rating),
        location,
      });
      navigate("/restaurant");
    } catch (err) {
      console.error(err);
      setError(errorText(err, "Adding a restaurant failed. Please try again."));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div style={{ padding: "2rem", maxWidth: 400, margin: "0 auto" }}>
      <h1>Add Restaurant</h1>
      <form
        onSubmit={handleRestaurantAdd}
        style={{ display: "flex", flexDirection: "column", gap: "0.75rem" }}
      >
        <input
          type="text"
          placeholder="Name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          required
        />
        <input
          type="number"
          placeholder="Rating (1-5)"
          min="1"
          max="5"
          step="0.1"
          value={rating}
          onChange={(e) => setRating(e.target.value)}
          required
        />
        <input
          type="text"
          placeholder="Location"
          value={location}
          onChange={(e) => setLocation(e.target.value)}
          required
        />
        <button type="submit" disabled={loading}>
          {loading ? "Adding Restaurant…" : "Add Restaurant"}
        </button>
        {error && <div style={{ color: "red" }}>{error}</div>}
      </form>
      <p style={{ marginTop: "1rem" }}>
        <Link to="/restaurant">Back to list</Link>
      </p>
    </div>
  );
}
