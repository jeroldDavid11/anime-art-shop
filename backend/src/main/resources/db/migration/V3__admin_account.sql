-- Version 3: admin password stored in the database (hashed with BCrypt), changeable from Admin > Settings.
-- While password_hash is NULL, the ADMIN_PASSWORD from .env is used.
CREATE TABLE admin_account (
  id                  SMALLINT     PRIMARY KEY DEFAULT 1 CHECK (id = 1),  -- always exactly one row
  password_hash       VARCHAR(100),                                       -- BCrypt hash, never the password itself
  password_changed_at TIMESTAMPTZ,
  session_version     INTEGER      NOT NULL DEFAULT 1                     -- bumped on change: signs out other devices
);
INSERT INTO admin_account (id) VALUES (1);
