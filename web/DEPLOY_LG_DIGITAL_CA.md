# Deploying LG Digital (`lg-digital.ca`)

This `web/` folder is a complete, production-ready website for **lg-digital.ca** — built to market the **LG Digital Android App**, sell **Pro Trader & Elite Desk Memberships**, and run the **LG Digital Miner Store** alongside an interactive **Live Paper Trading Desk**.

It works both as a **Node.js Web Service** (`node server.mjs`, with built-in `/api/markets` caching) and as a **pure static website** (automatically falling back to live CoinGecko market quotes in the browser).

---

## Option 1: Deploy to Render (Recommended — Already Configured)
1. Push this repository to GitHub (or export ZIP and upload to GitHub).
2. In [Render](https://dashboard.render.com), click **New + -> Blueprint** (or **Web Service**) and connect the repo. `render.yaml` is already configured with `rootDir: web`, `startCommand: npm start`.
3. In Render -> your service -> **Settings -> Custom Domains**, click **Add Custom Domain** and enter `lg-digital.ca` and `www.lg-digital.ca`.
4. In your Canadian domain registrar (e.g., Cloudflare, GoDaddy, Namecheap, WHC), update DNS to replace your old site:
   - **A Record** for `@` (`lg-digital.ca`) -> Render's provided IP address
   - **CNAME Record** for `www` -> your `<service-name>.onrender.com` hostname
5. Render automatically provisions free HTTPS/TLS for `lg-digital.ca`.

## Option 2: Deploy Static to Cloudflare Pages / Netlify / GitHub Pages
- **Cloudflare Pages / Netlify**: Drag-and-drop the `web/` folder directly into the dashboard (or connect GitHub with Publish Directory = `web`), then add `lg-digital.ca` under Custom Domains.
- **GitHub Pages**: Publish the `web/` folder; `web/CNAME` is already pre-set to `lg-digital.ca`.

## Option 3: Traditional cPanel / Shared Web Hosting
Upload the contents of `web/` (`index.html`, `styles.css`, `app.js`, `store.mjs`, `trading.mjs`, `favicon.svg`) into your host's `public_html/` folder to immediately replace your existing site at `lg-digital.ca`.

---

## Connecting Live Stripe Checkout for Memberships
Open `web/store.mjs` and paste your real Stripe Payment Link URLs into `STRIPE_PAYMENT_LINKS`:
```js
export const STRIPE_PAYMENT_LINKS = {
  pro_monthly: "https://buy.stripe.com/...",
  pro_annual: "https://buy.stripe.com/...",
  elite_monthly: "https://buy.stripe.com/...",
  elite_annual: "https://buy.stripe.com/...",
};
```
When set, card checkouts for memberships route directly to Stripe Checkout (supporting Visa, Mastercard, Apple Pay, and Google Pay). Hardware and multi-item orders generate an official `LGD-` order reference invoice and dispatch directly to `lyle.gough@lg-digital.ca`.

---

## Google Play Console Public Compliance URLs
Once deployed to `https://lg-digital.ca`, paste these live URLs directly into Google Play Console:
- **Privacy Policy URL**: `https://lg-digital.ca/privacy`
- **Account & Data Deletion URL**: `https://lg-digital.ca/delete-account`
- **Terms & Risk Disclosure URL**: `https://lg-digital.ca/terms`
- **Health Check Endpoint**: `https://lg-digital.ca/healthz`

---

## Optional Server-Side Live Exchange Environment Variables
Add only trade + read-only API keys (never withdrawal permissions) in Render Environment Variables if you want server-signed Live Exchange Mode on the desktop owner desk:
- **Kraken Pro**: `KRAKEN_API_KEY`, `KRAKEN_API_SECRET`
- **Coinbase Advanced**: `COINBASE_API_KEY`, `COINBASE_API_SECRET`
- **NDAX Canada** (Android Direct API): Numeric User ID, API Key & Secret stored locally in AndroidKeyStore AES-256-GCM

