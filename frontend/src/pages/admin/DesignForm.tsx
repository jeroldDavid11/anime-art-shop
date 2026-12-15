import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api } from "../../api/client";
import Loading from "../../components/Loading";
import { fileSize } from "../../lib/format";
import type { AdminFile, Tier } from "../../types/api";

interface PackRow {
  key: number;
  label: string;
  tier: Tier;
  file: File | null;
}

const NEW_PRESETS: [string, Tier][] = [
  ["T-shirt print (transparent PNG)", "personal"], ["Phone wallpaper", "personal"], ["Desktop wallpaper", "personal"],
  ["Sticker cutout", "personal"], ["Editable layered file (PSD)", "psd"],
];
let rowKey = 0;
const makeRow = (label = "", tier: Tier = "personal"): PackRow => ({ key: rowKey++, label, tier, file: null });

/** Upload a new design, or edit an existing one (/admin/designs/:id/edit). */
export default function DesignForm() {
  const { id } = useParams<{ id: string }>();
  const editing = id !== undefined;
  const navigate = useNavigate();

  const [loaded, setLoaded] = useState(!editing);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [price, setPrice] = useState("599");
  const [pricePsd, setPricePsd] = useState("299");
  const [characterName, setCharacterName] = useState("");
  const [characterRole, setCharacterRole] = useState("");
  const [characterPersonality, setCharacterPersonality] = useState("");
  const [characterStory, setCharacterStory] = useState("");
  const [active, setActive] = useState(true);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [existingFiles, setExistingFiles] = useState<AdminFile[]>([]);
  const [artwork, setArtwork] = useState<File | null>(null);
  const [rows, setRows] = useState<PackRow[]>(() => (editing ? [makeRow()] : NEW_PRESETS.map(([l, t]) => makeRow(l, t))));
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!editing) return;
    api.adminDesign(Number(id))
      .then(({ design, files }) => {
        setTitle(design.title);
        setDescription(design.description);
        setPrice(String(design.price));
        setPricePsd(design.pricePsd === null ? "" : String(design.pricePsd));
        setCharacterName(design.characterName ?? "");
        setCharacterRole(design.characterRole ?? "");
        setCharacterPersonality(design.characterPersonality ?? "");
        setCharacterStory(design.characterStory ?? "");
        setActive(design.active);
        setPreviewUrl(design.previewUrl);
        setExistingFiles(files);
        setLoaded(true);
      })
      .catch((e: Error) => { setError(e.message); setLoaded(true); });
  }, [editing, id]);

  if (!loaded) return <Loading />;

  const updateRow = (key: number, patch: Partial<PackRow>) =>
    setRows((rs) => rs.map((r) => (r.key === key ? { ...r, ...patch } : r)));

  async function removeFile(f: AdminFile) {
    if (!window.confirm(`Remove "${f.label}" from this pack?`)) return;
    try {
      await api.deleteFile(f.id);
      setExistingFiles((fs) => fs.filter((x) => x.id !== f.id));
    } catch (err) {
      setError((err as Error).message);
    }
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (!editing && !artwork) return setError("Please choose the main artwork.");
    const addingPsd = rows.some((r) => r.file && r.tier === "psd");
    const hasPsd = existingFiles.some((f) => f.tier === "psd") || addingPsd;
    if (pricePsd.trim() !== "" && !hasPsd)
      return setError("You set a PSD add-on price but no PSD file. Add the PSD file (marked \"PSD add-on\") or clear the PSD price.");
    const form = new FormData();
    form.append("title", title);
    form.append("description", description);
    form.append("price", price);
    form.append("pricePsd", pricePsd);
    form.append("characterName", characterName);
    form.append("characterRole", characterRole);
    form.append("characterPersonality", characterPersonality);
    form.append("characterStory", characterStory);
    if (editing) form.append("active", String(active));
    if (artwork) form.append("artwork", artwork);
    rows.forEach((r, i) => {
      if (!r.file) return;
      form.append(`file_${i}`, r.file);
      form.append(`label_${i}`, r.label);
      form.append(`tier_${i}`, r.tier);
    });

    setBusy(true);
    try {
      const saved = editing ? await api.updateDesign(Number(id), form) : await api.createDesign(form);
      navigate("/admin", { state: { flash: `Saved "${saved.title}".` } });
    } catch (err) {
      setError((err as Error).message);
      setBusy(false);
    }
  }

  return (
    <>
      <Link className="back" to="/admin">← Back to designs</Link>
      <section className="card">
        <h1>{editing ? "Edit character" : "Upload a new character"}</h1>
        {error && <div className="alert">{error}</div>}

        <form onSubmit={submit}>
          {!editing ? (
            <label className="field">
              <span>Main artwork (PNG, JPG or WEBP). A watermarked preview is made automatically; the full file goes into the pack.</span>
              <input type="file" accept=".png,.jpg,.jpeg,.webp" required onChange={(e) => setArtwork(e.target.files?.[0] ?? null)} />
            </label>
          ) : (
            previewUrl && (
              <div className="current-preview"><img src={previewUrl} alt="" /><span className="muted small">Current preview</span></div>
            )
          )}

          <label className="field">
            <span>Title</span>
            <input required maxLength={80} value={title} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <label className="field">
            <span>Description</span>
            <textarea rows={3} maxLength={1000} value={description} onChange={(e) => setDescription(e.target.value)} />
          </label>
          <div className="two">
            <label className="field">
              <span>Character pack price (₱)</span>
              <input type="number" min={20} required value={price} onChange={(e) => setPrice(e.target.value)} />
            </label>
            <label className="field">
              <span>Editable PSD add-on (₱) · leave empty if no PSD</span>
              <input type="number" min={20} value={pricePsd} onChange={(e) => setPricePsd(e.target.value)} />
            </label>
          </div>

          <h2>Character profile <span className="muted small">(optional, shown on the design page)</span></h2>
          <div className="two">
            <label className="field">
              <span>Character name</span>
              <input maxLength={80} placeholder="e.g. Hana" value={characterName} onChange={(e) => setCharacterName(e.target.value)} />
            </label>
            <label className="field">
              <span>Role</span>
              <input maxLength={120} placeholder="e.g. Guardian of the last sakura tree" value={characterRole}
                onChange={(e) => setCharacterRole(e.target.value)} />
            </label>
          </div>
          <label className="field">
            <span>Personality</span>
            <input maxLength={300} placeholder="e.g. Cheerful, stubborn, secretly afraid of the dark" value={characterPersonality}
              onChange={(e) => setCharacterPersonality(e.target.value)} />
          </label>
          <label className="field">
            <span>Short story</span>
            <textarea rows={4} maxLength={3000} placeholder="A few sentences about who they are in your anime."
              value={characterStory} onChange={(e) => setCharacterStory(e.target.value)} />
          </label>

          {editing && (
            <>
              <label className="check">
                <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} />
                <span>Show in shop</span>
              </label>
              <h2>Files in this pack</h2>
              <ul className="dl-list">
                {existingFiles.map((f) => (
                  <li key={f.id}>
                    <div>
                      <strong>{f.label}</strong>
                      <span className="muted small">
                        {f.originalName} · {fileSize(f.size)} · {f.tier === "psd" ? "PSD add-on" : "character pack"}
                      </span>
                    </div>
                    <button type="button" className="btn ghost danger" onClick={() => removeFile(f)}>Remove</button>
                  </li>
                ))}
              </ul>
            </>
          )}

          <h2>{editing ? "Add more files" : "Pack files"}</h2>
          <p className="muted small">
            "Character pack" files go to every buyer. Mark your editable layered PSD file as "PSD add-on": only buyers who
            add the PSD get it.
          </p>
          <div className="pack-rows">
            {rows.map((r) => (
              <div className="pack-row" key={r.key}>
                <input placeholder="Label, e.g. Phone wallpaper" value={r.label}
                  onChange={(e) => updateRow(r.key, { label: e.target.value })} />
                <input type="file" onChange={(e) => updateRow(r.key, { file: e.target.files?.[0] ?? null })} />
                <select value={r.tier} onChange={(e) => updateRow(r.key, { tier: e.target.value as Tier })}>
                  <option value="personal">Character pack</option>
                  <option value="psd">PSD add-on</option>
                </select>
                <button type="button" className="btn ghost danger" aria-label="Remove row"
                  onClick={() => setRows((rs) => rs.filter((x) => x.key !== r.key))}>✕</button>
              </div>
            ))}
          </div>
          <button type="button" className="btn ghost" onClick={() => setRows((rs) => [...rs, makeRow()])}>+ Add another file</button>

          <button className="btn big" type="submit" disabled={busy}>
            {busy ? "Uploading…" : editing ? "Save changes" : "Publish character"}
          </button>
        </form>
      </section>
    </>
  );
}
