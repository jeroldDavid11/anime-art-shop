-- Version 2: more than one payment provider (PayMongo + PayPal) and country-based checkout.
ALTER TABLE orders ADD COLUMN provider      VARCHAR(20) NOT NULL DEFAULT 'paymongo'; -- paymongo | paypal
ALTER TABLE orders ADD COLUMN international BOOLEAN     NOT NULL DEFAULT FALSE;      -- bought from outside the Philippines
ALTER TABLE orders ADD COLUMN country       VARCHAR(2);                               -- buyer's country code if known (e.g. PH, US)
CREATE INDEX idx_orders_provider ON orders(provider);
