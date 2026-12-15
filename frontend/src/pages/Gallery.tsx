import { useState } from "react";
import { api } from "../api/client";
import { matchesText } from "../lib/filters";
import type { DesignSummary } from "../types/api";
import DesignCard from "../components/DesignCard";
import ErrorCard from "../components/ErrorCard";
import Loading from "../components/Loading";
import { useLoad } from "../hooks/useLoad";
import { useRegion } from "../hooks/useRegion";

export default function Gallery() {
  const { data: designs, error, loading } = useLoad(api.listDesigns);
  const { international } = useRegion();
  const [search, setSearch] = useState("");
  const [sort, setSort] = useState<"newest" | "price-low" | "price-high" | "name">("newest");
  const [psdOnly, setPsdOnly] = useState(false);

  const sorters: Record<typeof sort, (a: DesignSummary, b: DesignSummary) => number> = {
    newest: () => 0, // the API already returns newest first
    "price-low": (a, b) => a.price - b.price,
    "price-high": (a, b) => b.price - a.price,
    name: (a, b) => a.title.localeCompare(b.title),
  };
  const shown = (designs ?? [])
    .filter((d) => matchesText(search, d.title, d.characterName) && (!psdOnly || d.pricePsd !== null))
    .sort(sorters[sort]);

  return (
    <>
      <section className="hero">
        <h1>Original anime characters</h1>
        <p>
          Every character pack includes high-res art, wallpapers, a sticker and a print file for your own shirt. Add the
          editable PSD if you like.{" "}
          {international ? "Pay with card or PayPal" : "Pay with GCash, Maya or card"} and download right away.
        </p>
      </section>

      {loading && <Loading />}
      {error && <ErrorCard message={error.message} />}
      {designs && designs.length === 0 && (
        <div className="card center empty"><p>No designs yet. Check back soon!</p></div>
      )}
      {designs && designs.length > 0 && (
        <>
          <div className="shop-filters">
            <input className="filter-search" type="search" placeholder="Search characters…" value={search}
              onChange={(e) => setSearch(e.target.value)} aria-label="Search designs" />
            <select value={sort} onChange={(e) => setSort(e.target.value as typeof sort)} aria-label="Sort">
              <option value="newest">Newest</option>
              <option value="price-low">Price: low to high</option>
              <option value="price-high">Price: high to low</option>
              <option value="name">Name A–Z</option>
            </select>
            <label className="check inline-check">
              <input type="checkbox" checked={psdOnly} onChange={(e) => setPsdOnly(e.target.checked)} />
              <span>Editable PSD available</span>
            </label>
          </div>
          {shown.length === 0 ? (
            <div className="card center empty"><p>No designs match your search.</p></div>
          ) : (
            <div className="grid">
              {shown.map((d) => <DesignCard key={d.id} design={d} />)}
            </div>
          )}
        </>
      )}
    </>
  );
}
