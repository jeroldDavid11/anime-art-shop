// The ONE place that talks to the Spring Boot backend.
// Components call api.something(...) and never use fetch directly.
import type {
  AccountInfo, AdminDesign, AdminDesignDetail, AdminOrder, ApiError, AuthStatus, CheckoutRequest, CheckoutResponse,
  DeleteResult, DesignDetail, DesignSummary, DownloadInfo, EmailRow, LookupResponse, Message,
  MockCheckoutInfo, OrderStatus, PaymentsReport, ShopConfig, Stats,
} from "../types/api";

/** Error with the HTTP status, so pages can react to 401 (log in) or 410 (expired). */
export class HttpError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const isForm = options.body instanceof FormData;
  const res = await fetch(`/api${path}`, {
    credentials: "same-origin", // sends the admin session cookie
    ...options,
    headers: isForm ? options.headers : { "Content-Type": "application/json", ...options.headers },
  });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const body = (await res.json()) as Partial<ApiError>;
      if (body.message) message = body.message;
    } catch {
      /* not JSON */
    }
    throw new HttpError(res.status, message);
  }
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}

const json = (body: unknown): RequestInit => ({ method: "POST", body: JSON.stringify(body) });

export const api = {
  // ---------- shop ----------
  config: () => request<ShopConfig>("/config"),
  listDesigns: () => request<DesignSummary[]>("/designs"),
  getDesign: (slug: string) => request<DesignDetail>(`/designs/${encodeURIComponent(slug)}`),
  checkout: (body: CheckoutRequest) => request<CheckoutResponse>("/checkout", json(body)),
  mockCheckout: (ref: string) => request<MockCheckoutInfo>(`/mock-checkout/${encodeURIComponent(ref)}`),
  mockPay: (ref: string, method: string) =>
    request<OrderStatus>(`/mock-checkout/${encodeURIComponent(ref)}/pay`, json({ method })),
  orderStatus: (ref: string) => request<OrderStatus>(`/orders/${encodeURIComponent(ref)}`),
  lookup: (email: string, code: string) => request<LookupResponse>("/orders/lookup", json({ email, code })),
  download: (token: string) => request<DownloadInfo>(`/downloads/${encodeURIComponent(token)}`),

  // Plain links (the browser downloads these directly)
  fileUrl: (token: string, fileId: number) => `/api/downloads/${encodeURIComponent(token)}/files/${fileId}`,
  zipUrl: (token: string) => `/api/downloads/${encodeURIComponent(token)}/zip`,
  licenseUrl: (token: string) => `/api/downloads/${encodeURIComponent(token)}/license`,

  // ---------- admin ----------
  me: () => request<AuthStatus>("/admin/me"),
  login: (password: string) => request<AuthStatus>("/admin/login", json({ password })),
  logout: () => request<AuthStatus>("/admin/logout", { method: "POST" }),
  account: () => request<AccountInfo>("/admin/account"),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<Message>("/admin/password", json({ currentPassword, newPassword })),
  stats: () => request<Stats>("/admin/stats"),
  addSampleData: () => request<Message>("/admin/sample-data", { method: "POST" }),
  clearSampleData: () => request<Message>("/admin/sample-data", { method: "DELETE" }),
  adminDesigns: () => request<AdminDesign[]>("/admin/designs"),
  adminDesign: (id: number) => request<AdminDesignDetail>(`/admin/designs/${id}`),
  createDesign: (form: FormData) => request<AdminDesign>("/admin/designs", { method: "POST", body: form }),
  updateDesign: (id: number, form: FormData) => request<AdminDesign>(`/admin/designs/${id}`, { method: "POST", body: form }),
  deleteDesign: (id: number) => request<DeleteResult>(`/admin/designs/${id}`, { method: "DELETE" }),
  deleteFile: (id: number) => request<Message>(`/admin/files/${id}`, { method: "DELETE" }),
  adminOrders: () => request<AdminOrder[]>("/admin/orders"),
  extendOrder: (id: number) => request<Message>(`/admin/orders/${id}/extend`, { method: "POST" }),
  resendOrder: (id: number) => request<Message>(`/admin/orders/${id}/resend`, { method: "POST" }),
  transactions: () => request<PaymentsReport>("/admin/transactions"),
  transactionsCsvUrl: "/api/admin/transactions.csv",
  emails: () => request<EmailRow[]>("/admin/emails"),
  emailHtmlUrl: (id: number) => `/api/admin/emails/${id}/html`,
};
