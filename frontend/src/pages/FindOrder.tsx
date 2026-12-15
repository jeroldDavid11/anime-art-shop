import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api/client";
import { useConfig } from "../hooks/useConfig";

export default function FindOrder() {
  const navigate = useNavigate();
  const { linkDays } = useConfig();
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [sentTo, setSentTo] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSentTo(null);
    setBusy(true);
    try {
      const res = await api.lookup(email.trim(), code.trim());
      if (res.downloadToken) return navigate(`/download/${res.downloadToken}`);
      if (res.pendingRef) return navigate(`/order/${res.pendingRef}`);
      setSentTo(email.trim());
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card narrow">
      <h1>Find my order</h1>
      <p className="muted">Lost your download link, or did it expire? Get your files back here.</p>

      {error && <div className="alert">{error}</div>}
      {sentTo && (
        <div className="flash">
          If there are paid orders for <strong>{sentTo}</strong>, we've emailed the download links to that address.
          Check your inbox and spam folder.
        </div>
      )}

      <form onSubmit={submit}>
        <label className="field">
          <span>Email you used when buying</span>
          <input type="email" required placeholder="you@email.com" value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Order code <span className="muted small">(optional, e.g. ORD-7KQ2M9XA4B)</span></span>
          <input placeholder="ORD-XXXXXXXXXX" value={code} autoCapitalize="characters" autoComplete="off"
            onChange={(e) => setCode(e.target.value)} />
        </label>
        <button className="btn big" type="submit" disabled={busy}>{busy ? "Searching…" : "Find my files"}</button>
      </form>

      <div className="note">
        <strong>With order code:</strong> your download page opens right away.<br />
        <strong>Email only:</strong> we'll email you the links for all your orders.<br />
        Your order code is in your confirmation email and on your download page. Expired links are renewed for{" "}
        {linkDays} more days.
      </div>
    </section>
  );
}
