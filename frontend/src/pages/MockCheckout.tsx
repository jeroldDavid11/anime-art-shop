import { useState, type FormEvent } from "react";
import { Navigate, useNavigate, useParams } from "react-router-dom";
import { api } from "../api/client";
import ErrorCard from "../components/ErrorCard";
import Loading from "../components/Loading";
import { useLoad } from "../hooks/useLoad";
import { packLabel, peso } from "../lib/format";

const LOCAL_METHODS = [
  { value: "gcash", label: "GCash" },
  { value: "maya", label: "Maya" },
  { value: "card", label: "Card" },
];
const INTERNATIONAL_METHODS = [{ value: "card", label: "Credit or debit card" }];

/** Fake checkout used while PayMongo keys are not set. In production PayMongo's page replaces this. */
export default function MockCheckout() {
  const { ref = "" } = useParams<{ ref: string }>();
  const navigate = useNavigate();
  const { data: order, error, loading } = useLoad(() => api.mockCheckout(ref), [ref]);
  const [method, setMethod] = useState("gcash");
  const [busy, setBusy] = useState(false);
  const [payError, setPayError] = useState<string | null>(null);

  if (loading) return <Loading />;
  if (error || !order) return <ErrorCard message={error?.message ?? "Order not found."} />;
  if (order.status === "paid") return <Navigate to={`/order/${order.ref}`} replace />;
  const isPaypal = order.provider === "paypal";
  const methods = order.international ? INTERNATIONAL_METHODS : LOCAL_METHODS;

  async function pay(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const status = await api.mockPay(ref, isPaypal ? "paypal" : order!.international ? "card" : method);
      navigate(status.downloadToken ? `/download/${status.downloadToken}` : `/order/${ref}`);
    } catch (err) {
      setPayError((err as Error).message);
      setBusy(false);
    }
  }

  return (
    <section className="card narrow">
      <p className="badge">Test checkout · no real payment</p>
      <h1>Test checkout</h1>
      {payError && <div className="alert">{payError}</div>}
      <div className="summary">
        <div><span className="muted">Item</span><strong>{order.title} ({packLabel(order.withPsd)})</strong></div>
        <div><span className="muted">Order</span><strong>{order.ref}</strong></div>
        <div><span className="muted">Total</span><strong className="price">{peso(order.amount)}</strong></div>
      </div>
      <form onSubmit={pay}>
        {isPaypal ? (
          <p className="muted small">On the real PayPal page the buyer logs in to PayPal (or pays by card) and approves the payment.</p>
        ) : (
          <>
            <p className="muted small">Choose a payment method</p>
            <div className={`methods ${methods.length === 1 ? "one" : ""}`}>
              {methods.map((m) => (
                <label key={m.value} className="method">
                  <input type="radio" name="method" value={m.value}
                    checked={methods.length === 1 || method === m.value} onChange={() => setMethod(m.value)} />
                  <span>{m.label}</span>
                </label>
              ))}
            </div>
          </>
        )}
        <button className="btn big" type="submit" disabled={busy}>
          {`Pay ${peso(order.amount)} (test)`}
        </button>
      </form>
      <p className="muted small center">
        In production this page is replaced by {isPaypal ? "PayPal's" : "PayMongo's"} real checkout.
      </p>
    </section>
  );
}
