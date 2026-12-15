# Anime Art Shop (Java version)

Sell my own anime-style art packs (t-shirt print file + wallpapers + extras). Every character and artwork sold here is drawn by me, Jerold David L. Caballero; the shop sells only my own work. You upload designs in the admin; buyers pay with GCash, Maya or card and get a private, expiring download link.


## Project goal: invisible buyer watermarks

The shop already works (catalogue, orders, mock payments, downloads, admin). The next big piece is my own **invisible watermarking engine**, written from scratch in Java with only the standard library:

- Every download gets a hidden mark carrying its **order ID** (64 bits). The mark can't be seen.
- If the art shows up online, even **resized, cropped, rotated slightly or re-saved as JPEG**, the shop reads the mark back and shows which order it came from (admin **Trace a leak** page).
- Built from my own FFT/DCT, a Reed-Solomon error-correcting code, and re-alignment after resizing and cropping.

**Targets (checked by automated tests on 1,000 generated images):**

| Goal | Target |
|---|---|
| Survives edits (JPEG 50-95, resize 25-200%, crop up to 30%, rotate up to 5 degrees, brightness/contrast, combinations) | correct order ID in at least 99% of attacked images |
| Never blames the wrong buyer | fewer than 1 false match in 10,000 unmarked or wrongly marked images |
| Invisible | PSNR at least 40 dB and SSIM at least 0.98 against the original |

**Planned sessions:** 1) run without Docker, test images, attack test kit; 2) own FFT/DCT and quality measures; 3) basic embed and detect; 4) Reed-Solomon error correction; 5) re-alignment after resize, crop and rotation; 6) false-match testing and tuning; 7) connect to downloads and add the Trace a leak page.

All test designs, orders and buyers are made up. No real customer data, payments or keys are used.

| Part | Tech |
|---|---|
| Backend | **Java 21 + Spring Boot 3** (Web, Data JPA, Security, Mail, Validation), TwelveMonkeys **imageio-webp** for WebP uploads |
| Database | **PostgreSQL 16**, tables created by **Flyway** migrations |
| Frontend | **React 18 + TypeScript**, built with **Vite**, served by **nginx** |
| Payments | **PayMongo** (GCash, Maya, cards) + **PayPal** (international), mock checkouts until you add keys |
| Dev tools | **Adminer** (database viewer, SQL), **Mailpit** (test inbox) |

---

## 1. Run everything with Docker (optional, needs Docker Desktop)

The `Dockerfile`s and `docker-compose.yml` are optional. On a machine without Docker, use section 4 (Run without Docker).

1. Install **Docker Desktop** (docker.com) and start it. It needs about 4 GB of free RAM.
2. In this folder, copy the settings file:
   - Windows: `copy .env.example .env`
   - Mac/Linux: `cp .env.example .env`
3. Open `.env` and change at least `ADMIN_PASSWORD`, `SHOP_NAME` and `ARTIST_NAME`.
4. Start it:
   ```bash
   docker compose up -d --build
   ```
   The first build downloads Java and Node libraries and takes about 5–10 minutes. Later starts are fast.

| Open | Address |
|---|---|
| Shop | http://localhost:3000 |
| Admin | http://localhost:3000/admin |
| Database viewer (Adminer) | http://localhost:8081 · System **PostgreSQL**, Server **db**, User **artshop**, Password = `DB_PASSWORD`, Database **artshop** |
| Test inbox (Mailpit) | http://localhost:8025 |

5. The shop starts **already filled with test data**: 6 designs and 13 orders in every status (new today, active, pending, expiring soon, expired). This is controlled by `SAMPLE_DATA=true` in `.env`. For your real shop, set it to `false` and click **Remove sample data** on the dashboard.

**Everyday commands**

| Command | What it does |
|---|---|
| `docker compose up -d` | Start |
| `docker compose down` | Stop (data is kept) |
| `docker compose up -d --build` | Rebuild after code changes |
| `docker compose logs -f backend` | Watch the Java log (`Ctrl + C` to stop watching) |
| `docker compose down -v` | **Delete everything** (database + uploads) and start fresh |

---

## 2. Project layout

