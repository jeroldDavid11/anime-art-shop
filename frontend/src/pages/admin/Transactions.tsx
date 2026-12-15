import { useState } from "react";
import { api } from "../../api/client";
import ErrorCard from "../../components/ErrorCard";
import FilterBar, { SearchInput, Select } from "../../components/FilterBar";
import Loading from "../../components/Loading";
import StatCard from "../../components/StatCard";
import { useLoad } from "../../hooks/useLoad";
import { DATE_RANGES, downloadCsv, inDateRange, matchesText, type DateRange } from "../../lib/filters";
import { fmtDate, methodLabel, peso } from "../../lib/format";
import type { PaymentRow } from "../../types/api";

type MethodFilter = "all" | "gcash" | "maya" | "card" | "paypal" | "none";
type LicenseFilter = "all" | "pack" | "psd";
type KindFilter = "all" | "real" | "test";

const METHOD_OPTIONS: { value: MethodFilter; label: string }[] = [
  { value: "all", label: "Any method" }, { value: "gcash", label: "GCash" }, { value: "maya", label: "Maya" },
  { value: "card", label: "Card" }, { value: "paypal", label: "PayPal" }, { value: "none", label: "Not recorded" },
];
const LICENSE_OPTIONS: { value: LicenseFilter; label: string }[] = [
  { value: "all", label: "Any" }, { value: "pack", label: "Pack only" }, { value: "psd", label: "Pack + PSD" },
];
const KIND_OPTIONS: { value: KindFilter; label: string }[] = [
  { value: "all", label: "Real + test" }, { value: "real", label: "Real payments" }, { value: "test", label: "Test payments" },
];

function methodMatches(t: PaymentRow, m: MethodFilter): boolean {
  if (m === "all") return true;
  if (m === "none") return t.method === null;
  if (m === "maya") return t.method === "maya" || t.method === "paymaya";
  return t.method === m;
}

export default function Transactions() {
  const { data: report, error, loading } = useLoad(api.transactions);
  const [search, setSearch] = useState("");
  const [method, setMethod] = useState<MethodFilter>("all");
  const [license, setLicense] = useState<LicenseFilter>("all");
  const [kind, setKind] = useState<KindFilter>("all");
  const [range, setRange] = useState<DateRange>("all");

  if (loading) return <Loading />;
  if (error || !report) return <ErrorCard message={error?.message ?? "Could not load transactions."} />;

  const shown = report.items.filter((t) =>
    matchesText(search, t.ref, t.email, t.title, t.providerRef) &&
    methodMatches(t, method) &&
    (license === "all" || (license === "psd") === t.withPsd) &&
    (kind === "all" || (kind === "test" ? t.provider === "mock" : t.provider !== "mock")) &&
    inDateRange(t.createdAt, range));
  const filtersActive = search !== "" || method !== "all" || license !== "all" || kind !== "all" || range !== "all";
  const reset = () => { setSearch(""); setMethod("all"); setLicense("all"); setKind("all"); setRange("all"); };

  // Totals follow the filters, so you can see e.g. "GCash, last 30 days".
  const total = shown.reduce((sum, t) => sum + t.amount, 0);
  const byMethod = new Map<string, { count: number; amount: number }>();
  for (const t of shown) {
    const key = methodLabel(t.method);
    const m = byMethod.get(key) ?? { count: 0, amount: 0 };
    byMethod.set(key, { count: m.count + 1, amount: m.amount + t.amount });
  }

  function exportCsv() {
    downloadCsv(`transactions-${new Date().toISOString().slice(0, 10)}${filtersActive ? "-filtered" : ""}.csv`,
      ["Date", "Order", "Design", "Bought", "Buyer email", "Method", "Amount (PHP)", "Provider", "Provider reference"],
      shown.map((t) => [fmtDate(t.createdAt), t.ref, t.title, t.withPsd ? "Pack + PSD" : "Pack", t.email, methodLabel(t.method), t.amount,
                        t.provider, t.providerRef]));
  }

  return (
    <>
      <div className="admin-head">
        <h1>Transactions</h1>
        <div className="row-actions">
          <button className="btn ghost" onClick={exportCsv} disabled={shown.length === 0}>
            {filtersActive ? "Download filtered CSV" : "Download CSV"}
          </button>
        </div>
      </div>

      <FilterBar shown={shown.length} total={report.items.length} active={filtersActive} onReset={reset}>
        <SearchInput value={search} onChange={setSearch} placeholder="Search order, email, design, reference…" />
        <Select label="Payment" value={method} onChange={setMethod} options={METHOD_OPTIONS} />
        <Select label="Bought" value={license} onChange={setLicense} options={LICENSE_OPTIONS} />
        <Select label="Type" value={kind} onChange={setKind} options={KIND_OPTIONS} />
        <Select label="Paid" value={range} onChange={setRange} options={DATE_RANGES} />
      </FilterBar>

      <div className="stats four">
        <StatCard label={filtersActive ? "Total (filtered)" : "Total received"} value={peso(total)}
          note={`${shown.length} payment${shown.length === 1 ? "" : "s"}`} />
        {[...byMethod.entries()].map(([name, m]) => (
          <StatCard key={name} label={name} value={peso(m.amount)} note={`${m.count} payment${m.count === 1 ? "" : "s"}`} />
        ))}
      </div>

      {shown.length === 0 ? (
        <div className="card center empty">
          <p>{report.items.length === 0 ? "No payments yet. Every successful payment is saved here." : "No payments match these filters."}</p>
        </div>
      ) : (
        <>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Date</th><th>Order</th><th>Design</th><th>Bought</th><th>Buyer</th><th>Method</th><th>Amount</th><th>Reference</th></tr>
              </thead>
              <tbody>
                {shown.map((t) => (
                  <tr key={t.id}>
                    <td className="nowrap">{fmtDate(t.createdAt)}</td>
                    <td><strong>{t.ref}</strong></td>
                    <td>{t.title}</td>
                    <td>{t.withPsd ? <span className="tag psd">+ PSD</span> : "Pack"}</td>
                    <td>{t.email}</td>
                    <td>{methodLabel(t.method)}</td>
                    <td className="nowrap"><strong>{peso(t.amount)}</strong></td>
                    <td className="small">{t.providerRef ?? "–"}<br />
                      <span className="muted">{t.provider === "mock" ? "test payment" : t.provider}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="muted small">
            Test payments (mock mode) are marked "test payment". Real payments show their PayMongo or PayPal reference.
          </p>
        </>
      )}
    </>
  );
}
