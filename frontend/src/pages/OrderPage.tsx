import { useEffect, useState } from "react";
import { Link, Navigate, useParams } from "react-router-dom";
import { api } from "../api/client";
import ErrorCard from "../components/ErrorCard";
import Loading from "../components/Loading";
import type { OrderStatus } from "../types/api";

/** Where PayMongo sends the buyer after paying. Checks every 4 seconds until the payment is confirmed. */
export default function OrderPage() {
  const { ref = "" } = useParams<{ ref: string }>();
  const [order, setOrder] = useState<OrderStatus | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let stop = false;
    let timer: number | undefined;
    const check = () =>
      api.orderStatus(ref)
        .then((o) => {
          if (stop) return;
          setOrder(o);
          if (o.status !== "paid") timer = window.setTimeout(check, 4000);
        })
        .catch((e: Error) => !stop && setError(e.message));
    void check();
    return () => { stop = true; window.clearTimeout(timer); };
  }, [ref]);

  if (error) return <ErrorCard message={error} />;
  if (!order) return <Loading />;
  if (order.status === "paid" && order.downloadToken) return <Navigate to={`/download/${order.downloadToken}`} replace />;

  return (
    <section className="card narrow center">
      <h1>Confirming your payment…</h1>
      <p>Order <strong>{order.ref}</strong> for <strong>{order.title}</strong>.</p>
      <p className="muted">This page checks by itself. Your download unlocks as soon as the payment is confirmed.</p>
      <p className="muted small">Didn't finish paying? <Link to={`/design/${order.slug}`}>Go back to the design</Link>.</p>
    </section>
  );
}
