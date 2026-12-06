#!/usr/bin/env node
/**
 * SeekerPulse Backend CoinGecko API Proxy (Zero Dependencies, Node 22).
 * Keeps CoinGecko Demo/Pro API keys strictly server-side (zero keys ever bundled in the Android APK)
 * and provides TTL caching + graceful 429 handling for mobile clients.
 */
import http from "node:http";

const PORT = Number(process.env.PORT || 8787);
const DEMO_KEY = (process.env.COINGECKO_DEMO_KEY || "").trim();
const PRO_KEY = (process.env.COINGECKO_PRO_KEY || "").trim();
const CG_BASE = PRO_KEY ? "https://pro-api.coingecko.com/api/v3" : "https://api.coingecko.com/api/v3";
const GT_BASE = "https://api.geckoterminal.com/api/v2";

const cache = new Map();

function cgHeaders() {
  const h = { accept: "application/json", "user-agent": "SeekerPulse-Proxy/1.0" };
  if (PRO_KEY) h["x-cg-pro-api-key"] = PRO_KEY;
  else if (DEMO_KEY) h["x-cg-demo-api-key"] = DEMO_KEY;
  return h;
}

async function cachedUpstream(key, url, ttlMs, headers = { accept: "application/json" }) {
  const now = Date.now();
  const hit = cache.get(key);
  if (hit && now - hit.ts < ttlMs) return hit.body;
  const r = await fetch(url, { headers });
  if (!r.ok) throw new Error(`Upstream HTTP ${r.status}`);
  const body = await r.text();
  cache.set(key, { ts: now, body });
  return body;
}

export function createProxyServer() {
  return http.createServer(async (req, res) => {
    res.setHeader("access-control-allow-origin", "*");
    res.setHeader("content-type", "application/json; charset=utf-8");

    try {
      const path = (req.url || "/").split("?")[0];
      if (path === "/health") {
        res.end(JSON.stringify({ ok: true, service: "seekerpulse-coingecko-proxy", keyMode: PRO_KEY ? "pro" : DEMO_KEY ? "demo" : "public" }));
        return;
      }
      if (path === "/api/solana/markets") {
        const url = `${CG_BASE}/coins/markets?vs_currency=usd&category=solana-ecosystem&order=volume_desc&per_page=25&page=1&sparkline=true&price_change_percentage=24h,7d`;
        const body = await cachedUpstream("markets", url, 60_000, cgHeaders());
        res.end(body);
        return;
      }
      if (path === "/api/solana/pools") {
        const url = `${GT_BASE}/networks/solana/trending_pools?page=1&include=dex`;
        const body = await cachedUpstream("pools", url, 45_000);
        res.end(body);
        return;
      }
      res.statusCode = 404;
      res.end(JSON.stringify({ error: "Not found" }));
    } catch (e) {
      res.statusCode = 502;
      res.end(JSON.stringify({ error: String(e?.message || e) }));
    }
  });
}

if (import.meta.url === `file://${process.argv[1]}` || process.argv[1]?.endsWith("server.mjs")) {
  const server = createProxyServer();
  server.listen(PORT, "0.0.0.0", () => {
    console.log(`[SeekerPulse Proxy] Listening on http://0.0.0.0:${PORT} (Emulator: http://10.0.2.2:${PORT})`);
  });
}
