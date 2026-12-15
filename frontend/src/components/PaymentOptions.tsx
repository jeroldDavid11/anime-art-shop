import type { Provider } from "../types/api";

interface Props {
  international: boolean;
  detectedCountry: string;
  paypalAvailable: boolean;
  provider: Provider;
  onProvider: (p: Provider) => void;
  onRegion: (international: boolean) => void;
}

/**
 * Shows the right payment options for where the buyer is:
 *  - Philippines:   GCash, Maya, card (PayMongo)
 *  - International: card (PayMongo) or PayPal
 */
export default function PaymentOptions({ international, detectedCountry, paypalAvailable, provider, onProvider, onRegion }: Props) {
  return (
    <div className="pay-box">
      <div className="region-line">
        {international ? (
          <>
            <span>
              Paying from <strong>outside the Philippines</strong>
              {detectedCountry !== "PH" && <span className="muted"> ({detectedCountry})</span>}
            </span>
            <button type="button" className="link-btn" onClick={() => onRegion(false)}>I'm in the Philippines</button>
          </>
        ) : (
          <>
            <span>Paying from <strong>the Philippines</strong></span>
            <button type="button" className="link-btn" onClick={() => onRegion(true)}>Paying from abroad?</button>
          </>
        )}
      </div>

      {!international ? (
        <div className="pay-methods-static">
          <span className="pay-pill">GCash</span>
          <span className="pay-pill">Maya</span>
          <span className="pay-pill">Card</span>
        </div>
      ) : (
        <div className="pay-choice">
          {paypalAvailable && (
            <label className={`pay-option ${provider === "paypal" ? "on" : ""}`}>
              <input type="radio" name="provider" checked={provider === "paypal"} onChange={() => onProvider("paypal")} />
              <span><strong>PayPal</strong><span className="muted small">PayPal balance or any card through PayPal</span></span>
            </label>
          )}
          <label className={`pay-option ${provider === "paymongo" ? "on" : ""}`}>
            <input type="radio" name="provider" checked={provider === "paymongo"} onChange={() => onProvider("paymongo")} />
            <span><strong>Card</strong><span className="muted small">Credit or debit card</span></span>
          </label>
          <p className="muted small">Prices are in Philippine pesos (₱). Your bank or PayPal converts them to your currency.</p>
        </div>
      )}
    </div>
  );
}
