import { useState } from "react";
import { api } from "../../api/client";
import ErrorCard from "../../components/ErrorCard";
import Loading from "../../components/Loading";
import { useConfig } from "../../hooks/useConfig";
import { useLoad } from "../../hooks/useLoad";
import FilterBar, { SearchInput, Select } from "../../components/FilterBar";
import { DATE_RANGES, inDateRange, matchesText, type DateRange } from "../../lib/filters";
import { fmtDate, methodLabel, peso } from "../../lib/format";
import type { AdminOrder } from "../../types/api";

type LicenseFilter = "all" | "pack" | "psd";
type MethodFilter = "all" | "gcash" | "maya" | "card" | "paypal";
const METHOD_OPTIONS: { value: MethodFilter; label: string }[] = [
  { value: "all", label: "Any method" }, { value: "gcash", label: "GCash" }, { value: "maya", label: "Maya" },
  { value: "card", label: "Card" }, { value: "paypal", label: "PayPal" },
];
const LICENSE_OPTIONS: { value: LicenseFilter; label: string }[] = [
  { value: "all", label: "Any" }, { value: "pack", label: "Pack only" }, { value: "psd", label: "Pack + PSD" },
];
/** Pending orders have no method yet, so PayPal orders are matched by provider too. */
function methodMatches(o: AdminOrder, m: MethodFilter): boolean {
  if (m === "all") return true;
  if (m === "paypal") return o.method === "paypal" || (o.method === null && o.provider === "paypal");
  if (m === "maya") return o.method === "maya" || o.method === "paymaya";
  return o.method === m;
}

type Filter = "all" | "new" | "pending" | "soon" | "expired" | "active" | "intl";
const DAY = 86_400_000;

/** Which group an order belongs to, worked out from its status and link expiry. */
function groupOf(o: AdminOrder, now: number): Exclude<Filter, "all" | "new" | "intl"> {
  if (o.status !== "paid") return "pending";
  const left = o.tokenExpires ? new Date(o.tokenExpires).getTime() - now : -1;
  if (left <= 0) return "expired";
  if (left < DAY) return "soon";
  return "active";
}
const isNew = (o: AdminOrder, now: number) => now - new Date(o.createdAt).getTime() < DAY;

const FILTERS: { key: Filter; label: string }[] = [
  { key: "all", label: "All" },
  { key: "new", label: "New today" },
  { key: "pending", label: "Pending" },
  { key: "soon", label: "Expiring soon" },
  { key: "expired", label: "Expired" },
  { key: "active", label: "Active" },
  { key: "intl", label: "International" },
];

export default function Orders() {
  const { data: orders, error, loading, reload } = useLoad(api.adminOrders);
  const { linkDays } = useConfig();
  const [flash, setFlash] = useState<string | null>(null);
  const [filter, setFilter] = useState<Filter>("all");
  const [search, setSearch] = useState("");
  const [license, setLicense] = useState<LicenseFilter>("all");
  const [method, setMethod] = useState<MethodFilter>("all");
  const [range, setRange] = useState<DateRange>("all");

  async function act(fn: () => Promise<{ message: string }>) {
    try {
      setFlash((await fn()).message);
      await reload();
    } catch (err) {
      setFlash((err as Error).message);
    }
  }

  if (loading && !orders) return <Loading />;
  if (error || !orders) return <ErrorCard message={error?.message ?? "Could not load orders."} />;

  const now = Date.now();
  const matches = (o: AdminOrder, f: Filter) =>
    f === "all" || (f === "new" ? isNew(o, now) : f === "intl" ? o.international : groupOf(o, now) === f);
  // Search + dropdowns first; the status buttons then count within that result.
  const base = orders.filter((o) =>
    matchesText(search, o.ref, o.email, o.title, o.country) &&
    (license === "all" || (license === "psd") === o.withPsd) &&
    methodMatches(o, method) &&
    inDateRange(o.createdAt, range, now));
  const shown = base.filter((o) => matches(o, filter));
  const filtersActive = search !== "" || license !== "all" || method !== "all" || range !== "all" || filter !== "all";
  const reset = () => { setSearch(""); setLicense("all"); setMethod("all"); setRange("all"); setFilter("all"); };

  return (
    <>
      <h1>Orders</h1>
      {flash && <div className="flash">{flash}</div>}
      <FilterBar shown={shown.length} total={orders.length} active={filtersActive} onReset={reset}>
        <SearchInput value={search} onChange={setSearch} placeholder="Search order code, email, design…" />
        <Select label="Bought" value={license} onChange={setLicense} options={LICENSE_OPTIONS} />
        <Select label="Payment" value={method} onChange={setMethod} options={METHOD_OPTIONS} />
        <Select label="Ordered" value={range} onChange={setRange} options={DATE_RANGES} />
      </FilterBar>
      <div className="chips">
        {FILTERS.map((f) => (
          <button key={f.key} className={`chip ${filter === f.key ? "on" : ""} chip-${f.key}`} onClick={() => setFilter(f.key)}>
            {f.label} <span className="count">{base.filter((o) => matches(o, f.key)).length}</span>
          </button>
        ))}
      </div>
      {shown.length === 0 ? (
        <div className="card center empty"><p>{orders.length === 0 ? "No orders yet." : "No orders match these filters."}</p></div>
      ) : (
        <>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Order</th><th>Design</th><th>Bought</th><th>Amount</th><th>Buyer</th><th>Status</th>
                  <th>Link expires</th><th>Email</th><th>Download link</th></tr>
              </thead>
              <tbody>
                {shown.map((o) => (
                  <OrderRow key={o.id} o={o} linkDays={linkDays} now={now}
                    onExtend={() => act(() => api.extendOrder(o.id))}
                    onResend={() => act(() => api.resendOrder(o.id))} />
                ))}
              </tbody>
            </table>
          </div>
          <p className="muted small">
            Tip: if a buyer lost their link, click "Resend email". It renews an expired link automatically. Buyers can
            also use the Find my order page themselves.
          </p>
        </>
      )}
    </>
  );
}