```
backend/                      Spring Boot (Java)
  src/main/java/com/animeartshop/
    controller/               REST endpoints (thin: receive + delegate)
    service/                  business rules (orders, downloads, designs, reports)
      payment/                PaymentGateway interface: Mock + PayMongo
      mail/                   emails + templates (test outbox when no SMTP)
      image/                  watermarked previews, sample art
    repository/               database access (Spring Data JPA)
    model/                    database tables as Java classes
    dto/                      request/response shapes (the API contract)
    config/                   security, payment choice, settings
    exception/                one global error handler -> {status, message}
  src/main/resources/
    application.yml           settings (all overridable from .env)
    db/migration/V1__init.sql database tables (Flyway)
frontend/                     React + TypeScript
  src/types/api.ts            TypeScript twins of the Java DTOs
  src/api/client.ts           the ONLY file that calls the backend
  src/pages/                  one file per screen (shop + admin/)
  src/components/             reusable UI pieces
  nginx.conf                  serves React, forwards /api to Spring Boot
docker-compose.yml            frontend + backend + db + adminer + mailpit
```

**How a request flows:** browser → nginx (frontend container) → `/api/...` → Spring Boot controller → service → repository → PostgreSQL.

---

## 3. How the shop works

**Admin** (`/admin`, password = `ADMIN_PASSWORD`):
- **Upload character:** main artwork (PNG/JPG/WEBP), title, pack price (default ₱599), optional PSD add-on price (default ₱299), a character profile (name, role, personality, story), plus pack files. Mark each file **Character pack** or **PSD add-on**. A watermarked preview is made automatically; full files stay private.
- **Dashboard:** uploads, sales, revenue, top sellers, all designs (edit, hide, delete).
- **Orders:** status, link expiry (extend 7 days), email status (resend), download links.
- **Transactions:** every payment with its method, totals per method, **CSV export**.
- **Emails:** every email sent, with a preview of what the buyer saw.

**Buyers:**
1. Browse characters → read the profile → optionally tick **Add the editable PSD** (+₱299) → enter email → agree to the personal-use terms.
2. Pay (mock checkout now, PayMongo in production).
3. Download page: each file, or **Download all (ZIP)** with `LICENSE.txt`. The link is also emailed.
4. Lost the link? **Find my order** (email + order code, or email only to get the links by email).

**Security built in:** payments verified server-side (PayMongo signature + API double-check), private files with random names, long random expiring download links, image uploads checked by content, admin login with lockout after 5 wrong tries, SameSite=Strict session cookie, JSON-only errors, parameterized SQL (no injection).

---

## 4. Run without Docker (offline)

This is how the project runs on a machine with **no Docker and no internet**. It needs Java 21, Maven, Node 20+ and PostgreSQL.

**1. Start PostgreSQL and create the database** (one time):

```bash
# start PostgreSQL if it isn't running (pick the line that fits your machine)
sudo service postgresql start          # or: pg_ctlcluster 16 main start

sudo -u postgres psql -c "CREATE USER artshop WITH PASSWORD 'artshop-dev-password';"
sudo -u postgres psql -c "CREATE DATABASE artshop OWNER artshop;"
```

**2. Start the backend** (Spring Boot, port 8080). Flyway creates the tables on first start:

```bash
cd backend
SAMPLE_DATA=true ADMIN_PASSWORD=change-me-please mvn spring-boot:run
```

**3. Start the frontend** (React, port 5173), in another terminal:

```bash
cd frontend
npm install
npm run dev          # open http://localhost:5173  (admin: http://localhost:5173/admin)
```

**Offline behaviour**

- **Payments:** with no PayMongo or PayPal keys, the built-in **mock checkout** is used. No real money moves.
- **Email:** with no `SMTP_HOST`, emails are saved to the **test outbox** (Admin > Emails) instead of being sent. Mailpit isn't needed.
- **Database viewer:** Adminer isn't needed. Use `psql -U artshop -h localhost artshop` instead.
- The "Going live" sections below are for a real deployment later. They are not part of the offline work.

In Eclipse/STS: **Import > Existing Maven Project > backend**, then run `AnimeArtShopApplication`.

To change the database later, add a new file like `V5__add_watermarks.sql` in `db/migration`. Never edit a migration after it has run.

---

## 5. Going live with PayMongo

