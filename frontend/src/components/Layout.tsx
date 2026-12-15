import { useEffect, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { api } from "../api/client";
import { useConfig } from "../hooks/useConfig";

/** Top bar + page + footer, shared by every page. */
export default function Layout() {
  const config = useConfig();
  const location = useLocation();
  const navigate = useNavigate();
  const [isAdmin, setIsAdmin] = useState(false);
  const inAdmin = location.pathname.startsWith("/admin");

  useEffect(() => {
    api.me().then((s) => setIsAdmin(s.authenticated)).catch(() => setIsAdmin(false));
  }, [location.pathname]);

  async function logout() {
    await api.logout();
    setIsAdmin(false);
    navigate("/");
  }

  return (
    <>
      {config.mockPayments && (
        <div className="demo-bar">Demo mode: payments are simulated. No real money is charged.</div>
      )}
      <header className="topbar">
        <Link className="brand" to="/">
          <span className="brand-mark">✦</span> {config.shopName}
        </Link>
        <nav>
          <NavLink to="/" end>Shop</NavLink>
          {!isAdmin && <NavLink to="/find-order">Find my order</NavLink>}
          {isAdmin && (
            <>
              <NavLink to="/admin" end>Admin</NavLink>
              <NavLink to="/admin/orders">Orders</NavLink>
              <NavLink to="/admin/transactions">Transactions</NavLink>
              <NavLink to="/admin/emails">Emails</NavLink>
              <NavLink to="/admin/settings">Settings</NavLink>
              <button className="link" onClick={logout}>Log out</button>
            </>
          )}
        </nav>
      </header>
      <main className={inAdmin ? "container wide" : "container"}>
        <Outlet context={{ setIsAdmin }} />
      </main>
      <footer className="footer">
        <nav className="footer-links">
          <Link to="/find-order">Find my order</Link>
        </nav>
        <p>
          Artwork by {config.artistName}. Purchases are personal-use licenses for the files.
        </p>
      </footer>
    </>
  );
}
