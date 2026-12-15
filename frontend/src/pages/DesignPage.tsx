import { useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api } from "../api/client";
import CharacterProfileCard from "../components/CharacterProfileCard";
import ErrorCard from "../components/ErrorCard";
import Loading from "../components/Loading";
import PaymentOptions from "../components/PaymentOptions";
import { useConfig } from "../hooks/useConfig";
import { useLoad } from "../hooks/useLoad";
import { useRegion } from "../hooks/useRegion";
import { peso } from "../lib/format";
import type { Provider } from "../types/api";

export default function DesignPage() {
  const { slug = "" } = useParams<{ slug: string }>();
  const { data: design, error, loading } = useLoad(() => api.getDesign(slug), [slug]);

  const [withPsd, setWithPsd] = useState(false);
  const [email, setEmail] = useState("");
  const [agree, setAgree] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const { paypalAvailable } = useConfig();
  const { international, detectedCountry, setInternational } = useRegion();
  const [intlProvider, setIntlProvider] = useState<Provider | null>(null);
  // Philippines -> always PayMongo (GCash/Maya/card). Abroad -> PayPal by default when available.
  const provider: Provider = !international ? "paymongo" : intlProvider ?? (paypalAvailable ? "paypal" : "paymongo");

  if (loading) return <Loading />;
  if (error || !design) return <ErrorCard message={error?.message ?? "Design not found."} />;

  const packFiles = design.files.filter((f) => f.tier === "personal");
  const psdFiles = design.files.filter((f) => f.tier === "psd");
  const psdOffered = design.pricePsd !== null;
  const total = design.price + (withPsd && design.pricePsd !== null ? design.pricePsd : 0);

  async function buy(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) return setFormError("Please enter a valid email address.");
    if (!agree) return setFormError("Please confirm this is for personal use.");
    setBusy(true);
    try {
      const res = await api.checkout({ slug, withPsd: withPsd && psdOffered, email: email.trim(), agree, provider, international });
      window.location.href = res.redirectUrl; // PayMongo / PayPal checkout (or the mock checkout page)
    } catch (err) {
      setFormError((err as Error).message);
      setBusy(false);
    }
  }

  return (
    <>
      <Link className="back" to="/">← All characters</Link>
      <div className="product">
        <div>
          <div className="product-img"><img src={design.previewUrl} alt={`${design.title} preview`} /></div>
          <CharacterProfileCard character={design.character} />
        </div>

        <div className="product-info">
          <p className="eyebrow">Original character</p>
          <h1>{design.title}</h1>
          {design.description && <p className="muted pre">{design.description}</p>}
          {formError && <div className="alert">{formError}</div>}

          <form className="buy" onSubmit={buy}>
            <div className="tier static">
              <div>
                <div className="tier-head"><strong>Character pack</strong><span className="price">{peso(design.price)}</span></div>
                <p className="muted small">For your own wallpapers, phone, stickers and your own shirt.</p>
                <ul className="files">{packFiles.map((f) => <li key={f.id}>{f.label}</li>)}</ul>
              </div>
            </div>

            {psdOffered && (
              <label className={`tier addon ${withPsd ? "on" : ""}`}>
                <input type="checkbox" checked={withPsd} onChange={(e) => setWithPsd(e.target.checked)} />
                <div>
                  <div className="tier-head">
                    <strong>Add the editable layered file (PSD)</strong>
                    <span className="price">+{peso(design.pricePsd!)}</span>
                  </div>
                  <p className="muted small">Separate layers so you can change colors, background and details. Personal use.</p>
                  {psdFiles.length > 0 && <ul className="files">{psdFiles.map((f) => <li key={f.id}>{f.label}</li>)}</ul>}
                </div>
              </label>
            )}

            <div className="total-line">
              <span>Total</span>
              <strong className="price">{peso(total)}</strong>
            </div>

            <label className="field">
              <span>Email (we'll show and email your download link right after payment)</span>
              <input type="email" required placeholder="you@email.com" value={email}
                onChange={(e) => setEmail(e.target.value)} />
            </label>

            <label className="check">
              <input type="checkbox" checked={agree} onChange={(e) => setAgree(e.target.checked)} />
              <span>
                I understand this pack is for personal use only.
              </span>
            </label>

            <PaymentOptions international={international} detectedCountry={detectedCountry}
              paypalAvailable={paypalAvailable} provider={provider}
              onProvider={setIntlProvider} onRegion={setInternational} />

            <button className="btn big" type="submit" disabled={busy}>
              {busy ? "Starting checkout…" : provider === "paypal" ? `Continue to PayPal · ${peso(total)}` : `Buy now · ${peso(total)}`}
            </button>
          </form>
        </div>
      </div>
    </>
  );
}
