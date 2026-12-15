// Small display helpers used across pages.

export const peso = (n: number): string => "₱" + n.toLocaleString("en-PH");

export function fileSize(bytes: number): string {
  return bytes > 1048576 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.ceil(bytes / 1024)} KB`;
}

let zone = "Asia/Manila";
/** Set once from /api/config so dates show in the shop's time zone. */
export function setTimezone(tz: string) {
  zone = tz;
}

export function fmtDate(iso: string | null | undefined, withTime = true): string {
  if (!iso) return "–";
  return new Date(iso).toLocaleString("en-PH", {
    timeZone: zone,
    dateStyle: "medium",
    ...(withTime ? { timeStyle: "short" } : {}),
  });
}

const METHOD_LABELS: Record<string, string> = {
  gcash: "GCash", paymaya: "Maya", maya: "Maya", card: "Card",
  grab_pay: "GrabPay", qrph: "QR Ph", shopee_pay: "ShopeePay", paypal: "PayPal",
};
export const methodLabel = (m: string | null): string => (m ? METHOD_LABELS[m] ?? m : "Not recorded");

export const packLabel = (withPsd: boolean): string => (withPsd ? "Character pack + PSD" : "Character pack");
