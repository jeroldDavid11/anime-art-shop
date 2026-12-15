-- Version 4: one personal-use "character pack" per design + optional paid add-on (editable PSD).
-- The old Commercial license is retired; old commercial orders are treated as "pack + PSD".

-- Designs: add-on price + character profile
ALTER TABLE designs ADD COLUMN price_psd             INTEGER;      -- pesos, NULL = PSD add-on not offered
ALTER TABLE designs ADD COLUMN character_name        VARCHAR(80);
ALTER TABLE designs ADD COLUMN character_role        VARCHAR(120);
ALTER TABLE designs ADD COLUMN character_personality VARCHAR(300);
ALTER TABLE designs ADD COLUMN character_story       TEXT;

-- Pack files: 'personal' = in every pack, 'psd' = only for buyers of the PSD add-on
UPDATE design_files SET tier = 'psd' WHERE tier = 'commercial';
UPDATE designs d SET price_psd = 299
  WHERE EXISTS (SELECT 1 FROM design_files f WHERE f.design_id = d.id AND f.tier = 'psd');

-- Orders: did the buyer add the PSD?
ALTER TABLE orders ADD COLUMN with_psd BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE orders SET with_psd = TRUE WHERE tier = 'commercial';
UPDATE orders SET tier = 'personal';   -- everyone has the same personal-use license now
