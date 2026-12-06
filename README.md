# SeekerPulse — Native Solana Seeker Long-Tail Companion (Kotlin + Jetpack Compose + MWA 2.0)

> Built from scratch for the **CoinGecko × Superteam "Long Tail" Hackathon on Solana** — Track: **`Long Tail: Seeker Mobile Apps with Coingecko Data`**.

- **Direct Installable Signed Android APK (`v1.0.0`):** https://github.com/chadmcclure368-max/solana-seeker-pulse/releases/latest/download/SeekerPulse-v1.0.0.apk
- **100% Native Android App:** Kotlin 2.0 + Jetpack Compose Material 3 + custom Compose `Canvas` 7-day sparklines (zero WebView, zero PWA, zero wrapper).
- **Official Solana Mobile Wallet Adapter 2.0:** Built directly on `com.solanamobile:mobile-wallet-adapter-clientlib-ktx:2.2.1` — tested end-to-end on Android Emulator with Solana Mobile's official `fakewallet-v1-debug.apk` (`authorize` + `signMessagesDetached`).
- **Backend CoinGecko Proxy (`proxy/server.mjs`):** Zero API keys bundled in the APK.

---

## Verified Native Android Emulator Screenshots (1080×2400 · Live Proxy + MWA Fake Wallet)

| 1. Pulse Feed (Live CoinGecko) | 2. Onchain DEX Pool Radar | 3. MWA 2.0 Connect & Sign | 4. Backend Proxy & Attribution |
|---|---|---|---|
| ![Pulse](docs/screenshots/01-pulse-feed.png) | ![DEX](docs/screenshots/02-dex-radar.png) | ![Wallet](docs/screenshots/03-mwa-wallet.png) | ![Proxy](docs/screenshots/04-proxy-attribution.png) |

---

## Architecture

1. **Native Android App (`app/src/main/java/com/seekerpulse/solana/`):**
   - `MainActivity.kt` — 4-tab OLED Titanium Jetpack Compose interface (`Pulse`, `DEX`, `Wallet`, `Proxy`) wired to `MobileWalletAdapter` (`ActivityResultSender`, `connect()`, `transact { signMessagesDetached(...) }`).
   - `SeekerDataClient.kt` — fetches live Solana ecosystem tokens & CoinGecko Onchain DEX pools via the Backend Proxy (`BuildConfig.PROXY_BASE_URL`, defaulting cleanly to `http://10.0.2.2:8787` on Emulator with standalone public API fallback on physical devices) and verifies Solana Mainnet `getSlot` & `getBalance` via JSON-RPC.
   - `SeekerTheme.kt` — OLED Titanium theme + custom native Jetpack Compose `Canvas` 7-day gradient sparklines.
   - `Base58.kt` — pure-Kotlin Base58 encoder for MWA public keys and Ed25519 signature receipts.
2. **Backend CoinGecko API Proxy (`proxy/server.mjs`):**
   - Zero-dependency Node 22 HTTP proxy with TTL caching and server-side `COINGECKO_DEMO_KEY` / `COINGECKO_PRO_KEY` header injection (no CoinGecko API key is ever shipped in the APK).

## How CoinGecko API Is Used
- **`GET /api/v3/coins/markets?category=solana-ecosystem&order=volume_desc&per_page=25&sparkline=true&price_change_percentage=24h,7d`** (proxied via `/api/solana/markets`) — powers the Pulse Feed Hero Mover, filterable token cards, and native Compose Canvas 7-day sparklines.
- **CoinGecko Onchain DEX API (`GET /networks/solana/trending_pools`)** (proxied via `/api/solana/pools`) — powers the DEX Radar screen with pool liquidity grades and Buy/Sell orderflow bars.
- Visible **`Data powered by CoinGecko API`** attribution is shown directly on the Pulse hero card and the Proxy/Attribution tab.

## How Solana Is Used
- **Solana Mobile Wallet Adapter 2.0 (`com.solanamobile:mobile-wallet-adapter-clientlib-ktx:2.2.1`)**: Connects natively to Seeker Seed Vault, Phantom Mobile, Solflare, or Fake Wallet, retrieves the Base58 public key, queries live Solana Mainnet `getBalance` + `getSlot` via JSON-RPC, and signs a verifiable Ed25519 Watchlist Attestation message via `signMessagesDetached`.

---

## Build & Run Locally

```bash
# 1. Start the Backend CoinGecko Proxy (zero API keys bundled in APK!)
cp .env.example .env
node proxy/server.mjs

# 2. Build & install on Solana Seeker / Android device or Emulator
gradle testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License
MIT © 2026 SeekerPulse Contributors