function OrderRow({ o, linkDays, now, onExtend, onResend }:
  { o: AdminOrder; linkDays: number; now: number; onExtend: () => void; onResend: () => void }) {
  const paid = o.status === "paid";
  const group = groupOf(o, now);
  const msLeft = o.tokenExpires ? new Date(o.tokenExpires).getTime() - now : 0;
  return (
    <tr>
      <td>
        <strong>{o.ref}</strong> {isNew(o, now) && <span className="tag new">New</span>}<br />
        <span className="muted small">{fmtDate(o.createdAt)}</span>
      </td>
      <td>{o.title}</td>
      <td>{o.withPsd ? <span className="tag psd">+ PSD</span> : "Pack"}</td>
      <td>
        {peso(o.amount)}<br />
        <span className="muted small">{o.method ? methodLabel(o.method) : o.provider === "paypal" ? "PayPal" : "PayMongo"}</span>
      </td>
      <td>
        {o.email}
        {o.international && <><br /><span className="tag intl">{o.country ?? "Intl"} · international</span></>}
      </td>
      <td><span className={`tag ${paid ? "ok" : "off"}`}>{o.status}</span></td>
      <td className="nowrap">
        {paid ? (
          <>
            {fmtDate(o.tokenExpires)}<br />
            {group === "expired" ? <span className="tag expired">Expired</span>
              : group === "soon" ? <span className="tag soon">{Math.max(1, Math.ceil(msLeft / 3_600_000))}h left</span>
              : <span className="tag ok">{o.daysLeft} day{o.daysLeft === 1 ? "" : "s"} left</span>}
            <div className="extend">
              <button className="btn ghost small-btn" title={`Make the link work for ${linkDays} more days from today`}
                onClick={onExtend}>Extend {linkDays} days</button>
            </div>
          </>
        ) : "–"}
      </td>
      <td className="nowrap">
        {paid ? (
          <>
            <EmailTag status={o.emailStatus} />
            <div className="extend"><button className="btn ghost small-btn" onClick={onResend}>Resend email</button></div>
          </>
        ) : "–"}
      </td>
      <td>
        {paid && o.downloadUrl ? (
          <>
            <input className="copy" readOnly value={o.downloadUrl} onClick={(e) => e.currentTarget.select()} />
            <span className="muted small">{o.downloads} downloads</span>
          </>
        ) : "–"}
      </td>
    </tr>
  );
}

function EmailTag({ status }: { status: AdminOrder["emailStatus"] }) {
  if (status === "sent") return <span className="tag ok">Sent</span>;
  if (status === "outbox") return <span className="tag off">Test outbox</span>;
  if (status === "failed") return <span className="tag expired">Failed</span>;
  return <span className="tag off">Not sent</span>;
}
