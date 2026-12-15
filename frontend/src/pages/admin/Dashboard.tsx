import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { api } from "../../api/client";
import ErrorCard from "../../components/ErrorCard";
import FilterBar, { SearchInput, Select } from "../../components/FilterBar";
import Loading from "../../components/Loading";
import StatCard from "../../components/StatCard";
import { useLoad } from "../../hooks/useLoad";
import { matchesText } from "../../lib/filters";
import { fmtDate, peso } from "../../lib/format";
import type { AdminDesign, Stats } from "../../types/api";

type StatusFilter = "all" | "live" | "hidden" | "unsold";
type LicenseFilter = "all" | "psd" | "no-psd";
type SortKey = "newest" | "oldest" | "best" | "price-low" | "price-high" | "name";
const STATUS_OPTIONS: { value: StatusFilter; label: string }[] = [
  { value: "all", label: "All packs" }, { value: "live", label: "Live in shop" },
  { value: "hidden", label: "Hidden" }, { value: "unsold", label: "Not sold yet" },
];
const LICENSE_OPTIONS: { value: LicenseFilter; label: string }[] = [
  { value: "all", label: "Any" }, { value: "psd", label: "Has PSD add-on" },
  { value: "no-psd", label: "No PSD add-on" },
];
const SORT_OPTIONS: { value: SortKey; label: string }[] = [
  { value: "newest", label: "Newest first" }, { value: "oldest", label: "Oldest first" },
  { value: "best", label: "Best selling" }, { value: "price-low", label: "Price: low to high" },
  { value: "price-high", label: "Price: high to low" }, { value: "name", label: "Name A–Z" },
];
const SORTERS: Record<SortKey, (a: AdminDesign, b: AdminDesign) => number> = {
  newest: (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id,
  oldest: (a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id,
  best: (a, b) => b.sales - a.sales,
  "price-low": (a, b) => a.price - b.price,
  "price-high": (a, b) => b.price - a.price,
  name: (a, b) => a.title.localeCompare(b.title),
};

export default function Dashboard() {
  const { data, error, loading, reload } = useLoad(
    () => Promise.all([api.stats(), api.adminDesigns()]).then(([stats, designs]) => ({ stats, designs })),
  );
  const location = useLocation();
  const [flash, setFlash] = useState<string | null>((location.state as { flash?: string } | null)?.flash ?? null);
  const [busy, setBusy] = useState(false);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState<StatusFilter>("all");
  const [license, setLicense] = useState<LicenseFilter>("all");
  const [sort, setSort] = useState<SortKey>("newest");

  if (loading && !data) return <Loading />;
  if (error || !data) return <ErrorCard message={error?.message ?? "Could not load the dashboard."} />;
  const { stats, designs } = data;

  async function act(fn: () => Promise<{ message: string }>, confirmText?: string) {
    if (confirmText && !window.confirm(confirmText)) return;
    setBusy(true);
    try {
      const res = await fn();
      setFlash(res.message);
      await reload();
    } catch (err) {
      setFlash((err as Error).message);
    } finally {
      setBusy(false);
    }
  }

  const hasSamples = designs.some((d) => d.slug.startsWith("sample-"));
  const shownDesigns = designs
    .filter((d) =>
      matchesText(search, d.title, d.description, d.slug, d.characterName) &&
      (status === "all" || (status === "live" ? d.active : status === "hidden" ? !d.active : d.sales === 0)) &&
      (license === "all" || (license === "psd" ? d.pricePsd !== null : d.pricePsd === null)))
    .sort(SORTERS[sort]);
  const designFiltersActive = search !== "" || status !== "all" || license !== "all" || sort !== "newest";
  const resetDesignFilters = () => { setSearch(""); setStatus("all"); setLicense("all"); setSort("newest"); };

  return (
    <>
      <div className="admin-head">
        <h1>Dashboard</h1>
        <div className="row-actions">
          <button className="btn ghost" disabled={busy} onClick={() => act(api.addSampleData)}
            title="Adds sample designs and orders that aren't there yet">
            {busy ? "Working…" : "+ Add sample data"}
          </button>
          {hasSamples && (
            <button className="btn ghost danger" disabled={busy}
              onClick={() => act(api.clearSampleData, "Remove all sample designs and their orders? Your own designs stay.")}>
              Remove sample data
            </button>
          )}
          <Link className="btn" to="/admin/designs/new">+ Upload design</Link>
        </div>
      </div>

      {flash && <div className="flash">{flash}</div>}
      <StatsRow stats={stats} />

      <h2>Top sellers</h2>
      {stats.topSellers.length === 0 ? (
        <div className="card center empty small"><p>No sales yet. Your best-selling designs will show here.</p></div>
      ) : (
        <div className="rows">
          {stats.topSellers.map((t, i) => (
            <div className="row" key={t.id}>
              <span className="rank">#{i + 1}</span>
              <img src={t.previewUrl} alt="" />
              <div className="row-main">
                <strong>{t.title} {!t.active && <span className="tag off">Hidden</span>}</strong>
                <span className="muted small">{t.sales} sold · {t.packOnly} pack only · {t.withPsd} with PSD</span>
                <div className="bar"><span style={{ width: `${Math.round((t.sales / stats.topSellers[0].sales) * 100)}%` }} /></div>
              </div>
              <strong className="price">{peso(t.revenue)}</strong>
            </div>
          ))}
        </div>
      )}

      <h2 style={{ marginTop: "2rem" }}>Art packs</h2>
      {designs.length > 0 && (
        <FilterBar shown={shownDesigns.length} total={designs.length} active={designFiltersActive} onReset={resetDesignFilters}>
          <SearchInput value={search} onChange={setSearch} placeholder="Search title, character, description…" />
          <Select label="Status" value={status} onChange={setStatus} options={STATUS_OPTIONS} />
          <Select label="PSD add-on" value={license} onChange={setLicense} options={LICENSE_OPTIONS} />
          <Select label="Sort" value={sort} onChange={setSort} options={SORT_OPTIONS} />
        </FilterBar>
      )}
      {designs.length === 0 ? (
        <div className="card center empty"><p>No designs yet. Upload your first one, or add sample data to try things out.</p></div>
      ) : shownDesigns.length === 0 ? (
        <div className="card center empty"><p>No art packs match these filters.</p></div>
      ) : (
        <div className="rows">
          {shownDesigns.map((d) => (
            <DesignRow key={d.id} d={d} onDelete={() =>
              act(() => api.deleteDesign(d.id), "Delete this design? If it has orders it will be hidden instead.")} />
          ))}
        </div>
      )}
    </>
  );
}

function StatsRow({ stats }: { stats: Stats }) {
  return (
    <div className="stats four">
      <StatCard label="Designs uploaded" value={stats.uploads}
        note={`${stats.live} live · ${stats.hidden} hidden · ${stats.files} files`} />
      <StatCard label="Uploaded last 30 days" value={stats.uploads30} note="new designs" />
      <StatCard label="Sales" value={stats.sales} note={`${stats.pending} unpaid · ${stats.activeLinks} active links`} />
      <StatCard label="Revenue" value={peso(stats.revenue)} note={`${peso(stats.revenue30)} last 30 days`} />
    </div>
  );
}

function DesignRow({ d, onDelete }: { d: AdminDesign; onDelete: () => void }) {
  return (
    <div className="row">
      <img src={d.previewUrl} alt="" />
      <div className="row-main">
        <strong>{d.title}{d.characterName && <span className="muted small"> · {d.characterName}</span>}</strong>
        <span className="muted small">
          {peso(d.price)} pack{d.pricePsd !== null && <> · +{peso(d.pricePsd)} PSD</>}
          {" "}· {d.fileCount} files · {d.sales} sold · uploaded {fmtDate(d.createdAt, false)}
        </span>
        {!d.active && <span className="tag off">Hidden</span>}
      </div>
      <div className="row-actions">
        {d.active && <Link className="btn ghost" to={`/design/${d.slug}`} target="_blank">View</Link>}
        <Link className="btn ghost" to={`/admin/designs/${d.id}/edit`}>Edit</Link>
        <button className="btn ghost danger" onClick={onDelete}>Delete</button>
      </div>
    </div>
  );
}
