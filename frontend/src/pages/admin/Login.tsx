import { useState, type FormEvent } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { api } from "../../api/client";

export default function Login() {
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? "/admin";
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.login(password);
      navigate(from, { replace: true });
    } catch (err) {
      setError((err as Error).message);
      setBusy(false);
    }
  }

  return (
    <section className="card narrow">
      <h1>Admin login</h1>
      {error && <div className="alert">{error}</div>}
      <form onSubmit={submit}>
        <label className="field">
          <span>Password</span>
          <input type="password" required autoFocus value={password} onChange={(e) => setPassword(e.target.value)} />
        </label>
        <button className="btn big" type="submit" disabled={busy}>Log in</button>
      </form>
    </section>
  );
}