1. Register your business (DTI + BIR) and verify your **PayMongo** account.
2. Host it with **https** on a server with Docker, and set `BASE_URL=https://yourshop.com`.
3. PayMongo dashboard → copy the **secret key** (`sk_test_...` first, `sk_live_...` later) into `PAYMONGO_SECRET_KEY`.
4. Create a **webhook**: URL `https://yourshop.com/api/webhooks/paymongo`, event `checkout_session.payment.paid`. Put its signing secret in `PAYMONGO_WEBHOOK_SECRET`.
5. `docker compose up -d`. The "Demo mode" bar disappears and **Buy now** opens PayMongo's real checkout.
6. For real emails, replace the Mailpit settings in `docker-compose.yml` (`SMTP_HOST`, `SMTP_PORT`) with your provider's (e.g. Brevo or Gmail), and add `SMTP_USER`, `SMTP_PASS` and `SMTP_AUTH: "true"`.
7. Put the site behind **Cloudflare** (free) for https and caching.
8. Back up the `pg-data` and `art-files` Docker volumes regularly.

---

## 6. Country-based checkout + PayPal

| Buyer | Payment options | Provider |
|---|---|---|
| In the Philippines | GCash, Maya, card (₱) | PayMongo |
| Outside the Philippines | PayPal, or card (Visa/Mastercard) | PayPal / PayMongo |

- **How the country is detected:** behind **Cloudflare**, every request carries the visitor's country (`CF-IPCountry` header). Without Cloudflare (e.g. on your computer) `DEFAULT_COUNTRY` is used.
- **Buyers can always switch** with "Paying from abroad?" / "I'm in the Philippines". The choice is remembered on their device, so Filipinos abroad and VPN users aren't stuck.
- **To test the international view locally:** click "Paying from abroad?" on any design, or set `DEFAULT_COUNTRY=US` in `.env` and restart.
- Prices stay in **pesos (₱)**. PayPal and banks convert them for foreign buyers.

**Going live with PayPal**
1. Create a **PayPal Business** account (Philippines), then go to **developer.paypal.com → Apps & Credentials** and create an app.
2. Test first with the **Sandbox** keys: set `PAYPAL_CLIENT_ID`, `PAYPAL_CLIENT_SECRET` and `PAYPAL_MODE=sandbox`, then buy with a sandbox buyer account.
3. Switch to the **Live** keys and `PAYPAL_MODE=live`.
4. How it works: the buyer approves on PayPal, comes back to `/order/ORD-...`, and the shop **captures** the payment (that's when money moves). Then the download unlocks and the email is sent. No PayPal webhook setup is needed.
5. Safety: if PayPal keys are missing while PayMongo is live, PayPal is simply hidden, never a fake checkout.
6. PayPal's fees are higher than PayMongo's (about 4.4% + a fixed fee for international payments), so card through PayMongo is also offered.

## 7. Admin password

- **First login:** use `ADMIN_PASSWORD` from `.env`.
- **Change it:** Admin → **Settings**. Minimum 12 characters. It's stored as a **BCrypt hash** in the database (table `admin_account`), so nobody can read it. Changing it signs out every other device logged in as admin.
- **Forgot it:** in `.env` set a new `ADMIN_PASSWORD` and `RESET_ADMIN_PASSWORD=true`, run `docker compose up -d`, log in, then set `RESET_ADMIN_PASSWORD=false` again and restart.
- 5 wrong tries locks that computer out for 15 minutes.

## 8. Useful SQL (run in Adminer → SQL command)

```sql
-- Best sellers
SELECT d.title, COUNT(*) AS sold, SUM(o.amount) AS revenue
FROM orders o JOIN designs d ON d.id = o.design_id
WHERE o.status = 'paid' GROUP BY d.title ORDER BY sold DESC;

-- Sales per day
SELECT date(paid_at AT TIME ZONE 'Asia/Manila') AS day, COUNT(*) AS orders, SUM(amount) AS revenue
FROM orders WHERE status = 'paid' GROUP BY day ORDER BY day DESC;

-- International vs Philippine sales
SELECT CASE WHEN international THEN 'International' ELSE 'Philippines' END AS market,
       provider, COUNT(*) AS orders, SUM(amount) AS revenue
FROM orders WHERE status = 'paid' GROUP BY 1, 2 ORDER BY revenue DESC;

-- Revenue by payment method
SELECT COALESCE(method, 'not recorded') AS method, COUNT(*) AS payments, SUM(amount) AS total
FROM payments GROUP BY method ORDER BY total DESC;
```

---

## License

MIT. See [LICENSE](LICENSE). All sample artwork in this repository is drawn by the code in `SampleArt.java`.
