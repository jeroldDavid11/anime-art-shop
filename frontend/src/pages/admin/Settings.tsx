import { useState, type FormEvent } from "react";
import { api } from "../../api/client";
import ErrorCard from "../../components/ErrorCard";
import Loading from "../../components/Loading";
import { useLoad } from "../../hooks/useLoad";
import { fmtDate } from "../../lib/format";

/** Rough strength guide shown while typing (the server only enforces the minimum length). */
function strength(pw: string): { label: string; cls: string } {
  let score = 0;
  if (pw.length >= 12) score++;
  if (pw.length >= 16) score++;
  if (/[a-z]/.test(pw) && /[A-Z]/.test(pw)) score++;
  if (/\d/.test(pw)) score++;
  if (/[^A-Za-z0-9]/.test(pw)) score++;
  if (score <= 2) return { label: "Weak", cls: "weak" };
  if (score <= 3) return { label: "OK", cls: "ok" };
  return { label: "Strong", cls: "strong" };
}

export default function Settings() {
  const { data: account, error, loading, reload } = useLoad(api.account);
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [confirm, setConfirm] = useState("");
  const [show, setShow] = useState(false);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  if (loading && !account) return <Loading />;
  if (error || !account) return <ErrorCard message={error?.message ?? "Could not load settings."} />;
  const min = account.minPasswordLength;
  const s = strength(next);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setMsg(null);
    if (next.length < min) return setMsg({ ok: false, text: `The new password must be at least ${min} characters.` });
    if (next !== confirm) return setMsg({ ok: false, text: "The two new passwords don't match." });
    if (next === current) return setMsg({ ok: false, text: "The new password must be different from the current one." });
    setBusy(true);
    try {
      const res = await api.changePassword(current, next);
      setMsg({ ok: true, text: res.message });
      setCurrent(""); setNext(""); setConfirm("");
      await reload();
    } catch (err) {
      setMsg({ ok: false, text: (err as Error).message });
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <h1>Settings</h1>
      <section className="card narrow-left">
        <h2 style={{ marginTop: 0 }}>Admin password</h2>
        <p className="muted small">
          {account.passwordSource === "env"
            ? <>You're using the <strong>ADMIN_PASSWORD</strong> from your <code>.env</code> file. Change it here to a strong password of your own.</>
            : <>Last changed {fmtDate(account.passwordChangedAt)}. It's stored scrambled (BCrypt), so nobody can read it, not even from the database.</>}
        </p>

        {msg && <div className={msg.ok ? "flash" : "alert"}>{msg.text}</div>}

        <form onSubmit={submit}>
          <label className="field">
            <span>Current password</span>
            <input type={show ? "text" : "password"} required autoComplete="current-password"
              value={current} onChange={(e) => setCurrent(e.target.value)} />
          </label>
          <label className="field">
            <span>New password <span className="muted small">(at least {min} characters)</span></span>
            <input type={show ? "text" : "password"} required minLength={min} maxLength={72} autoComplete="new-password"
              value={next} onChange={(e) => setNext(e.target.value)} />
            {next && <span className={`pw-strength ${s.cls}`}>Strength: {s.label}</span>}
          </label>
          <label className="field">
            <span>Confirm new password</span>
            <input type={show ? "text" : "password"} required autoComplete="new-password"
              value={confirm} onChange={(e) => setConfirm(e.target.value)} />
          </label>
          <label className="check">
            <input type="checkbox" checked={show} onChange={(e) => setShow(e.target.checked)} />
            <span>Show passwords</span>
          </label>
          <button className="btn big" type="submit" disabled={busy}>{busy ? "Saving…" : "Change password"}</button>
        </form>

        <div className="note">
          <strong>Good to know</strong><br />
          • After changing it, every other device logged in as admin is signed out. This one stays logged in.<br />
          • Tip: use 3–4 random words with a number, like <code>Mango-Lamp-Sakura-27</code>.<br />
          • <strong>Forgot it?</strong> In <code>.env</code> set a new <code>ADMIN_PASSWORD</code> and{" "}
          <code>RESET_ADMIN_PASSWORD=true</code>, restart, log in, then set <code>RESET_ADMIN_PASSWORD=false</code> again.
        </div>
      </section>
    </>
  );
}
