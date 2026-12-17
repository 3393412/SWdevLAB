import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import api from "../api/axios";

const PAGE_SIZE = 10;

export default function Restaurant() {
  const [restaurants, setRestaurants] = useState([]);
  const [pageInfo, setPageInfo] = useState(null);
  const [offset, setOffset] = useState(0);
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  useEffect(() => {
    async function init() {
      try {
        // 1. Validate user is logged in (the cookie is HttpOnly, so ask the API)
        const me = await api.get("/api/auth/me");
        setUser(me.data);

        // 2. Fetch restaurants (Lab 6: paginated → res.data.content)
        const res = await api.get("/api/restaurants", {
          params: { offset, pageSize: PAGE_SIZE },
        });
        setRestaurants(res.data.content);
        setPageInfo(res.data.page);
      } catch (error) {
        console.error(error);
        navigate("/login"); // if not authenticated, go to login
      } finally {
        setLoading(false);
      }
    }
    init();
  }, [navigate, offset]);

  async function handleLogout() {
    try {
      await api.post("/api/auth/logout");
    } catch {
      // ignore: we go to the login page anyway
    }
    navigate("/login");
  }

  if (loading) {
    return <div style={{ padding: "2rem" }}>Loading...</div>;
  }

  if (!user) return null;

  // Lab 8 homework: different menus for users and admins
  const isAdmin = user.role === "ROLE_ADMIN";

  return (
    <div style={{ padding: "2rem" }}>
      <h1>Restaurant List</h1>
      <p>
        Welcome, <strong>{user.username}</strong>{" "}
        <span style={{ color: "#666" }}>({isAdmin ? "Admin" : "User"})</span>
      </p>

      <nav style={{ display: "flex", gap: "0.75rem", marginBottom: "1rem" }}>
        {isAdmin && (
          <Link to="/restaurant/add">
            <button>Add Restaurant</button>
          </Link>
        )}
        <button onClick={handleLogout}>Logout</button>
      </nav>

      <table
        border="1"
        cellPadding="8"
        style={{ marginTop: "1rem", borderCollapse: "collapse" }}
      >
        <thead>
          <tr style={{ background: "#eee" }}>
            <th>Name</th>
            <th>Rating</th>
            <th>Location</th>
          </tr>
        </thead>
        <tbody>
          {restaurants.map((r) => (
            <tr key={r.id}>
              <td>{r.name}</td>
              <td>{r.rating}</td>
              <td>{r.location}</td>
            </tr>
          ))}
          {restaurants.length === 0 && (
            <tr>
              <td colSpan="3">No restaurants yet</td>
            </tr>
          )}
        </tbody>
      </table>

      {pageInfo && pageInfo.totalPages > 1 && (
        <div style={{ marginTop: "1rem", display: "flex", gap: "0.75rem", alignItems: "center" }}>
          <button disabled={offset === 0} onClick={() => setOffset(offset - 1)}>
            Previous
          </button>
          <span>
            Page {pageInfo.number + 1} of {pageInfo.totalPages}
          </span>
          <button
            disabled={offset + 1 >= pageInfo.totalPages}
            onClick={() => setOffset(offset + 1)}
          >
            Next
          </button>
        </div>
      )}
    </div>
  );
}
