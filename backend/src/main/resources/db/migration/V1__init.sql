-- Initial database structure. Flyway runs this once, automatically, on first start.
-- To change the structure later, add V2__something.sql (never edit this file after it ran).

CREATE TABLE designs (
  id               BIGSERIAL PRIMARY KEY,
  slug             VARCHAR(80)  NOT NULL UNIQUE,
  title            VARCHAR(120) NOT NULL,
  description      TEXT         NOT NULL DEFAULT '',
  price_personal   INTEGER      NOT NULL,          -- pesos
  price_commercial INTEGER,                        -- pesos, NULL = not offered
  preview_file     VARCHAR(200) NOT NULL,          -- watermarked preview (public)
  active           BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE design_files (
  id            BIGSERIAL PRIMARY KEY,
  design_id     BIGINT       NOT NULL REFERENCES designs(id) ON DELETE CASCADE,
  label         VARCHAR(120) NOT NULL,             -- e.g. "T-shirt print (PNG)"
  tier          VARCHAR(20)  NOT NULL DEFAULT 'personal',  -- personal = every pack, commercial = commercial only
  stored_name   VARCHAR(100) NOT NULL,             -- random name in storage/private
  original_name VARCHAR(255) NOT NULL,
  size_bytes    BIGINT       NOT NULL
);
CREATE INDEX idx_design_files_design ON design_files(design_id);

CREATE TABLE orders (
  id             BIGSERIAL PRIMARY KEY,
  ref            VARCHAR(20)  NOT NULL UNIQUE,     -- order code shown to buyer
  design_id      BIGINT       NOT NULL REFERENCES designs(id),
  tier           VARCHAR(20)  NOT NULL,
  amount         INTEGER      NOT NULL,            -- pesos
  email          VARCHAR(254) NOT NULL,
  status         VARCHAR(20)  NOT NULL DEFAULT 'pending',  -- pending | paid
  checkout_id    VARCHAR(100),
  download_token VARCHAR(64)  UNIQUE,
  token_expires  TIMESTAMPTZ,
  downloads      INTEGER      NOT NULL DEFAULT 0,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  paid_at        TIMESTAMPTZ
);
CREATE INDEX idx_orders_email  ON orders(lower(email));
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_design ON orders(design_id);

-- One row per successful payment (your sales record).
CREATE TABLE payments (
  id           BIGSERIAL PRIMARY KEY,
  order_id     BIGINT      NOT NULL UNIQUE REFERENCES orders(id),
  provider     VARCHAR(20) NOT NULL,              -- mock | paymongo
  method       VARCHAR(30),                       -- gcash | paymaya | card ...
  amount       INTEGER     NOT NULL,
  currency     VARCHAR(3)  NOT NULL DEFAULT 'PHP',
  provider_ref VARCHAR(100),
  status       VARCHAR(20) NOT NULL DEFAULT 'paid',
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Every email the shop sends (or saves to the test outbox).
CREATE TABLE emails (
  id         BIGSERIAL PRIMARY KEY,
  order_id   BIGINT REFERENCES orders(id),
  to_email   VARCHAR(254) NOT NULL,
  subject    VARCHAR(255) NOT NULL,
  kind       VARCHAR(20)  NOT NULL,               -- download | lookup
  status     VARCHAR(20)  NOT NULL,               -- sent | outbox | failed
  error      TEXT,
  html       TEXT,
  created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_emails_order ON emails(order_id);
