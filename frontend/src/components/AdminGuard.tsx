import { useEffect, useState } from "react";
import { Navigate, Outlet, useLocation } from "react-router-dom";
import { api } from "../api/client";
import Loading from "./Loading";

/** Shows admin pages only when logged in; otherwise sends you to the login page. */
export default function AdminGuard() {
  const [state, setState] = useState<"checking" | "in" | "out">("checking");
  const location = useLocation();

  useEffect(() => {
    api.me().then((s) => setState(s.authenticated ? "in" : "out")).catch(() => setState("out"));
  }, [location.pathname]);

  if (state === "checking") return <Loading />;
  if (state === "out") return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />;
  return <Outlet />;
}
