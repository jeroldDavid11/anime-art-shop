// Small helpers shared by the filter bars (orders, transactions, art packs, shop).

export type DateRange = "all" | "today" | "7d" | "30d" | "90d";

export const DATE_RANGES: { value: DateRange; label: string }[] = [
  { value: "all", label: "Any time" },
  { value: "today", label: "Today" },
  { value: "7d", label: "Last 7 days" },
  { value: "30d", label: "Last 30 days" },
  { value: "90d", label: "Last 90 days" },
];

/** True when the ISO date falls inside the chosen range ("today" = since midnight, local time). */
export function inDateRange(iso: string | null | undefined, range: DateRange, now = Date.now()): boolean {
  if (range === "all") return true;
  if (!iso) return false;
  const t = new Date(iso).getTime();
  if (range === "today") {
    const midnight = new Date(now);
    midnight.setHours(0, 0, 0, 0);
    return t >= midnight.getTime();
  }
  const days = range === "7d" ? 7 : range === "30d" ? 30 : 90;
  return t >= now - days * 86_400_000;
}

/** Case-insensitive search across several text fields. Empty search matches everything. */
export function matchesText(query: string, ...fields: (string | null | undefined)[]): boolean {
  const q = query.trim().toLowerCase();
  if (!q) return true;
  return fields.some((f) => f?.toLowerCase().includes(q));
}

/** Download rows as a CSV file (opens in Excel). Values starting with = + - @ are made safe. */
export function downloadCsv(filename: string, header: string[], rows: (string | number | null | undefined)[][]) {
  const cell = (v: string | number | null | undefined) => {
    let s = v === null || v === undefined ? "" : String(v);
    if (/^[=+\-@]/.test(s)) s = "'" + s;
    return `"${s.replace(/"/g, '""')}"`;
  };
  const csv = "﻿" + [header, ...rows].map((r) => r.map(cell).join(",")).join("\r\n");
  const url = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}
