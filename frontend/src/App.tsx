import { Route, Routes } from "react-router-dom";
import Layout from "./components/Layout";
import AdminGuard from "./components/AdminGuard";
import Gallery from "./pages/Gallery";
import DesignPage from "./pages/DesignPage";
import MockCheckout from "./pages/MockCheckout";
import OrderPage from "./pages/OrderPage";
import Download from "./pages/Download";
import FindOrder from "./pages/FindOrder";
import NotFound from "./pages/NotFound";
import Login from "./pages/admin/Login";
import Dashboard from "./pages/admin/Dashboard";
import DesignForm from "./pages/admin/DesignForm";
import Orders from "./pages/admin/Orders";
import Transactions from "./pages/admin/Transactions";
import Emails from "./pages/admin/Emails";
import Settings from "./pages/admin/Settings";

/** Every page of the site. The URL decides which page shows. */
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        {/* Shop */}
        <Route index element={<Gallery />} />
        <Route path="design/:slug" element={<DesignPage />} />
        <Route path="mock-checkout/:ref" element={<MockCheckout />} />
        <Route path="order/:ref" element={<OrderPage />} />
        <Route path="download/:token" element={<Download />} />
        <Route path="find-order" element={<FindOrder />} />

        {/* Admin */}
        <Route path="admin/login" element={<Login />} />
        <Route path="admin" element={<AdminGuard />}>
          <Route index element={<Dashboard />} />
          <Route path="designs/new" element={<DesignForm />} />
          <Route path="designs/:id/edit" element={<DesignForm />} />
          <Route path="orders" element={<Orders />} />
          <Route path="transactions" element={<Transactions />} />
          <Route path="emails" element={<Emails />} />
          <Route path="settings" element={<Settings />} />
        </Route>

        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
