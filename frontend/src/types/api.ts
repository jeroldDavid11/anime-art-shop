// Data shapes returned by the Spring Boot API.
// Each one mirrors a Java record in backend/src/main/java/com/animeartshop/dto/.
// Java Instant values arrive as ISO date strings, e.g. "2026-12-03T14:05:00Z".

/** Which pack a file belongs to: "personal" = the character pack, "psd" = the editable PSD add-on */
export type Tier = "personal" | "psd";
export type OrderStatusValue = "pending" | "paid";
export type EmailStatus = "sent" | "outbox" | "failed";
export type Provider = "paymongo" | "paypal";

/** Error body from GlobalExceptionHandler.java */
export interface ApiError {
  status: number;
  message: string;
}

// ---------- shop (ShopDtos.java) ----------
export interface ShopConfig {
  shopName: string;
  artistName: string;
  mockPayments: boolean;
  linkDays: number;
  timezone: string;
  mailEnabled: boolean;
  /** Visitor's country detected by the server, e.g. "PH" or "US" */
  country: string;
  /** PayPal can be offered to international buyers */
  paypalAvailable: boolean;
  /** Which providers are fake (mock) checkouts, e.g. { paymongo: true, paypal: true } */
  mockProviders: Partial<Record<Provider, boolean>>;
  /** Contact email for buyers (policy pages). Empty if not set. */
  contactEmail: string;
}

export interface PackFileInfo {
  id: number;
  label: string;
  tier: Tier;
}

export interface DesignSummary {
  id: number;
  slug: string;
  title: string;
  /** Character pack price (₱) */
  price: number;
  /** Editable PSD add-on price (₱); null = add-on not offered */
  pricePsd: number | null;
  previewUrl: string;
  characterName: string | null;
}

export interface CharacterProfile {
  name: string | null;
  role: string | null;
  personality: string | null;
  story: string | null;
}

export interface DesignDetail extends DesignSummary {
  description: string;
  files: PackFileInfo[];
  character: CharacterProfile;
}

export interface CheckoutRequest {
  slug: string;
  withPsd: boolean;
  email: string;
  agree: boolean;
  provider: Provider;
  international: boolean;
}

export interface CheckoutResponse {
  ref: string;
  redirectUrl: string;
}

export interface MockCheckoutInfo {
  ref: string;
  title: string;
  withPsd: boolean;
  amount: number;
  status: OrderStatusValue;
  provider: Provider;
  international: boolean;
}

export interface OrderStatus {
  ref: string;
  status: OrderStatusValue;
  title: string;
  slug: string;
  downloadToken: string | null;
}

export interface DownloadFile {
  id: number;
  label: string;
  originalName: string;
  size: number;
  tier: Tier;
}

export interface DownloadInfo {
  ref: string;
  email: string;
  withPsd: boolean;
  title: string;
  amount: number;
  expiresAt: string;
  emailed: boolean;
  files: DownloadFile[];
}

export interface LookupResponse {
  downloadToken: string | null;
  pendingRef: string | null;
  sent: boolean;
}

// ---------- admin (AdminDtos.java) ----------
export interface AuthStatus {
  authenticated: boolean;
}

export interface AccountInfo {
  /** "env" = still the ADMIN_PASSWORD from .env, "database" = changed in Settings */
  passwordSource: "env" | "database";
  passwordChangedAt: string | null;
  minPasswordLength: number;
}

export interface Message {
  message: string;
}

export interface TopSeller {
  id: number;
  title: string;
  slug: string;
  previewUrl: string;
  active: boolean;
  sales: number;
  packOnly: number;
  withPsd: number;
  revenue: number;
}

export interface Stats {
  uploads: number;
  live: number;
  hidden: number;
  files: number;
  uploads30: number;
  sales: number;
  revenue: number;
  revenue30: number;
  pending: number;
  activeLinks: number;
  topSellers: TopSeller[];
}

export interface AdminDesign {
  id: number;
  slug: string;
  title: string;
  description: string;
  price: number;
  pricePsd: number | null;
  characterName: string | null;
  characterRole: string | null;
  characterPersonality: string | null;
  characterStory: string | null;
  previewUrl: string;
  active: boolean;
  createdAt: string;
  fileCount: number;
  sales: number;
}

export interface AdminFile {
  id: number;
  label: string;
  tier: Tier;
  originalName: string;
  size: number;
}

export interface AdminDesignDetail {
  design: AdminDesign;
  files: AdminFile[];
}

export interface DeleteResult {
  deleted: boolean;
  message: string;
}

export interface AdminOrder {
  id: number;
  ref: string;
  title: string;
  withPsd: boolean;
  amount: number;
  email: string;
  status: OrderStatusValue;
  method: string | null;
  createdAt: string;
  paidAt: string | null;
  tokenExpires: string | null;
  expired: boolean;
  daysLeft: number | null;
  downloads: number;
  downloadUrl: string | null;
  emailStatus: EmailStatus | null;
  provider: Provider;
  international: boolean;
  country: string | null;
}

export interface PaymentRow {
  id: number;
  createdAt: string;
  ref: string;
  title: string;
  withPsd: boolean;
  email: string;
  method: string | null;
  amount: number;
  provider: string;
  providerRef: string | null;
}

export interface MethodTotal {
  method: string;
  count: number;
  amount: number;
}

export interface PaymentsReport {
  total: number;
  byMethod: MethodTotal[];
  items: PaymentRow[];
}

export interface EmailRow {
  id: number;
  orderId: number | null;
  ref: string | null;
  toEmail: string;
  subject: string;
  kind: "download" | "lookup";
  status: EmailStatus;
  error: string | null;
  createdAt: string;
}
