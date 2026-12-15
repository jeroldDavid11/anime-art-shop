import type { ReactNode } from "react";

/** A row of filters: search box + dropdowns, with "showing X of Y" and a reset link. */
export default function FilterBar({ children, shown, total, onReset, active }:
  { children: ReactNode; shown: number; total: number; onReset: () => void; active: boolean }) {
  return (
    <div className="filter-bar">
      <div className="filter-fields">{children}</div>
      <div className="filter-meta">
        <span className="muted small">Showing {shown} of {total}</span>
        {active && <button type="button" className="link-btn small" onClick={onReset}>Clear filters</button>}
      </div>
    </div>
  );
}

export function SearchInput({ value, onChange, placeholder }:
  { value: string; onChange: (v: string) => void; placeholder: string }) {
  return (
    <input className="filter-search" type="search" value={value} placeholder={placeholder}
      onChange={(e) => onChange(e.target.value)} aria-label={placeholder} />
  );
}

export function Select<T extends string>({ label, value, onChange, options }:
  { label: string; value: T; onChange: (v: T) => void; options: { value: T; label: string }[] }) {
  return (
    <label className="filter-select">
      <span className="muted small">{label}</span>
      <select value={value} onChange={(e) => onChange(e.target.value as T)}>
        {options.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
      </select>
    </label>
  );
}
